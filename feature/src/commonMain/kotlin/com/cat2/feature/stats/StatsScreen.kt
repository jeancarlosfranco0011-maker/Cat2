package com.cat2.feature.stats

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.cat2.core.components.Cat2Card
import com.cat2.core.components.UiStateContent
import com.cat2.core.components.rememberUiState
import com.cat2.core.theme.Cat2Theme
import com.cat2.core.theme.LocalCompact
import com.cat2.feature.AppServices
import com.cat2.feature.common.ScreenColumn
import com.cat2.shared.logic.StatsCalculator
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.model.DayCount
import com.cat2.shared.model.Stats
import com.cat2.shared.platform.nowMillis
import kotlinx.coroutines.flow.combine

@Composable
fun StatsScreen(services: AppServices) {
    val holder = rememberUiState(services) {
        combine(services.history.observeAll(), services.library.observeAll()) { history, library ->
            StatsCalculator.compute(history, library, nowMillis())
        }
    }
    val c = Cat2Theme.colors
    UiStateContent(holder) { stats ->
        ScreenColumn(title = "Estadísticas", subtitle = "Calculadas con tu historial y tu biblioteca reales") {
            item {
                val cards = listOf(
                    "Completadas" to stats.completed.toString(),
                    "Con error" to stats.failed.toString(),
                    "Canceladas" to stats.canceled.toString(),
                    "Descargado" to formatBytes(stats.downloadedBytes),
                    "Tasa de éxito" to "${stats.successRatePercent} %",
                    "Tamaño medio" to formatBytes(stats.averageSizeBytes),
                    "Archivo mayor" to formatBytes(stats.largestBytes),
                    "Velocidad media" to if (stats.averageSpeedBps > 0) "${formatBytes(stats.averageSpeedBps)}/s" else "—",
                )
                if (LocalCompact.current) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.chunked(2).forEach { pair ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { StatCard(it.first, it.second, Modifier.weight(1f)) }
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        cards.chunked(4).forEach { row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                row.forEach { StatCard(it.first, it.second, Modifier.weight(1f)) }
                            }
                        }
                    }
                }
            }
            item { WeekChart(stats) }
            item { TypeSplit(stats) }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier) {
    val c = Cat2Theme.colors
    Cat2Card(modifier) {
        Text(label, color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
        Text(value, Modifier.padding(top = 4.dp), color = c.text, style = MaterialTheme.typography.headlineMedium)
    }
}

@Composable
private fun WeekChart(stats: Stats) {
    val days: List<DayCount> = stats.last7Days
    val c = Cat2Theme.colors
    val max = (days.maxOfOrNull { it.count } ?: 0).coerceAtLeast(1)
    Cat2Card(Modifier.fillMaxWidth()) {
        Text("Descargas completadas, últimos 7 días", color = c.text, style = MaterialTheme.typography.titleMedium)
        val trend = when {
            stats.thisWeek > stats.previousWeek -> "más que"
            stats.thisWeek < stats.previousWeek -> "menos que"
            else -> "igual que"
        }
        Text(
            "Esta semana: ${stats.thisWeek} (${trend} la anterior: ${stats.previousWeek})",
            color = c.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            days.forEach { day ->
                val height: Dp by animateDpAsState((12 + 100 * day.count / max).dp, tween(400), label = "bar")
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.count.toString(), color = c.textSecondary, style = MaterialTheme.typography.labelSmall)
                    Box(
                        Modifier.padding(vertical = 4.dp).width(28.dp).height(height).clip(RoundedCornerShape(8.dp))
                            .background(Brush.verticalGradient(listOf(c.primary, c.secondary))),
                    )
                    Text(day.label, color = c.textSecondary, style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun TypeSplit(stats: Stats) {
    val c = Cat2Theme.colors
    val total = (stats.videoItems + stats.audioItems).coerceAtLeast(1)
    Cat2Card(Modifier.fillMaxWidth()) {
        Text("Biblioteca por tipo", color = c.text, style = MaterialTheme.typography.titleMedium)
        Row(Modifier.fillMaxWidth().padding(top = 12.dp).height(12.dp).clip(RoundedCornerShape(50)).background(c.surfaceRaised)) {
            if (stats.videoItems > 0) Box(Modifier.weight(stats.videoItems.toFloat()).height(12.dp).background(c.primary))
            if (stats.audioItems > 0) Box(Modifier.weight(stats.audioItems.toFloat()).height(12.dp).background(c.secondary))
        }
        Text(
            "Vídeo: ${stats.videoItems} (${100 * stats.videoItems / total} %, ${formatBytes(stats.videoBytes)}) · " +
                "Audio: ${stats.audioItems} (${100 * stats.audioItems / total} %, ${formatBytes(stats.audioBytes)})",
            Modifier.padding(top = 8.dp),
            color = c.textSecondary,
            style = MaterialTheme.typography.bodySmall,
        )
    }
}
