package com.cat2.shared.logic

import com.cat2.shared.model.DayCount
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.MediaType
import com.cat2.shared.model.Stats
import com.cat2.shared.platform.localDayNumber

object StatsCalculator {
    private val weekdayLetters = listOf("L", "M", "X", "J", "V", "S", "D")

    fun compute(history: List<HistoryEntry>, library: List<LibraryItem>, nowMillis: Long): Stats {
        val today = localDayNumber(nowMillis)
        val completedEntries = history.filter { it.event == HistoryEvent.COMPLETED }
        val last7 = (6 downTo 0).map { offset ->
            val day = today - offset
            val count = completedEntries.count { localDayNumber(it.timestamp) == day }
            // El día 0 (1970-01-01) fue jueves: con lunes = 0, el índice es (día + 3) % 7.
            DayCount(weekdayLetters[((day + 3) % 7).toInt()], count)
        }
        val completedDays = completedEntries.map { localDayNumber(it.timestamp) }
        val finishedCount = completedEntries.size + history.count { it.event == HistoryEvent.FAILED }
        val sizes = completedEntries.map { it.sizeBytes }.filter { it > 0 }
        val speeds = completedEntries.map { it.avgSpeedBps }.filter { it > 0 }
        return Stats(
            totalEvents = history.size,
            completed = completedEntries.size,
            failed = history.count { it.event == HistoryEvent.FAILED },
            canceled = history.count { it.event == HistoryEvent.CANCELED },
            downloadedBytes = completedEntries.sumOf { it.sizeBytes },
            libraryItems = library.size,
            videoItems = library.count { it.mediaType == MediaType.VIDEO },
            audioItems = library.count { it.mediaType == MediaType.AUDIO },
            last7Days = last7,
            successRatePercent = if (finishedCount > 0) completedEntries.size * 100 / finishedCount else 0,
            averageSizeBytes = if (sizes.isNotEmpty()) sizes.sum() / sizes.size else 0,
            largestBytes = sizes.maxOrNull() ?: 0,
            videoBytes = library.filter { it.mediaType == MediaType.VIDEO }.sumOf { it.sizeBytes },
            audioBytes = library.filter { it.mediaType == MediaType.AUDIO }.sumOf { it.sizeBytes },
            thisWeek = completedDays.count { it in (today - 6)..today },
            previousWeek = completedDays.count { it in (today - 13)..(today - 7) },
            averageSpeedBps = if (speeds.isNotEmpty()) speeds.sum() / speeds.size else 0,
        )
    }
}
