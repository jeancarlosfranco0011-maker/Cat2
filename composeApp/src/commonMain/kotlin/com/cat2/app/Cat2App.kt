package com.cat2.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2ConfirmDialog
import com.cat2.core.components.Cat2Logo
import com.cat2.core.components.Cat2Wordmark
import com.cat2.core.theme.Cat2Theme
import com.cat2.core.theme.LocalCompact
import com.cat2.feature.AppServices
import com.cat2.feature.Destination
import com.cat2.feature.DestinationContent
import com.cat2.shared.AppInfo
import com.cat2.shared.model.AppSettings
import com.cat2.shared.model.ThemeMode

enum class NavigationStyle { BottomBar, Sidebar }

/** Pila de navegación simple y observable. */
class Navigator {
    private val stack = mutableStateListOf(Destination.HOME)
    val current: Destination get() = stack.last()
    val canGoBack: Boolean get() = stack.size > 1

    fun go(destination: Destination) {
        if (destination == current) return
        if (destination == Destination.HOME) {
            stack.clear()
            stack.add(Destination.HOME)
        } else {
            stack.remove(destination)
            stack.add(destination)
        }
    }

    fun back() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }
}

@Composable
fun Cat2App(
    services: AppServices,
    navigationStyle: NavigationStyle,
    closeRequested: Boolean = false,
    onCloseConfirmed: () -> Unit = {},
    onCloseDismissed: () -> Unit = {},
    navigator: Navigator = remember { Navigator() },
) {
    val settings: AppSettings? by services.settings.observe().collectAsState(initial = null)
    val loaded = settings
    Cat2Theme(loaded?.themeMode ?: ThemeMode.SYSTEM) {
        if (loaded == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Cat2Logo(72.dp) }
        } else {
            AppShell(services, navigationStyle, navigator)
        }
        if (closeRequested) {
            Cat2ConfirmDialog(
                title = "Hay transferencias en curso",
                message = "Si cierras Cat2 se pausarán. Podrás reanudarlas al abrir la aplicación de nuevo.",
                confirmLabel = "Cerrar Cat2",
                onConfirm = onCloseConfirmed,
                onDismiss = onCloseDismissed,
            )
        }
    }
}

@Composable
private fun AppShell(services: AppServices, style: NavigationStyle, navigator: Navigator) {
    PlatformBackHandler(enabled = navigator.canGoBack) { navigator.back() }
    val c = Cat2Theme.colors
    BoxWithConstraints(Modifier.fillMaxSize().background(c.background).windowInsetsPadding(WindowInsets.safeDrawing)) {
        val compact = maxWidth < 720.dp
        CompositionLocalProvider(LocalCompact provides compact) {
            val content: @Composable () -> Unit = {
                AnimatedContent(
                    targetState = navigator.current,
                    transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) },
                    label = "screen",
                ) { destination ->
                    DestinationContent(destination, services, navigator::go)
                }
            }
            when (style) {
                NavigationStyle.Sidebar -> Row(Modifier.fillMaxSize()) {
                    Sidebar(navigator.current, navigator::go)
                    Box(Modifier.weight(1f).fillMaxHeight()) { content() }
                }
                NavigationStyle.BottomBar -> Column(Modifier.fillMaxSize()) {
                    Box(Modifier.weight(1f).fillMaxWidth()) { content() }
                    BottomBar(navigator.current, navigator::go)
                }
            }
        }
    }
}

@Composable
private fun Sidebar(selected: Destination, onSelect: (Destination) -> Unit) {
    val c = Cat2Theme.colors
    Column(
        Modifier.width(236.dp).fillMaxHeight().background(c.surface).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.padding(start = 6.dp, top = 6.dp, bottom = 18.dp)) { Cat2Wordmark(34.dp) }
        Destination.entries.forEach { destination ->
            val isSelected = destination == selected
            Surface(
                onClick = { onSelect(destination) },
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) c.primary.copy(alpha = 0.16f) else Color.Transparent,
                contentColor = if (isSelected) c.primary else c.textSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Icon(destination.icon, contentDescription = null, modifier = Modifier.size(20.dp))
                    Text(destination.title, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Box(Modifier.weight(1f))
        Text("Ctrl + 1…6: cambiar de sección", Modifier.padding(start = 8.dp), color = c.textSecondary, style = MaterialTheme.typography.labelSmall)
        Text("Cat2 · v${AppInfo.VERSION}", Modifier.padding(start = 8.dp), color = c.textSecondary, style = MaterialTheme.typography.labelSmall)
    }
}

@Composable
private fun BottomBar(selected: Destination, onSelect: (Destination) -> Unit) {
    val c = Cat2Theme.colors
    Surface(color = c.surface, border = BorderStroke(1.dp, c.outline), modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Destination.entries.forEach { destination ->
                val isSelected = destination == selected
                val tint = if (isSelected) c.primary else c.textSecondary
                Surface(
                    onClick = { onSelect(destination) },
                    color = Color.Transparent,
                    modifier = Modifier.weight(1f),
                ) {
                    Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(
                            Modifier.clipPill().background(if (isSelected) c.primary.copy(alpha = 0.16f) else Color.Transparent)
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                        ) {
                            Icon(destination.icon, contentDescription = destination.title, tint = tint, modifier = Modifier.size(22.dp))
                        }
                        Text(
                            destination.shortTitle,
                            color = tint,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

private fun Modifier.clipPill(): Modifier = this.then(Modifier.clip(RoundedCornerShape(50)))
