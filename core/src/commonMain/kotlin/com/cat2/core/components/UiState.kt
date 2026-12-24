package com.cat2.core.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun <T> Flow<T>.asUiState(): Flow<UiState<T>> =
    map<T, UiState<T>> { UiState.Success(it) }
        .catch { emit(UiState.Error(it.message ?: "Error desconocido")) }

class UiStateHolder<T>(val state: UiState<T>, val retry: () -> Unit)

/** Observa un flujo y lo expone como Cargando / Correcto / Error, con reintento. */
@Composable
fun <T> rememberUiState(key: Any?, source: () -> Flow<T>): UiStateHolder<T> {
    var attempt by remember { mutableIntStateOf(0) }
    val flow = remember(key, attempt) { source().asUiState() }
    val state by flow.collectAsState(initial = UiState.Loading as UiState<T>)
    return UiStateHolder(state) { attempt++ }
}

@Composable
fun <T> UiStateContent(holder: UiStateHolder<T>, content: @Composable (T) -> Unit) {
    when (val s = holder.state) {
        is UiState.Loading -> LoadingView(Modifier.fillMaxSize())
        is UiState.Error -> ErrorView(s.message, holder.retry, Modifier.fillMaxSize())
        is UiState.Success -> content(s.data)
    }
}
