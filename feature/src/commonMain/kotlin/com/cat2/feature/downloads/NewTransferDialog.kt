package com.cat2.feature.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Button
import com.cat2.core.components.Cat2ButtonStyle
import com.cat2.core.components.Cat2Chip
import com.cat2.core.components.Cat2TextField
import com.cat2.core.components.LoadingView
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme
import com.cat2.feature.AppServices
import com.cat2.feature.common.rememberSafeScope
import com.cat2.mediaengine.Authorization
import com.cat2.mediaengine.FormatCatalog
import com.cat2.mediaengine.MediaFormat
import com.cat2.mediaengine.QualityPreference
import com.cat2.mediaengine.SourceInfo
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.logic.formatDuration
import com.cat2.shared.model.MediaType

@Composable
fun NewTransferDialog(services: AppServices, onDismiss: () -> Unit) {
    val c = Cat2Theme.colors
    val scope = rememberSafeScope(services)
    val controller = remember { NewTransferController(services, scope) }
    val ui by controller.ui.collectAsState()
    var url by remember { mutableStateOf("") }
    var declaration by remember { mutableStateOf<Authorization?>(null) }
    var sha256 by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                when (ui) {
                    is NewTransferUi.Ready -> "Elegir formato y calidad"
                    NewTransferUi.Analyzing -> "Analizando fuente"
                    is NewTransferUi.Input -> "Nueva transferencia"
                },
                color = c.text,
            )
        },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (val state = ui) {
                    is NewTransferUi.Input -> InputStep(
                        url, { url = it }, declaration, { declaration = it }, sha256, { sha256 = it }, state.error,
                    )
                    NewTransferUi.Analyzing -> LoadingView(Modifier.fillMaxWidth().padding(24.dp), "Consultando la fuente…")
                    is NewTransferUi.Ready -> ReadyStep(state, controller)
                }
            }
        },
        confirmButton = {
            when (val state = ui) {
                is NewTransferUi.Input -> Cat2Button(
                    "Analizar",
                    { controller.analyze(url, declaration.takeIf { !isArchive(url) }, sha256) },
                    enabled = url.isNotBlank(),
                    icon = Cat2Icons.Search,
                )
                NewTransferUi.Analyzing -> Cat2Button("Analizando…", {}, enabled = false)
                is NewTransferUi.Ready -> Cat2Button(
                    "Transferir",
                    { controller.start(onDismiss) },
                    enabled = !state.starting,
                    icon = Cat2Icons.Download,
                )
            }
        },
        dismissButton = {
            when (ui) {
                is NewTransferUi.Ready -> Cat2Button("Atrás", { controller.back() }, style = Cat2ButtonStyle.Ghost)
                else -> Cat2Button("Cancelar", onDismiss, style = Cat2ButtonStyle.Ghost)
            }
        },
    )
}

private fun isArchive(url: String) = url.contains("archive.org", ignoreCase = true)

@Composable
private fun InputStep(
    url: String,
    onUrl: (String) -> Unit,
    declaration: Authorization?,
    onDeclaration: (Authorization?) -> Unit,
    sha256: String,
    onSha256: (String) -> Unit,
    error: String?,
) {
    val c = Cat2Theme.colors
    Text(
        "Pega un enlace de Internet Archive (archive.org/details/…) o un enlace directo https a un archivo de audio o vídeo.",
        color = c.textSecondary,
        style = MaterialTheme.typography.bodySmall,
    )
    Cat2TextField(url, onUrl, "https://archive.org/details/…", leadingIcon = Cat2Icons.Download)
    if (!isArchive(url)) {
        Text("Base que autoriza la descarga (obligatoria en enlaces directos)", color = c.text, style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Authorization.entries.forEach { option ->
                Cat2Chip(
                    when (option) {
                        Authorization.OWN_CONTENT -> "Es mío"
                        Authorization.LICENSED -> "Con licencia"
                        Authorization.PUBLIC_DOMAIN -> "Dominio público"
                    },
                    declaration == option,
                    { onDeclaration(if (declaration == option) null else option) },
                )
            }
        }
        Text(
            "Cat2 no puede comprobar tus derechos: al elegir una opción declaras que tienes autorización para descargar este archivo.",
            color = c.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Cat2TextField(sha256, onSha256, "SHA-256 del archivo (opcional, para verificarlo)")
    } else {
        Text(
            "Los elementos de Internet Archive se aceptan solo si su ficha declara una licencia abierta o dominio público.",
            color = c.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
    }
    error?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun ReadyStep(state: NewTransferUi.Ready, controller: NewTransferController) {
    val c = Cat2Theme.colors
    val info = state.info
    SourceHeader(info)
    Text("Calidad", color = c.text, style = MaterialTheme.typography.labelLarge)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        QualityPreference.entries.filter { FormatCatalog.isAvailable(info.formats, it) }.forEach { pref ->
            Cat2Chip(pref.label, state.preference == pref, { controller.setPreference(pref) })
        }
    }
    Text("Formatos disponibles", color = c.text, style = MaterialTheme.typography.labelLarge)
    info.formats.forEach { format ->
        FormatRow(format, info.durationSeconds, format.id == state.selectedId) { controller.selectFormat(format.id) }
    }
    state.info.formats.firstOrNull { it.id == state.selectedId }?.let { selected ->
        val estimate = FormatCatalog.estimate(selected, info.durationSeconds)
        Text(
            when {
                estimate.bytes == null -> "Tamaño: no informado por la fuente"
                estimate.isExact -> "Tamaño: ${formatBytes(estimate.bytes!!)}"
                else -> "Tamaño estimado: ≈ ${formatBytes(estimate.bytes!!)}"
            },
            color = c.text,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
    state.error?.let { Text(it, color = c.error, style = MaterialTheme.typography.bodyMedium) }
}

@Composable
private fun SourceHeader(info: SourceInfo) {
    val c = Cat2Theme.colors
    Text(info.title, color = c.text, style = MaterialTheme.typography.titleMedium, maxLines = 3)
    val details = listOfNotNull(
        info.creator?.takeIf { it.isNotBlank() },
        info.durationSeconds.takeIf { it > 0 }?.let { formatDuration(it) },
        info.providerName,
    ).joinToString(" · ")
    Text(details, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(Cat2Icons.Check, null, tint = c.success, modifier = Modifier.size(16.dp))
        Text(info.licenseLabel, color = c.success, style = MaterialTheme.typography.labelMedium)
    }
    info.description?.takeIf { it.isNotBlank() }?.let {
        Text(it, color = c.textSecondary, style = MaterialTheme.typography.bodySmall, maxLines = 3)
    }
}

@Composable
private fun FormatRow(format: MediaFormat, fallbackDuration: Int, selected: Boolean, onClick: () -> Unit) {
    val c = Cat2Theme.colors
    val estimate = FormatCatalog.estimate(format, fallbackDuration)
    val size = when {
        estimate.bytes == null -> "tamaño desconocido"
        estimate.isExact -> formatBytes(estimate.bytes!!)
        else -> "≈ ${formatBytes(estimate.bytes!!)}"
    }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) c.primary.copy(alpha = 0.14f) else c.surfaceRaised,
        border = BorderStroke(1.dp, if (selected) c.primary else c.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                if (format.mediaType == MediaType.AUDIO) Cat2Icons.Music else Cat2Icons.Video,
                null,
                tint = if (selected) c.primary else c.textSecondary,
                modifier = Modifier.size(20.dp),
            )
            Column(Modifier.weight(1f)) {
                Text(format.label, color = c.text, style = MaterialTheme.typography.bodyMedium)
                val verify = format.checksum?.let { " · verificable (${it.algorithm.label.uppercase()})" } ?: ""
                Text(size + verify, color = c.textSecondary, style = MaterialTheme.typography.bodySmall)
            }
            if (selected) Icon(Cat2Icons.Check, null, tint = c.primary, modifier = Modifier.size(18.dp))
        }
    }
}
