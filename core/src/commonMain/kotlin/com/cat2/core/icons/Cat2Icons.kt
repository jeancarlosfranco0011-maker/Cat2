package com.cat2.core.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.unit.dp

private fun strokeIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).apply {
        paths.forEach { d ->
            addPath(
                pathData = addPathNodes(d),
                fill = null,
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

/**
 * Iconos de línea (cuadrícula 24, trazo 2, extremos redondeados) para toda la app.
 * Las trayectorias derivan del conjunto Feather (licencia MIT); ver docs/DEPENDENCIES.md.
 */
object Cat2Icons {
    val Home by lazy {
        strokeIcon("home", "M3 9l9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 22V12h6v10")
    }
    val Download by lazy {
        strokeIcon("download", "M21 15v4a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2v-4", "M7 10l5 5 5-5", "M12 15V3")
    }
    val Library by lazy {
        strokeIcon("library", "M22 19a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2V5a2 2 0 0 1 2-2h5l2 3h9a2 2 0 0 1 2 2z")
    }
    val History by lazy {
        strokeIcon("history", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z", "M12 6v6l4 2")
    }
    val Stats by lazy { strokeIcon("stats", "M18 20V10", "M12 20V4", "M6 20v-6") }
    val Settings by lazy {
        strokeIcon(
            "settings",
            "M4 21v-7", "M4 10V3", "M12 21v-9", "M12 8V3", "M20 21v-5", "M20 12V3",
            "M1 14h6", "M9 8h6", "M17 16h6",
        )
    }
    val Plus by lazy { strokeIcon("plus", "M12 5v14", "M5 12h14") }
    val Minus by lazy { strokeIcon("minus", "M5 12h14") }
    val Close by lazy { strokeIcon("close", "M18 6L6 18", "M6 6l12 12") }
    val Play by lazy { strokeIcon("play", "M5 3l14 9-14 9z") }
    val Pause by lazy { strokeIcon("pause", "M6 4h4v16H6z", "M14 4h4v16h-4z") }
    val Trash by lazy {
        strokeIcon(
            "trash", "M3 6h18", "M19 6l-1 14a2 2 0 0 1-2 2H8a2 2 0 0 1-2-2L5 6",
            "M8 6V4a2 2 0 0 1 2-2h4a2 2 0 0 1 2 2v2",
        )
    }
    val Check by lazy { strokeIcon("check", "M20 6L9 17l-5-5") }
    val Alert by lazy {
        strokeIcon("alert", "M12 2a10 10 0 1 0 0 20a10 10 0 1 0 0-20z", "M12 8v4", "M12 16h.01")
    }
    val Search by lazy {
        strokeIcon("search", "M11 3a8 8 0 1 0 0 16a8 8 0 1 0 0-16z", "M21 21l-4.35-4.35")
    }
    val Refresh by lazy {
        strokeIcon(
            "refresh", "M23 4v6h-6", "M1 20v-6h6",
            "M3.51 9a9 9 0 0 1 14.85-3.36L23 10M1 14l4.64 4.36A9 9 0 0 0 20.49 15",
        )
    }
    val Video by lazy {
        strokeIcon("video", "M23 7l-7 5 7 5V7z", "M3 5h13a2 2 0 0 1 2 2v10a2 2 0 0 1-2 2H3a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2z")
    }
    val Music by lazy {
        strokeIcon(
            "music", "M9 18V5l12-2v13", "M6 15a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
            "M18 13a3 3 0 1 0 0 6a3 3 0 1 0 0-6z",
        )
    }
}
