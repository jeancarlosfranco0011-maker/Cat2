package com.cat2.app

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.cat2.mediaengine.ActiveSummary
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Servicio en primer plano (tipo dataSync) que mantiene viva la app mientras hay transferencias y muestra la
 * notificación de progreso. Se detiene solo cuando no queda trabajo. Las transferencias las ejecuta
 * TransferManager; el servicio no contiene lógica de descarga.
 */
class TransferService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var observer: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val platform = (application as Cat2Application).platform
        TransferNotifications.ensureChannels(this)

        // Android exige llamar a startForeground enseguida tras arrancar el servicio. Si algo falla, se registra y se
        // detiene el servicio en lugar de cerrar la aplicación.
        val transfers = try {
            platform.services.transfers
        } catch (e: Exception) {
            platform.errorLog.log("No se pudo iniciar el servicio de transferencias", e)
            startForegroundSafely(TransferNotifications.progress(this, ActiveSummary.Idle))
            stopSelf()
            return START_NOT_STICKY
        }
        try {
            if (intent?.action == ACTION_PAUSE_ALL) transfers.pauseAll()
            if (!startForegroundSafely(TransferNotifications.progress(this, transfers.activeSummary.value))) {
                stopSelf()
                return START_NOT_STICKY
            }
            if (observer == null) observer = observe(transfers)
        } catch (e: Exception) {
            platform.errorLog.log("Error en el servicio de transferencias", e)
            stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun startForegroundSafely(notification: android.app.Notification): Boolean =
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(TransferNotifications.PROGRESS_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
            } else {
                startForeground(TransferNotifications.PROGRESS_ID, notification)
            }
            true
        } catch (e: Exception) {
            (application as Cat2Application).platform.errorLog.log("No se pudo pasar a primer plano", e)
            false
        }

    private fun observe(transfers: com.cat2.mediaengine.TransferManager): Job {
        val manager = getSystemService(NotificationManager::class.java)
        return scope.launch {
            var lastNotify = 0L
            var lastShown: ActiveSummary? = null
            transfers.activeSummary.collect { summary ->
                if (!summary.hasWork) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                } else {
                    // Ahorro de batería: se actualiza como mucho una vez por segundo y solo si cambió el porcentaje o el título.
                    val now = System.currentTimeMillis()
                    val previous = lastShown
                    val changed = previous == null || previous.activeCount != summary.activeCount ||
                        previous.queuedCount != summary.queuedCount || previous.title != summary.title ||
                        (previous.progress * 100).toInt() != (summary.progress * 100).toInt()
                    if (changed && now - lastNotify >= NOTIFY_INTERVAL_MS) {
                        lastNotify = now
                        lastShown = summary
                        manager.notify(TransferNotifications.PROGRESS_ID, TransferNotifications.progress(this@TransferService, summary))
                    }
                }
            }
        }
    }

    /** Android 15 limita los servicios dataSync a unas 6 horas: se pausan las transferencias de forma ordenada. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        (application as Cat2Application).platform.services.transfers.pauseAll()
        stopSelf()
    }

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_PAUSE_ALL = "com.cat2.app.PAUSE_ALL"
        private const val NOTIFY_INTERVAL_MS = 1000L
    }
}
