package com.cat2.core.data

import com.cat2.shared.model.AppSettings
import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.OrganizationMode
import com.cat2.shared.model.StorageSettings
import com.cat2.shared.model.ThemeMode
import com.cat2.shared.repository.DownloadRepository
import com.cat2.shared.repository.HistoryRepository
import com.cat2.shared.repository.LibraryRepository
import com.cat2.shared.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

class RoomDownloadRepository(private val dao: DownloadDao) : DownloadRepository {
    override fun observeAll(): Flow<List<DownloadItem>> = dao.observeAll().map { list -> list.map { it.toModel() } }
    override suspend fun snapshot(): List<DownloadItem> = dao.all().map { it.toModel() }
    override suspend fun get(id: String): DownloadItem? = dao.get(id)?.toModel()
    override suspend fun upsert(item: DownloadItem) = dao.upsert(item.toEntity())
    override suspend fun delete(id: String) = dao.delete(id)
    override suspend fun deleteFinished() = dao.deleteFinished()
}

class RoomLibraryRepository(private val dao: LibraryDao) : LibraryRepository {
    override fun observeAll(): Flow<List<LibraryItem>> = dao.observeAll().map { list -> list.map { it.toModel() } }
    override suspend fun upsert(item: LibraryItem) = dao.upsert(item.toEntity())
    override suspend fun delete(id: String) = dao.delete(id)
    override suspend fun clear() = dao.clear()
}

class RoomHistoryRepository(private val dao: HistoryDao) : HistoryRepository {
    override fun observeAll(): Flow<List<HistoryEntry>> = dao.observeAll().map { list -> list.map { it.toModel() } }
    override suspend fun add(entry: HistoryEntry) = dao.upsert(entry.toEntity())
    override suspend fun trim(maxEntries: Int) = dao.trim(maxEntries.coerceAtLeast(100))
    override suspend fun delete(id: Long) = dao.delete(id)
    override suspend fun clear() = dao.clear()
}

/** Las preferencias se guardan en una tabla clave-valor de la misma base de datos. */
class RoomSettingsRepository(private val dao: SettingsDao) : SettingsRepository {
    override fun observe(): Flow<AppSettings> = dao.observeAll().map { rows ->
        val values = rows.associate { it.key to it.value }
        val location = values[KEY_STORAGE_LOCATION]
        AppSettings(
            themeMode = enumOr(values[KEY_THEME].orEmpty(), ThemeMode.SYSTEM),
            storage = StorageSettings(location, if (location != null) values[KEY_STORAGE_LABEL] else null),
            maxConcurrentDownloads = (values[KEY_MAX_CONCURRENT]?.toIntOrNull() ?: AppSettings().maxConcurrentDownloads)
                .coerceIn(AppSettings.MIN_CONCURRENT, AppSettings.MAX_CONCURRENT),
            autoRetry = values[KEY_AUTO_RETRY]?.let { it == "true" } ?: true,
            maxRetries = (values[KEY_MAX_RETRIES]?.toIntOrNull() ?: AppSettings().maxRetries)
                .coerceIn(AppSettings.MIN_RETRIES, AppSettings.MAX_RETRIES),
            organization = enumOr(values[KEY_ORGANIZATION].orEmpty(), OrganizationMode.NONE),
        )
    }

    override suspend fun current(): AppSettings = observe().first()

    override suspend fun setThemeMode(mode: ThemeMode) = dao.upsert(SettingEntity(KEY_THEME, mode.name))

    override suspend fun setMaxConcurrentDownloads(value: Int) = dao.upsert(
        SettingEntity(
            KEY_MAX_CONCURRENT,
            value.coerceIn(AppSettings.MIN_CONCURRENT, AppSettings.MAX_CONCURRENT).toString(),
        ),
    )

    override suspend fun setAutoRetry(enabled: Boolean) = dao.upsert(SettingEntity(KEY_AUTO_RETRY, enabled.toString()))

    override suspend fun setMaxRetries(value: Int) = dao.upsert(
        SettingEntity(KEY_MAX_RETRIES, value.coerceIn(AppSettings.MIN_RETRIES, AppSettings.MAX_RETRIES).toString()),
    )

    override suspend fun setOrganization(mode: OrganizationMode) = dao.upsert(SettingEntity(KEY_ORGANIZATION, mode.name))

    override suspend fun setCustomStorage(storage: StorageSettings) {
        val location = storage.customLocation ?: return resetStorage()
        dao.upsert(SettingEntity(KEY_STORAGE_LOCATION, location))
        dao.upsert(SettingEntity(KEY_STORAGE_LABEL, storage.customLabel ?: location))
    }

    override suspend fun resetStorage() {
        dao.delete(KEY_STORAGE_LOCATION)
        dao.delete(KEY_STORAGE_LABEL)
    }

    override suspend fun getFlag(name: String): Boolean = dao.get(FLAG_PREFIX + name)?.value == "true"

    override suspend fun setFlag(name: String, value: Boolean) =
        dao.upsert(SettingEntity(FLAG_PREFIX + name, value.toString()))

    private companion object {
        const val KEY_THEME = "theme_mode"
        const val KEY_MAX_CONCURRENT = "max_concurrent"
        const val KEY_STORAGE_LOCATION = "storage_location"
        const val KEY_STORAGE_LABEL = "storage_label"
        const val KEY_AUTO_RETRY = "auto_retry"
        const val KEY_MAX_RETRIES = "max_retries"
        const val KEY_ORGANIZATION = "organization"
        const val FLAG_PREFIX = "flag_"
    }
}
