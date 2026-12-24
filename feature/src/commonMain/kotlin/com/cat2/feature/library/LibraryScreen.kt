package com.cat2.feature.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Card
import com.cat2.core.components.Cat2Chip
import com.cat2.core.components.Cat2IconButton
import com.cat2.core.components.Cat2TextField
import com.cat2.core.components.EmptyView
import com.cat2.core.components.StatusPill
import com.cat2.core.components.UiStateContent
import com.cat2.core.components.rememberUiState
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme
import com.cat2.feature.AppServices
import com.cat2.feature.common.rememberSafeScope
import com.cat2.feature.common.ScreenColumn
import com.cat2.shared.logic.LibraryFilter
import com.cat2.shared.logic.LibrarySort
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.logic.formatDuration
import com.cat2.shared.logic.query
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.MediaType
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen(services: AppServices) {
    val holder = rememberUiState(services) { services.library.observeAll() }
    var text by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LibraryFilter.ALL) }
    var sort by remember { mutableStateOf(LibrarySort.RECENT) }
    val scope = rememberSafeScope(services)
    val c = Cat2Theme.colors
    UiStateContent(holder) { all ->
        val shown = all.query(text, filter, sort)
        ScreenColumn(title = "Biblioteca", subtitle = "${all.size} elementos registrados") {
            item { Cat2TextField(text, { text = it }, "Buscar en la biblioteca", leadingIcon = Cat2Icons.Search) }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Cat2Chip("Todo", filter == LibraryFilter.ALL, { filter = LibraryFilter.ALL })
                    Cat2Chip("Vídeo", filter == LibraryFilter.VIDEO, { filter = LibraryFilter.VIDEO })
                    Cat2Chip("Audio", filter == LibraryFilter.AUDIO, { filter = LibraryFilter.AUDIO })
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Ordenar:", color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                    Cat2Chip("Recientes", sort == LibrarySort.RECENT, { sort = LibrarySort.RECENT })
                    Cat2Chip("Nombre", sort == LibrarySort.NAME, { sort = LibrarySort.NAME })
                    Cat2Chip("Tamaño", sort == LibrarySort.SIZE, { sort = LibrarySort.SIZE })
                }
            }
            if (shown.isEmpty()) {
                item {
                    EmptyView(
                        icon = Cat2Icons.Library,
                        title = if (all.isEmpty()) "La biblioteca está vacía" else "Sin resultados",
                        message = if (all.isEmpty()) "Las descargas completadas aparecerán aquí." else "Prueba con otra búsqueda o filtro.",
                    )
                }
            } else {
                items(shown, key = { it.id }) { item ->
                    LibraryRow(item, onDelete = { scope.launch { services.library.delete(item.id) } })
                }
            }
        }
    }
}

@Composable
private fun LibraryRow(item: LibraryItem, onDelete: () -> Unit) {
    val c = Cat2Theme.colors
    Cat2Card(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(
                if (item.mediaType == MediaType.AUDIO) Cat2Icons.Music else Cat2Icons.Video,
                null,
                tint = c.primary,
                modifier = Modifier.size(28.dp),
            )
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(item.title, color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(
                    "${formatBytes(item.sizeBytes)} · ${formatDuration(item.durationSeconds)}",
                    color = c.textSecondary,
                    style = MaterialTheme.typography.bodySmall,
                )
                Text(item.path, color = c.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 2)
                if (item.licenseLabel.isNotBlank()) {
                    Text(item.licenseLabel, color = c.textSecondary, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                }
                if (item.verified) {
                    val how = item.checksum?.substringBefore(':')?.uppercase()?.let { "tamaño y suma $it" } ?: "tamaño y formato"
                    StatusPill("Verificado: $how", c.success)
                }
            }
            Cat2IconButton(Cat2Icons.Trash, "Quitar de la lista (no borra el archivo)", onDelete)
        }
    }
}
