package com.cat2.shared

import com.cat2.shared.logic.HistoryFilter
import com.cat2.shared.logic.LogRedactor
import com.cat2.shared.logic.LibraryFilter
import com.cat2.shared.logic.LibrarySort
import com.cat2.shared.logic.StatsCalculator
import com.cat2.shared.logic.filterHistory
import com.cat2.shared.logic.formatBytes
import com.cat2.shared.logic.groupHistoryByDay
import com.cat2.shared.logic.formatDuration
import com.cat2.shared.logic.query
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.MediaType
import com.cat2.shared.platform.nowMillis
import kotlin.test.Test
import kotlin.test.assertEquals

class LogicTest {
    private fun item(id: String, title: String, type: MediaType, size: Long, added: Long) =
        LibraryItem(id, title, type, size, 60, "x", added, "demo://x")

    @Test
    fun formatBytes_formatsUnits() {
        assertEquals("512 B", formatBytes(512))
        assertEquals("1,0 KB", formatBytes(1024))
        assertEquals("1,5 MB", formatBytes(1_572_864))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("1:05", formatDuration(65))
        assertEquals("1:01:01", formatDuration(3661))
    }

    @Test
    fun libraryQuery_filtersSearchesAndSorts() {
        val items = listOf(
            item("1", "Beta video", MediaType.VIDEO, 300, 1),
            item("2", "Alfa audio", MediaType.AUDIO, 100, 3),
            item("3", "Gamma video", MediaType.VIDEO, 200, 2),
        )
        assertEquals(listOf("2", "3", "1"), items.query("", LibraryFilter.ALL, LibrarySort.RECENT).map { it.id })
        assertEquals(listOf("2", "1", "3"), items.query("", LibraryFilter.ALL, LibrarySort.NAME).map { it.id })
        assertEquals(listOf("1", "3"), items.query("", LibraryFilter.VIDEO, LibrarySort.SIZE).map { it.id })
        assertEquals(listOf("3"), items.query("gamma", LibraryFilter.ALL, LibrarySort.NAME).map { it.id })
    }

    @Test
    fun stats_countsEventsAndBytes() {
        val now = nowMillis()
        val history = listOf(
            HistoryEntry(1, "a", HistoryEvent.COMPLETED, 1000, now, null),
            HistoryEntry(2, "b", HistoryEvent.COMPLETED, 500, now, null),
            HistoryEntry(3, "c", HistoryEvent.FAILED, 0, now, null),
        )
        val stats = StatsCalculator.compute(history, emptyList(), now)
        assertEquals(2, stats.completed)
        assertEquals(1, stats.failed)
        assertEquals(1500L, stats.downloadedBytes)
        assertEquals(7, stats.last7Days.size)
        assertEquals(2, stats.last7Days.last().count)
    }

    @Test
    fun stats_extendedFigures() {
        val now = nowMillis()
        val day = 86_400_000L
        val history = listOf(
            HistoryEntry(1, "a", HistoryEvent.COMPLETED, 1_000, now, null, 500),
            HistoryEntry(2, "b", HistoryEvent.COMPLETED, 3_000, now - 8 * day, null, 1_500),
            HistoryEntry(3, "c", HistoryEvent.FAILED, 0, now, null),
            HistoryEntry(4, "d", HistoryEvent.CANCELED, 0, now, null),
        )
        val library = listOf(
            LibraryItem("1", "v", MediaType.VIDEO, 100, 1, "p", 1, "u"),
            LibraryItem("2", "m", MediaType.AUDIO, 40, 1, "p", 1, "u"),
        )
        val stats = StatsCalculator.compute(history, library, now)
        assertEquals(66, stats.successRatePercent)
        assertEquals(2_000L, stats.averageSizeBytes)
        assertEquals(3_000L, stats.largestBytes)
        assertEquals(100L, stats.videoBytes)
        assertEquals(40L, stats.audioBytes)
        assertEquals(1, stats.thisWeek)
        assertEquals(1, stats.previousWeek)
        assertEquals(1_000L, stats.averageSpeedBps)
    }

    @Test
    fun history_filtersSearchesAndGroupsByDay() {
        val now = nowMillis()
        val day = 86_400_000L
        val entries = listOf(
            HistoryEntry(1, "Concierto", HistoryEvent.COMPLETED, 10, now, null),
            HistoryEntry(2, "Concierto en vivo", HistoryEvent.FAILED, 0, now - 1_000, null),
            HistoryEntry(3, "Entrevista", HistoryEvent.COMPLETED, 10, now - day, null),
            HistoryEntry(4, "Documental", HistoryEvent.CANCELED, 0, now - 5 * day, null),
        )
        assertEquals(listOf(1L, 2L), entries.filterHistory("concierto", HistoryFilter.ALL).map { it.id })
        assertEquals(listOf(2L), entries.filterHistory("concierto", HistoryFilter.FAILED).map { it.id })
        assertEquals(listOf(1L, 3L), entries.filterHistory("", HistoryFilter.COMPLETED).map { it.id })
        val groups = groupHistoryByDay(entries, now)
        assertEquals("Hoy", groups[0].label)
        assertEquals(2, groups[0].entries.size)
        assertEquals("Ayer", groups[1].label)
        assertEquals(3, groups.size)
    }

    @Test
    fun logRedactor_hidesCredentialsAndQueryTokens() {
        val text = "Fallo en https://usuario:clave@host.com/a/b.mp4?token=SECRETO&x=1#frag y también http://otro.org/v.mp3"
        val redacted = LogRedactor.redact(text)
        assertEquals("Fallo en https://[usuario]@host.com/a/b.mp4?[oculto] y también http://otro.org/v.mp3", redacted)
        assertEquals("sin enlaces", LogRedactor.redact("sin enlaces"))
    }
}
