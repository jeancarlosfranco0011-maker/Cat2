package com.cat2.app

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import com.cat2.mediaengine.ActiveSummary
import com.cat2.mediaengine.TransferEvent

/** Canales y notificaciones de transferencias de Android. */
object TransferNotifications {
    private const val CHANNEL_PROGRESS = "transfers_progress"
    private const val CHANNEL_RESULT = "transfers_result"
    const val PROGRESS_ID = 1001
    private var nextResultId = 2000

    fun ensureChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_PROGRESS, "Transferencias en curso", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Progreso de las transferencias activas"
                setShowBadge(false)
            },
        )
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_RESULT, "Transferencias finalizadas", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Avisos cuando una transferencia termina o falla"
            },
        )
    }

    private fun openAppIntent(context: Context): PendingIntent =
        PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    /** Versión que se ve con el dispositivo bloqueado: sin títulos de archivos. */
    private fun publicVersion(context: Context, channel: String, text: String): Notification =
        Notification.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_cat2)
            .setContentTitle("Cat2")
            .setContentText(text)
            .build()

    fun progress(context: Context, summary: ActiveSummary): Notification {
        val percent = (summary.progress * 100).toInt().coerceIn(0, 100)
        val pauseIntent = PendingIntent.getService(
            context, 1, Intent(context, TransferService::class.java).setAction(TransferService.ACTION_PAUSE_ALL),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val total = summary.activeCount + summary.queuedCount
        val text = when {
            summary.activeCount == 0 -> "En cola: ${summary.queuedCount}"
            total > 1 -> "$total transferencias · $percent %"
            else -> "$percent %"
        }
        return Notification.Builder(context, CHANNEL_PROGRESS)
            .setSmallIcon(R.drawable.ic_stat_cat2)
            .setContentTitle(summary.title ?: "Cat2")
            .setContentText(text)
            .setProgress(100, percent, summary.progress <= 0f)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(context, CHANNEL_PROGRESS, "Transferencia en curso"))
            .setContentIntent(openAppIntent(context))
            .addAction(Notification.Action.Builder(Icon.createWithResource(context, R.drawable.ic_stat_cat2), "Pausar todo", pauseIntent).build())
            .build()
    }

    /** Sin el permiso de notificaciones el sistema descarta el aviso; la app sigue funcionando. */
    fun result(context: Context, event: TransferEvent) {
        val (title, text) = when (event) {
            is TransferEvent.Completed -> "Transferencia completada" to event.title
            is TransferEvent.Failed -> "Error en la transferencia: ${event.title}" to event.message
            is TransferEvent.Canceled -> return
        }
        val notification = Notification.Builder(context, CHANNEL_RESULT)
            .setSmallIcon(R.drawable.ic_stat_cat2)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion(context, CHANNEL_RESULT, "Transferencia finalizada"))
            .setContentIntent(openAppIntent(context))
            .build()
        context.getSystemService(NotificationManager::class.java).notify(nextResultId++, notification)
    }
}
