package com.cat2.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Button
import com.cat2.core.components.Cat2ButtonStyle
import com.cat2.core.components.Cat2Card
import com.cat2.core.components.Cat2Wordmark
import com.cat2.core.components.UiStateContent
import com.cat2.core.components.rememberUiState
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme
import com.cat2.core.theme.LocalCompact
import com.cat2.feature.AppServices
import com.cat2.feature.Destination
import com.cat2.feature.common.HistoryRow
import com.cat2.feature.common.ScreenColumn
import com.cat2.feature.common.AuthorizedSourcesNotice
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.model.DownloadStatus
import com.cat2.shared.model.HistoryEntry
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Solo lo que Inicio muestra: así no se recompone cada vez que cambia el progreso de una descarga. */
private data class HomeData(
    val active: Int,
    val libraryCount: Int,
    val libraryBytes: Long,
    val recent: List<HistoryEntry>,
)

@Composable
fun HomeScreen(services: AppServices, onNavigate: (Destination) -> Unit) {
    val holder = rememberUiState(services) {
        combine(
            services.downloads.observeAll()
                .map { list ->
                    list.count {
                        it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING ||
                            it.status == DownloadStatus.QUEUED
                    }
                }
                .distinctUntilChanged(),
            services.library.observeAll().map { list -> list.size to list.sumOf { it.sizeBytes } }.distinctUntilChanged(),
            services.history.observeAll().map { it.take(3) }.distinctUntilChanged(),
        ) { active, library, recent -> HomeData(active, library.first, library.second, recent) }
    }
    val c = Cat2Theme.colors
    UiStateContent(holder) { data ->
        ScreenColumn(title = "Inicio", subtitle = "Tu centro de administración multimedia") {
            item {
                Cat2Card(Modifier.fillMaxWidth()) {
                    Cat2Wordmark(40.dp)
                    Text(
                        "Administra tus descargas autorizadas, tu biblioteca y tu historial en un solo lugar.",
                        Modifier.padding(top = 12.dp),
                        color = c.textSecondary,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Row(Modifier.padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Cat2Button("Añadir fuente", { onNavigate(Destination.DOWNLOADS) }, icon = Cat2Icons.Download)
                        Cat2Button("Elegir carpeta", { onNavigate(Destination.SETTINGS) }, style = Cat2ButtonStyle.Secondary, icon = Cat2Icons.Library)
                    }
                }
            }
            item {
                val cards: List<Triple<String, String, Destination>> = listOf(
                    Triple("Descargas activas", data.active.toString(), Destination.DOWNLOADS),
                    Triple("En biblioteca", data.libraryCount.toString(), Destination.LIBRARY),
                    Triple("Espacio registrado", formatBytes(data.libraryBytes), Destination.STATS),
                )
                if (LocalCompact.current) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { cards.forEach { SummaryCard(it, onNavigate, Modifier.fillMaxWidth()) } }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.forEach { SummaryCard(it, onNavigate, Modifier.weight(1f)) }
                    }
                }
            }
            item { Text("Actividad reciente", color = c.text, style = MaterialTheme.typography.titleLarge) }
            val recent = data.recent
            if (recent.isEmpty()) {
                item { Text("Todavía no hay actividad.", color = c.textSecondary) }
            } else {
                items(recent, key = { it.id }) { HistoryRow(it) }
                item { Cat2Button("Ver historial completo", { onNavigate(Destination.HISTORY) }, style = Cat2ButtonStyle.Ghost) }
            }
            item { AuthorizedSourcesNotice() }
        }
    }
}

@Composable
private fun SummaryCard(data: Triple<String, String, Destination>, onNavigate: (Destination) -> Unit, modifier: Modifier) {
    val c = Cat2Theme.colors
    Cat2Card(modifier, onClick = { onNavigate(data.third) }) {
        Text(data.first, color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
        Text(data.second, Modifier.padding(top = 4.dp), color = c.text, style = MaterialTheme.typography.headlineMedium)
    }
}
