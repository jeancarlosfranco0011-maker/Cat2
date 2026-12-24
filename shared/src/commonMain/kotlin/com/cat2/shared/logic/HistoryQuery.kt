package com.cat2.shared.logic

import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.platform.formatDateTime
import com.cat2.shared.platform.localDayNumber

enum class HistoryFilter { ALL, COMPLETED, FAILED, CANCELED }

data class HistoryGroup(val label: String, val entries: List<HistoryEntry>)

/** Búsqueda por título y filtro por resultado. Lógica pura. */
fun List<HistoryEntry>.filterHistory(text: String, filter: HistoryFilter): List<HistoryEntry> {
    val needle = text.trim().lowercase()
    return filter { entry ->
        val typeOk = when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.COMPLETED -> entry.event == HistoryEvent.COMPLETED
            HistoryFilter.FAILED -> entry.event == HistoryEvent.FAILED
            HistoryFilter.CANCELED -> entry.event == HistoryEvent.CANCELED
        }
        typeOk && (needle.isEmpty() || entry.title.lowercase().contains(needle))
    }
}

/** Agrupa por día (Hoy, Ayer o la fecha) con lo más reciente primero. */
fun groupHistoryByDay(entries: List<HistoryEntry>, nowMillis: Long): List<HistoryGroup> {
    val today = localDayNumber(nowMillis)
    val groups = mutableListOf<HistoryGroup>()
    var currentDay = Long.MIN_VALUE
    var bucket = mutableListOf<HistoryEntry>()
    var label = ""
    for (entry in entries.sortedByDescending { it.timestamp }) {
        val day = localDayNumber(entry.timestamp)
        if (day != currentDay) {
            if (bucket.isNotEmpty()) groups += HistoryGroup(label, bucket)
            bucket = mutableListOf()
            currentDay = day
            label = when (today - day) {
                0L -> "Hoy"
                1L -> "Ayer"
                else -> formatDateTime(entry.timestamp).substringBefore(' ')
            }
        }
        bucket += entry
    }
    if (bucket.isNotEmpty()) groups += HistoryGroup(label, bucket)
    return groups
}
