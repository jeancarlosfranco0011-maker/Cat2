package com.cat2.feature.history

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Button
import com.cat2.core.components.Cat2ButtonStyle
import com.cat2.core.components.Cat2Chip
import com.cat2.core.components.Cat2ConfirmDialog
import com.cat2.core.components.Cat2IconButton
import com.cat2.core.components.Cat2TextField
import com.cat2.core.components.EmptyView
import com.cat2.core.components.UiStateContent
import com.cat2.core.components.rememberUiState
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme
import com.cat2.feature.AppServices
import com.cat2.feature.common.rememberSafeScope
import com.cat2.feature.common.HistoryRow
import com.cat2.feature.common.ScreenColumn
import com.cat2.shared.logic.HistoryFilter
import com.cat2.shared.logic.filterHistory
import com.cat2.shared.logic.groupHistoryByDay
import com.cat2.shared.platform.nowMillis
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(services: AppServices) {
    val holder = rememberUiState(services) { services.history.observeAll() }
    var confirmClear by remember { mutableStateOf(false) }
    var text by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    val scope = rememberSafeScope(services)
    val c = Cat2Theme.colors
    UiStateContent(holder) { entries ->
        val groups = remember(entries, text, filter) {
            groupHistoryByDay(entries.filterHistory(text, filter), nowMillis())
        }
        ScreenColumn(
            title = "Historial",
            subtitle = "${entries.size} eventos registrados",
            actions = {
                Cat2Button("Borrar todo", { confirmClear = true }, style = Cat2ButtonStyle.Secondary, icon = Cat2Icons.Trash, enabled = entries.isNotEmpty())
            },
        ) {
            if (entries.isNotEmpty()) {
                item { Cat2TextField(text, { text = it }, "Buscar en el historial", leadingIcon = Cat2Icons.Search) }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cat2Chip("Todo", filter == HistoryFilter.ALL, { filter = HistoryFilter.ALL })
                        Cat2Chip("Completadas", filter == HistoryFilter.COMPLETED, { filter = HistoryFilter.COMPLETED })
                        Cat2Chip("Con error", filter == HistoryFilter.FAILED, { filter = HistoryFilter.FAILED })
                        Cat2Chip("Canceladas", filter == HistoryFilter.CANCELED, { filter = HistoryFilter.CANCELED })
                    }
                }
            }
            if (entries.isEmpty()) {
                item {
                    EmptyView(Cat2Icons.History, "Sin historial", "Aquí verás las descargas completadas, fallidas y canceladas.")
                }
            } else if (groups.isEmpty()) {
                item { EmptyView(Cat2Icons.Search, "Sin resultados", "Prueba con otra búsqueda o filtro.") }
            } else {
                groups.forEach { group ->
                    item(key = "dia-${group.label}") {
                        Text(
                            group.label,
                            Modifier.padding(top = 8.dp),
                            color = c.textSecondary,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    items(group.entries, key = { it.id }) { entry ->
                        HistoryRow(entry) {
                            Cat2IconButton(Cat2Icons.Close, "Eliminar del historial", { scope.launch { services.history.delete(entry.id) } })
                        }
                    }
                }
            }
        }
    }
    if (confirmClear) {
        Cat2ConfirmDialog(
            title = "Borrar historial",
            message = "Se eliminarán todos los eventos del historial. La biblioteca no se modifica.",
            confirmLabel = "Borrar",
            onConfirm = { confirmClear = false; scope.launch { services.history.clear() } },
            onDismiss = { confirmClear = false },
        )
    }
}
