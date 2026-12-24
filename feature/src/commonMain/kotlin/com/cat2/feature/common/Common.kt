package com.cat2.feature.common

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Card
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme
import com.cat2.core.theme.LocalCompact
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.platform.formatDateTime
import com.cat2.core.components.StatusPill

/** Estructura común de pantalla: cabecera con título y acciones, y contenido desplazable. */
@Composable
fun ScreenColumn(
    title: String,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    val compact = LocalCompact.current
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            Modifier.widthIn(max = 1000.dp).fillMaxSize(),
            contentPadding = PaddingValues(
                horizontal = if (compact) 16.dp else 32.dp,
                vertical = if (compact) 16.dp else 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Cat2Theme.colors.text, style = MaterialTheme.typography.headlineMedium)
                        if (subtitle != null) {
                            Text(subtitle, color = Cat2Theme.colors.textSecondary, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically, content = actions)
                }
            }
            content()
        }
    }
}

/** Recordatorio permanente de la política de contenido autorizado. */
@Composable
fun AuthorizedSourcesNotice() {
    val c = Cat2Theme.colors
    Cat2Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(Cat2Icons.Check, null, tint = c.primary, modifier = Modifier.size(22.dp))
            Column {
                Text("Solo contenido autorizado", color = c.text, style = MaterialTheme.typography.titleMedium)
                Text(
                    "Cat2 transfiere elementos de Internet Archive con licencia abierta o dominio público y enlaces directos " +
                        "que declares como tuyos, con licencia o de dominio público. No elude DRM, inicios de sesión ni restricciones de acceso.",
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
fun HistoryRow(entry: HistoryEntry, trailing: @Composable () -> Unit = {}) {
    val c = Cat2Theme.colors
    val (label, color) = when (entry.event) {
        HistoryEvent.COMPLETED -> "Completada" to c.success
        HistoryEvent.FAILED -> "Error" to c.error
        HistoryEvent.CANCELED -> "Cancelada" to c.textSecondary
    }
    Cat2Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(entry.title, color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                val size = if (entry.sizeBytes > 0) " · ${formatBytes(entry.sizeBytes)}" else ""
                val speed = if (entry.avgSpeedBps > 0) " · ${formatBytes(entry.avgSpeedBps)}/s de media" else ""
                Text(formatDateTime(entry.timestamp) + size + speed, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                if (!entry.detail.isNullOrBlank() && entry.event == HistoryEvent.FAILED) {
                    Text(entry.detail!!, color = c.error, style = MaterialTheme.typography.bodySmall)
                }
            }
            StatusPill(label, color)
            trailing()
        }
    }
}
