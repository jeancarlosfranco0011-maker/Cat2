package com.cat2.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Button
import com.cat2.core.components.Cat2ButtonStyle
import com.cat2.core.components.Cat2Card
import com.cat2.core.components.Cat2Chip
import com.cat2.core.components.Cat2IconButton
import com.cat2.core.components.UiStateContent
import com.cat2.core.components.rememberUiState
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme
import com.cat2.feature.AppServices
import com.cat2.feature.common.rememberSafeScope
import com.cat2.feature.common.ScreenColumn
import com.cat2.shared.AppInfo
import com.cat2.shared.model.AppSettings
import com.cat2.shared.model.OrganizationMode
import com.cat2.shared.model.StorageSettings
import com.cat2.shared.model.ThemeMode
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(services: AppServices) {
    val holder = rememberUiState(services) { services.settings.observe() }
    val scope = rememberSafeScope(services)
    var message by remember { mutableStateOf<String?>(null) }
    val c = Cat2Theme.colors
    UiStateContent(holder) { settings ->
        ScreenColumn(title = "Configuración", subtitle = "Apariencia, almacenamiento y descargas") {
            item {
                Cat2Card(Modifier.fillMaxWidth()) {
                    Text("Tema", color = c.text, style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(ThemeMode.SYSTEM to "Automático", ThemeMode.LIGHT to "Claro", ThemeMode.DARK to "Oscuro").forEach { (mode, label) ->
                            Cat2Chip(label, settings.themeMode == mode, { scope.launch { services.settings.setThemeMode(mode) } })
                        }
                    }
                }
            }
            item {
                val custom = settings.storage.customLocation
                Cat2Card(Modifier.fillMaxWidth()) {
                    Text("Almacenamiento", color = c.text, style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (custom != null) "Carpeta personalizada" else "Carpeta predeterminada",
                        Modifier.padding(top = 8.dp),
                        color = c.textSecondary,
                        style = MaterialTheme.typography.labelMedium,
                    )
                    Text(
                        settings.storage.customLabel ?: custom ?: services.storage.defaultLabel(),
                        color = c.text,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                    Text(custom ?: services.storage.defaultLocation(), color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                    if (custom != null && !services.storage.isUsable(custom)) {
                        Text(
                            "La carpeta elegida no está disponible, no tiene permiso de escritura o es una carpeta protegida del sistema. Mientras tanto se usa la carpeta predeterminada.",
                            Modifier.padding(top = 8.dp),
                            color = c.error,
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    message?.let { Text(it, Modifier.padding(top = 8.dp), color = c.error, style = MaterialTheme.typography.bodySmall) }
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cat2Button("Cambiar carpeta", {
                            scope.launch {
                                runCatching { services.folderPicker.pickFolder() }
                                    .onSuccess { picked ->
                                        if (picked != null) {
                                            services.settings.setCustomStorage(StorageSettings(picked.location, picked.label))
                                            message = null
                                        }
                                    }
                                    .onFailure { message = "No se pudo abrir el selector de carpetas: ${it.message}" }
                            }
                        }, icon = Cat2Icons.Library)
                        Cat2Button(
                            "Usar la predeterminada",
                            { scope.launch { services.settings.resetStorage(); message = null } },
                            style = Cat2ButtonStyle.Secondary,
                            enabled = custom != null,
                        )
                    }
                }
            }
            item {
                Cat2Card(Modifier.fillMaxWidth()) {
                    Text("Descargas simultáneas", color = c.text, style = MaterialTheme.typography.titleMedium)
                    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Cat2IconButton(
                            Cat2Icons.Minus, "Menos",
                            { scope.launch { services.settings.setMaxConcurrentDownloads(settings.maxConcurrentDownloads - 1) } },
                            enabled = settings.maxConcurrentDownloads > AppSettings.MIN_CONCURRENT,
                        )
                        Text(settings.maxConcurrentDownloads.toString(), color = c.text, style = MaterialTheme.typography.headlineMedium)
                        Cat2IconButton(
                            Cat2Icons.Plus, "Más",
                            { scope.launch { services.settings.setMaxConcurrentDownloads(settings.maxConcurrentDownloads + 1) } },
                            enabled = settings.maxConcurrentDownloads < AppSettings.MAX_CONCURRENT,
                        )
                    }
                }
            }
            item {
                Cat2Card(Modifier.fillMaxWidth()) {
                    Text("Reintentos automáticos", color = c.text, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Ante errores temporales (red, tiempo de espera, servidor) Cat2 reintenta solo, con una espera creciente. " +
                            "No reintenta errores definitivos como enlaces inexistentes o acceso restringido.",
                        Modifier.padding(top = 4.dp), color = c.textSecondary, style = MaterialTheme.typography.bodySmall,
                    )
                    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Cat2Chip("Activados", settings.autoRetry, { scope.launch { services.settings.setAutoRetry(true) } })
                        Cat2Chip("Desactivados", !settings.autoRetry, { scope.launch { services.settings.setAutoRetry(false) } })
                    }
                    if (settings.autoRetry) {
                        Row(
                            Modifier.padding(top = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text("Máximo de reintentos", color = c.text, style = MaterialTheme.typography.bodyMedium)
                            Cat2IconButton(
                                Cat2Icons.Minus, "Menos reintentos",
                                { scope.launch { services.settings.setMaxRetries(settings.maxRetries - 1) } },
                                enabled = settings.maxRetries > AppSettings.MIN_RETRIES,
                            )
                            Text(settings.maxRetries.toString(), color = c.text, style = MaterialTheme.typography.titleMedium)
                            Cat2IconButton(
                                Cat2Icons.Plus, "Más reintentos",
                                { scope.launch { services.settings.setMaxRetries(settings.maxRetries + 1) } },
                                enabled = settings.maxRetries < AppSettings.MAX_RETRIES,
                            )
                        }
                    }
                }
            }
            item {
                Cat2Card(Modifier.fillMaxWidth()) {
                    Text("Organización de archivos", color = c.text, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Crea subcarpetas dentro de la carpeta de destino para las próximas descargas. Los archivos ya guardados no se mueven.",
                        Modifier.padding(top = 4.dp), color = c.textSecondary, style = MaterialTheme.typography.bodySmall,
                    )
                    Column(Modifier.padding(top = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OrganizationMode.entries.forEach { mode ->
                            Cat2Chip(mode.label, settings.organization == mode, { scope.launch { services.settings.setOrganization(mode) } })
                        }
                    }
                }
            }
            item {
                Cat2Card(Modifier.fillMaxWidth()) {
                    Text("Acerca de Cat2", color = c.text, style = MaterialTheme.typography.titleMedium)
                    Text("Versión ${AppInfo.VERSION}", Modifier.padding(top = 4.dp), color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Text("Motor de transferencia: ${services.transfers.engineName}", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                    Text("Registro de errores: ${services.errorLog.location}", color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}
