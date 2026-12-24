package com.cat2.shared.repository

import com.cat2.shared.model.AppSettings
import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.OrganizationMode
import com.cat2.shared.model.StorageSettings
import com.cat2.shared.model.ThemeMode
import kotlinx.coroutines.flow.Flow

interface DownloadRepository {
    fun observeAll(): Flow<List<DownloadItem>>
    suspend fun snapshot(): List<DownloadItem>
    suspend fun get(id: String): DownloadItem?
    suspend fun upsert(item: DownloadItem)
    suspend fun delete(id: String)
    suspend fun deleteFinished()
}

interface LibraryRepository {
    fun observeAll(): Flow<List<LibraryItem>>
    suspend fun upsert(item: LibraryItem)
    suspend fun delete(id: String)
    suspend fun clear()
}

interface HistoryRepository {
    fun observeAll(): Flow<List<HistoryEntry>>
    suspend fun add(entry: HistoryEntry)
    suspend fun delete(id: Long)
    suspend fun clear()

    /** Conserva solo los [maxEntries] eventos más recientes (el historial no crece sin límite). */
    suspend fun trim(maxEntries: Int)
}

interface SettingsRepository {
    fun observe(): Flow<AppSettings>
    suspend fun current(): AppSettings
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setMaxConcurrentDownloads(value: Int)
    suspend fun setAutoRetry(enabled: Boolean)
    suspend fun setMaxRetries(value: Int)
    suspend fun setOrganization(mode: OrganizationMode)
    suspend fun setCustomStorage(storage: StorageSettings)
    suspend fun resetStorage()
    suspend fun getFlag(name: String): Boolean
    suspend fun setFlag(name: String, value: Boolean)
}
