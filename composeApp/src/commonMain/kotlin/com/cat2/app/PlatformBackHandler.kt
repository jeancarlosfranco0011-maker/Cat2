package com.cat2.app

import androidx.compose.runtime.Composable

/** Gesto/botón "atrás" del sistema. En Android navega hacia atrás; en escritorio no hace nada. */
@Composable
expect fun PlatformBackHandler(enabled: Boolean, onBack: () -> Unit)
