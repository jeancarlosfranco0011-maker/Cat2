package com.cat2.feature

import com.cat2.mediaengine.SourceAnalyzer
import com.cat2.mediaengine.TransferManager
import com.cat2.shared.platform.ErrorLog
import com.cat2.shared.platform.FolderPicker
import com.cat2.shared.platform.StorageInfoProvider
import com.cat2.shared.repository.DownloadRepository
import com.cat2.shared.repository.HistoryRepository
import com.cat2.shared.repository.LibraryRepository
import com.cat2.shared.repository.SettingsRepository

/** Solicita el permiso de notificaciones cuando la plataforma lo exige (Android 13+). */
interface NotificationPermission {
    fun ensure()
}

object NoNotificationPermission : NotificationPermission {
    override fun ensure() = Unit
}

/** Todo lo que las pantallas necesitan. Las pantallas no crean ni conocen implementaciones concretas. */
class AppServices(
    val downloads: DownloadRepository,
    val library: LibraryRepository,
    val history: HistoryRepository,
    val settings: SettingsRepository,
    val transfers: TransferManager,
    val analyzer: SourceAnalyzer,
    val folderPicker: FolderPicker,
    val storage: StorageInfoProvider,
    val notificationPermission: NotificationPermission,
    val errorLog: ErrorLog,
)
