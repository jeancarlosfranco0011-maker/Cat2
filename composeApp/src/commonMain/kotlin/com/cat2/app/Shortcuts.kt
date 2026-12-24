package com.cat2.app

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.cat2.feature.Destination

/** Atajos Ctrl+1…6 para cambiar de sección. Devuelve true si el evento se consumió. */
fun handleNavigationShortcut(event: KeyEvent, navigator: Navigator): Boolean {
    if (event.type != KeyEventType.KeyDown || !event.isCtrlPressed) return false
    val destination = when (event.key) {
        Key.One -> Destination.HOME
        Key.Two -> Destination.DOWNLOADS
        Key.Three -> Destination.LIBRARY
        Key.Four -> Destination.HISTORY
        Key.Five -> Destination.STATS
        Key.Six -> Destination.SETTINGS
        else -> return false
    }
    navigator.go(destination)
    return true
}
