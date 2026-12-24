package com.cat2.feature.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import com.cat2.feature.AppServices
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope

/**
 * Ámbito de corrutinas para las acciones de la interfaz. Un fallo (p. ej. de la base de datos) se registra en lugar de
 * cerrar la aplicación.
 */
@Composable
fun rememberSafeScope(services: AppServices): CoroutineScope = rememberCoroutineScope {
    CoroutineExceptionHandler { _, error -> services.errorLog.log("Error en una acción de la interfaz", error) }
}
