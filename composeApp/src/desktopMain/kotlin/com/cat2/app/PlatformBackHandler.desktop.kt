package com.cat2.app

import androidx.compose.runtime.Composable

@Composable
actual fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit) {
    // En escritorio no hay gesto "atrás" del sistema.
}
