package com.cat2.core.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cat2.core.icons.Cat2Icons
import com.cat2.core.theme.Cat2Theme

enum class Cat2ButtonStyle { Primary, Secondary, Ghost }

/** Botón redondeado (forma de píldora). */
@Composable
fun Cat2Button(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: Cat2ButtonStyle = Cat2ButtonStyle.Primary,
    icon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = Cat2Theme.colors
    val background: Color
    val content: Color
    val border: BorderStroke?
    when (style) {
        Cat2ButtonStyle.Primary -> { background = c.primary; content = c.onPrimary; border = null }
        Cat2ButtonStyle.Secondary -> { background = c.surfaceRaised; content = c.text; border = BorderStroke(1.dp, c.outline) }
        Cat2ButtonStyle.Ghost -> { background = Color.Transparent; content = c.primary; border = null }
    }
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.alpha(if (enabled) 1f else 0.45f).heightIn(min = 44.dp),
        shape = RoundedCornerShape(50),
        color = background,
        contentColor = content,
        border = border,
    ) {
        Row(
            Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (icon != null) Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun Cat2IconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    tint: Color = Cat2Theme.colors.textSecondary,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.size(40.dp).alpha(if (enabled) 1f else 0.4f),
        shape = CircleShape,
        color = Color.Transparent,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

/** Tarjeta con bordes suaves. Si recibe [onClick], toda la tarjeta es pulsable. */
@Composable
fun Cat2Card(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Cat2Theme.colors
    val shape = RoundedCornerShape(20.dp)
    val border = BorderStroke(1.dp, c.outline)
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier, shape = shape, color = c.surface, border = border) {
            Column(Modifier.padding(16.dp), content = content)
        }
    } else {
        Surface(modifier = modifier, shape = shape, color = c.surface, border = border) {
            Column(Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun Cat2ProgressBar(progress: Float, modifier: Modifier = Modifier) {
    val c = Cat2Theme.colors
    val animated by animateFloatAsState(progress.coerceIn(0f, 1f), animationSpec = tween(300), label = "progress")
    Box(modifier.fillMaxWidth().heightIn(min = 8.dp).clip(RoundedCornerShape(50)).background(c.surfaceRaised)) {
        Box(
            Modifier.fillMaxWidth(animated).fillMaxHeight().heightIn(min = 8.dp).clip(RoundedCornerShape(50))
                .background(Brush.horizontalGradient(listOf(c.primary, c.secondary))),
        )
    }
}

@Composable
fun Cat2Chip(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Cat2Theme.colors
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = if (selected) c.primary.copy(alpha = 0.18f) else c.surfaceRaised,
        contentColor = if (selected) c.primary else c.textSecondary,
        border = BorderStroke(1.dp, if (selected) c.primary else c.outline),
    ) {
        Text(
            label,
            Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelMedium,
            maxLines = 1,
        )
    }
}

@Composable
fun StatusPill(text: String, color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.clip(RoundedCornerShape(50)).background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(text, color = color, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
fun Cat2TextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
) {
    val c = Cat2Theme.colors
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = c.text),
        cursorBrush = SolidColor(c.primary),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(c.surfaceRaised)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, null, tint = c.textSecondary, modifier = Modifier.size(18.dp))
                }
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) {
                        Text(placeholder, color = c.textSecondary, style = MaterialTheme.typography.bodyLarge, maxLines = 1)
                    }
                    inner()
                }
            }
        },
    )
}

@Composable
fun LoadingView(modifier: Modifier = Modifier, message: String = "Cargando…") {
    Column(modifier, verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        CircularProgressIndicator(color = Cat2Theme.colors.primary, strokeWidth = 3.dp)
        Text(
            message,
            Modifier.padding(top = 12.dp),
            color = Cat2Theme.colors.textSecondary,
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

@Composable
fun ErrorView(message: String, onRetry: () -> Unit, modifier: Modifier = Modifier) {
    val c = Cat2Theme.colors
    Column(
        modifier.padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Cat2Icons.Alert, null, tint = c.error, modifier = Modifier.size(40.dp))
        Text("Algo salió mal", color = c.text, style = MaterialTheme.typography.titleMedium)
        Text(message, color = c.textSecondary, style = MaterialTheme.typography.bodyMedium)
        Cat2Button("Reintentar", onRetry, icon = Cat2Icons.Refresh)
    }
}

@Composable
fun EmptyView(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val c = Cat2Theme.colors
    Column(
        modifier.fillMaxWidth().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, null, tint = c.textSecondary, modifier = Modifier.size(40.dp))
        Text(title, color = c.text, style = MaterialTheme.typography.titleMedium)
        Text(message, color = c.textSecondary, style = MaterialTheme.typography.bodyMedium)
        if (actionLabel != null && onAction != null) Cat2Button(actionLabel, onAction)
    }
}

@Composable
fun Cat2ConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val c = Cat2Theme.colors
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surface,
        shape = RoundedCornerShape(24.dp),
        title = { Text(title, color = c.text) },
        text = { Text(message, color = c.textSecondary) },
        confirmButton = { Cat2Button(confirmLabel, onConfirm) },
        dismissButton = { Cat2Button("Cancelar", onDismiss, style = Cat2ButtonStyle.Ghost) },
    )
}
