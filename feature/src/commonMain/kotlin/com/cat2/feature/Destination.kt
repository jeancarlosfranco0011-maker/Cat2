package com.cat2.feature

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.cat2.core.icons.Cat2Icons
import com.cat2.feature.downloads.DownloadsScreen
import com.cat2.feature.history.HistoryScreen
import com.cat2.feature.home.HomeScreen
import com.cat2.feature.library.LibraryScreen
import com.cat2.feature.settings.SettingsScreen
import com.cat2.feature.stats.StatsScreen

enum class Destination(val title: String, val shortTitle: String) {
    HOME("Inicio", "Inicio"),
    DOWNLOADS("Descargas", "Descargas"),
    LIBRARY("Biblioteca", "Biblioteca"),
    HISTORY("Historial", "Historial"),
    STATS("Estadísticas", "Estadísticas"),
    SETTINGS("Configuración", "Ajustes");

    val icon: ImageVector
        get() = when (this) {
            HOME -> Cat2Icons.Home
            DOWNLOADS -> Cat2Icons.Download
            LIBRARY -> Cat2Icons.Library
            HISTORY -> Cat2Icons.History
            STATS -> Cat2Icons.Stats
            SETTINGS -> Cat2Icons.Settings
        }
}

@Composable
fun DestinationContent(destination: Destination, services: AppServices, onNavigate: (Destination) -> Unit) {
    when (destination) {
        Destination.HOME -> HomeScreen(services, onNavigate)
        Destination.DOWNLOADS -> DownloadsScreen(services)
        Destination.LIBRARY -> LibraryScreen(services)
        Destination.HISTORY -> HistoryScreen(services)
        Destination.STATS -> StatsScreen(services)
        Destination.SETTINGS -> SettingsScreen(services)
    }
}
