package com.cat2.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.cat2.shared.model.AppSettings
import com.cat2.shared.model.ThemeMode

class MainActivity : ComponentActivity() {
    private val platform: AndroidPlatform
        get() = (application as Cat2Application).platform

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        platform.folderPicker.attach(this)
        platform.notificationPermission.attach(this)
        setContent {
            // Los iconos de las barras del sistema siguen el tema elegido en Cat2, no solo el del sistema.
            val settings: AppSettings? by platform.services.settings.observe().collectAsState(initial = null)
            val systemDark = isSystemInDarkTheme()
            val dark = when (settings?.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                else -> systemDark
            }
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                )
                onDispose { }
            }
            Cat2App(platform.services, NavigationStyle.BottomBar)
        }
    }

    override fun onDestroy() {
        platform.folderPicker.detach()
        platform.notificationPermission.detach()
        super.onDestroy()
    }
}
