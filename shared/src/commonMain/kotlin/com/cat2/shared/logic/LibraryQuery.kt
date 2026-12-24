package com.cat2.shared.logic

import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.MediaType

enum class LibraryFilter { ALL, VIDEO, AUDIO }

enum class LibrarySort { RECENT, NAME, SIZE }

/** Búsqueda, filtro y orden de la biblioteca. Lógica pura, sin interfaz. */
fun List<LibraryItem>.query(
    text: String,
    filter: LibraryFilter,
    sort: LibrarySort,
): List<LibraryItem> {
    val needle = text.trim().lowercase()
    val filtered = filter { item ->
        val typeOk = when (filter) {
            LibraryFilter.ALL -> true
            LibraryFilter.VIDEO -> item.mediaType == MediaType.VIDEO
            LibraryFilter.AUDIO -> item.mediaType == MediaType.AUDIO
        }
        typeOk && (needle.isEmpty() || item.title.lowercase().contains(needle))
    }
    return when (sort) {
        LibrarySort.RECENT -> filtered.sortedByDescending { it.addedAt }
        LibrarySort.NAME -> filtered.sortedBy { it.title.lowercase() }
        LibrarySort.SIZE -> filtered.sortedByDescending { it.sizeBytes }
    }
}
