package com.cat2.feature.downloads

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Button
import com.cat2.core.components.Cat2Card
import com.cat2.core.components.Cat2IconButton
import com.cat2.core.components.Cat2ProgressBar
import com.cat2.core.components.EmptyView
import com.cat2.core.components.StatusPill
import com.cat2.core.components.UiStateContent
import com.cat2.core.components.rememberUiState
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Colors
import com.cat2.core.theme.Cat2Theme
import com.cat2.feature.AppServices
import com.cat2.feature.common.AuthorizedSourcesNotice
import com.cat2.feature.common.ScreenColumn
import com.cat2.mediaengine.LiveStat
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.logic.formatDuration
import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.DownloadStatus

@Composable
fun DownloadsScreen(services: AppServices) {
    val holder = rememberUiState(services) { services.downloads.observeAll() }
    val live by services.transfers.liveStats.collectAsState()
    var showNew by remember { mutableStateOf(false) }
    val manager = services.transfers
    UiStateContent(holder) { list ->
        ScreenColumn(
            title = "Descargas",
            subtitle = run {
                val totalSpeed = live.values.sumOf { it.bytesPerSecond }
                val base = "${list.count { !it.isFinished }} en curso o en cola"
                if (totalSpeed > 0) "$base · ${formatBytes(totalSpeed)}/s en total" else base
            },
            actions = {
                Cat2IconButton(Cat2Icons.Trash, "Limpiar finalizadas", { manager.clearFinished() }, enabled = list.any { it.isFinished })
                Cat2Button("Añadir", { showNew = true }, icon = Cat2Icons.Plus)
            },
        ) {
            item { AuthorizedSourcesNotice() }
            if (list.isEmpty()) {
                item {
                    EmptyView(
                        icon = Cat2Icons.Download,
                        title = "No hay descargas",
                        message = "Añade una fuente autorizada para analizarla y transferirla.",
                        actionLabel = "Añadir fuente",
                        onAction = { showNew = true },
                    )
                }
            } else {
                items(list, key = { it.id }) { item ->
                    DownloadRow(
                        item,
                        live[item.id],
                        onPause = { manager.pause(item.id) },
                        onResume = { manager.resume(item.id) },
                        onCancel = { manager.cancel(item.id) },
                        onRetry = { manager.retry(item.id) },
                        onRemove = { manager.remove(item.id) },
                    )
                }
            }
        }
    }
    if (showNew) NewTransferDialog(services) { showNew = false }
}

private fun statusLabel(item: DownloadItem): String =
    if (item.status == DownloadStatus.QUEUED && item.retryCount > 0) "Reintentando" else statusLabel(item.status)

private fun statusLabel(status: DownloadStatus) = when (status) {
    DownloadStatus.QUEUED -> "En cola"
    DownloadStatus.DOWNLOADING -> "Descargando"
    DownloadStatus.VERIFYING -> "Verificando"
    DownloadStatus.PAUSED -> "En pausa"
    DownloadStatus.COMPLETED -> "Completada"
    DownloadStatus.FAILED -> "Error"
    DownloadStatus.CANCELED -> "Cancelada"
}

private fun statusColor(status: DownloadStatus, c: Cat2Colors) = when (status) {
    DownloadStatus.QUEUED -> c.textSecondary
    DownloadStatus.DOWNLOADING -> c.primary
    DownloadStatus.VERIFYING -> c.secondary
    DownloadStatus.PAUSED -> c.secondary
    DownloadStatus.COMPLETED -> c.success
    DownloadStatus.FAILED -> c.error
    DownloadStatus.CANCELED -> c.textSecondary
}

@Composable
private fun DownloadRow(
    item: DownloadItem,
    live: LiveStat?,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onCancel: () -> Unit,
    onRetry: () -> Unit,
    onRemove: () -> Unit,
) {
    val c = Cat2Theme.colors
    Cat2Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(item.title, Modifier.weight(1f), color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 2)
            StatusPill(statusLabel(item), statusColor(item.status, c))
        }
        val source = listOf(item.formatLabel, item.licenseLabel).filter { it.isNotBlank() }.joinToString(" · ")
        if (source.isNotEmpty()) {
            Text(source, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
        }
        Cat2ProgressBar(item.progress, Modifier.padding(top = 12.dp))
        val total = if (item.totalBytes > 0) formatBytes(item.totalBytes) else "tamaño desconocido"
        val speed = live?.takeIf { it.bytesPerSecond > 0 }?.let { " · ${formatBytes(it.bytesPerSecond)}/s" } ?: ""
        val eta = live?.etaSeconds?.let { " · quedan ${formatDuration(it.coerceAtMost(359_999L).toInt())}" } ?: ""
        Text(
            "${formatBytes(item.downloadedBytes)} de $total · ${(item.progress * 100).toInt()} %$speed$eta",
            Modifier.padding(top = 6.dp),
            color = c.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        if ((item.status == DownloadStatus.FAILED || item.status == DownloadStatus.QUEUED) && item.errorMessage != null) {
            val color = if (item.status == DownloadStatus.FAILED) c.error else c.textSecondary
            Text(item.errorMessage!!, Modifier.padding(top = 4.dp), color = color, style = MaterialTheme.typography.bodySmall)
        }
        if (item.status == DownloadStatus.COMPLETED) {
            Text("Guardada en la biblioteca", Modifier.padding(top = 4.dp), color = c.success, style = MaterialTheme.typography.bodySmall)
        }
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            when (item.status) {
                DownloadStatus.DOWNLOADING, DownloadStatus.QUEUED -> {
                    Cat2IconButton(Cat2Icons.Pause, "Pausar", onPause)
                    Cat2IconButton(Cat2Icons.Close, "Cancelar", onCancel)
                }
                DownloadStatus.VERIFYING -> Unit
                DownloadStatus.PAUSED -> {
                    Cat2IconButton(Cat2Icons.Play, "Reanudar", onResume, tint = c.primary)
                    Cat2IconButton(Cat2Icons.Close, "Cancelar", onCancel)
                }
                DownloadStatus.FAILED, DownloadStatus.CANCELED -> {
                    Cat2IconButton(Cat2Icons.Refresh, "Reintentar", onRetry, tint = c.primary)
                    Cat2IconButton(Cat2Icons.Trash, "Quitar de la lista", onRemove)
                }
                DownloadStatus.COMPLETED -> Cat2IconButton(Cat2Icons.Trash, "Quitar de la lista", onRemove)
            }
        }
    }
}
