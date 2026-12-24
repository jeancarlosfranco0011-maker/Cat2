package com.cat2.shared.logic

import com.cat2.shared.repository.DownloadRepository
import com.cat2.shared.repository.HistoryRepository
import com.cat2.shared.repository.LibraryRepository
import com.cat2.shared.repository.SettingsRepository
import kotlinx.coroutines.flow.first

/**
 * Elimina, una sola vez, los datos de demostración y las descargas simuladas de la fase 2.
 * Con el motor real, esos registros no corresponden a archivos existentes.
 */
class LegacyDataCleaner(
    private val downloads: DownloadRepository,
    private val library: LibraryRepository,
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
) {
    suspend fun run() {
        if (settings.getFlag(FLAG)) return
        downloads.snapshot().filter { it.sourceUrl.startsWith("demo://") }.forEach { downloads.delete(it.id) }
        library.observeAll().first()
            .filter { it.path == DEMO_LABEL || it.sourceUrl.startsWith("demo://") }
            .forEach { library.delete(it.id) }
        history.observeAll().first()
            .filter { it.detail == DEMO_LABEL || it.detail == SIMULATED_LABEL }
            .forEach { history.delete(it.id) }
        settings.setFlag(FLAG, true)
    }

    private companion object {
        const val FLAG = "legacy_demo_removed"
        const val DEMO_LABEL = "Datos de demostración"
        const val SIMULATED_LABEL = "Descarga simulada"
    }
}
