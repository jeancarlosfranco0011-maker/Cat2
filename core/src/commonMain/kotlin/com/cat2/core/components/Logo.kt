package com.cat2.core.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Arrangement.spacedBy
import com.cat2.core.theme.Cat2Theme
import com.cat2.core.theme.DarkCat2Colors

/**
 * Marca de Cat2 (cabeza de gato con flecha de descarga) en una cuadrícula de 96 unidades.
 * Debe coincidir con branding/cat2-logo.svg y con el icono adaptable de Android.
 */
fun DrawScope.drawCat2Logo(primary: Color, secondary: Color, background: Color, withBackground: Boolean = true) {
    val s = size.minDimension / 96f
    if (withBackground) {
        drawRoundRect(color = background, cornerRadius = CornerRadius(22f * s), size = Size(96f * s, 96f * s))
    }
    val head = Path().apply {
        moveTo(24f * s, 60f * s)
        lineTo(24f * s, 24f * s)
        lineTo(40f * s, 36f * s)
        lineTo(56f * s, 36f * s)
        lineTo(72f * s, 24f * s)
        lineTo(72f * s, 60f * s)
        quadraticTo(72f * s, 74f * s, 48f * s, 74f * s)
        quadraticTo(24f * s, 74f * s, 24f * s, 60f * s)
        close()
    }
    val brush = Brush.linearGradient(
        colors = listOf(primary, secondary),
        start = Offset(24f * s, 24f * s),
        end = Offset(72f * s, 74f * s),
    )
    drawPath(head, brush)
    drawPath(head, brush, style = Stroke(width = 4f * s, join = StrokeJoin.Round))
    val arrowWidth = 5f * s
    drawLine(background, Offset(48f * s, 44f * s), Offset(48f * s, 62f * s), arrowWidth, StrokeCap.Round)
    drawLine(background, Offset(41f * s, 55f * s), Offset(48f * s, 62f * s), arrowWidth, StrokeCap.Round)
    drawLine(background, Offset(55f * s, 55f * s), Offset(48f * s, 62f * s), arrowWidth, StrokeCap.Round)
}

@Composable
fun Cat2Logo(size: Dp, modifier: Modifier = Modifier, withBackground: Boolean = true) {
    val c = Cat2Theme.colors
    Canvas(modifier.size(size)) {
        drawCat2Logo(c.primary, c.secondary, if (c.isDark) c.background else DarkCat2Colors.background, withBackground)
    }
}

@Composable
fun Cat2Wordmark(logoSize: Dp = 36.dp) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = spacedBy(10.dp)) {
        Cat2Logo(logoSize)
        Text(
            "Cat2",
            color = Cat2Theme.colors.text,
            fontSize = (logoSize.value * 0.62f).sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** Painter con la marca, para el icono de la ventana de escritorio. */
class Cat2LogoPainter : Painter() {
    override val intrinsicSize: Size = Size(256f, 256f)

    override fun DrawScope.onDraw() {
        drawCat2Logo(DarkCat2Colors.primary, DarkCat2Colors.secondary, DarkCat2Colors.background)
    }
}
