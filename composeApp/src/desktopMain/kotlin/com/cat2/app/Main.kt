package com.cat2.app

import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.cat2.core.components.Cat2LogoPainter
import com.cat2.core.createDesktopDatabase
import com.cat2.core.desktopDataDirectory
import com.cat2.feature.NoNotificationPermission
import com.cat2.shared.platform.CrashLogger
import java.awt.Dimension
import java.io.File

fun main() = application {
    // Registro de errores en %APPDATA%\\Cat2\\logs\\cat2.log; también captura las excepciones no controladas.
    val errorLog = remember { CrashLogger(File(desktopDataDirectory(), "logs/cat2.log")).also { it.install() } }
    val services = remember {
        createAppServices(
            database = createDesktopDatabase(),
            folderPicker = DesktopFolderPicker(),
            storage = DesktopStorageInfo(),
            files = DesktopTransferFiles(desktopDataDirectory()),
            notificationPermission = NoNotificationPermission,
            errorLog = errorLog,
        )
    }
    val notifier = remember { DesktopNotifier(services.transfers) }
    DisposableEffect(Unit) {
        notifier.start()
        onDispose { notifier.stop() }
    }
    var confirmClose by remember { mutableStateOf(false) }
    val navigator = remember { Navigator() }

    Window(
        onCloseRequest = {
            // Con transferencias activas se pide confirmación: cerrar la ventana termina la aplicación.
            if (services.transfers.activeSummary.value.hasWork) confirmClose = true else exitApplication()
        },
        title = "Cat2",
        onPreviewKeyEvent = { handleNavigationShortcut(it, navigator) },
        icon = remember { Cat2LogoPainter() },
        state = rememberWindowState(size = DpSize(1180.dp, 760.dp)),
    ) {
        window.minimumSize = Dimension(900, 600)
        Cat2App(
            services = services,
            navigationStyle = NavigationStyle.Sidebar,
            navigator = navigator,
            closeRequested = confirmClose,
            onCloseConfirmed = {
                services.transfers.pauseAll()
                exitApplication()
            },
            onCloseDismissed = { confirmClose = false },
        )
    }
}
