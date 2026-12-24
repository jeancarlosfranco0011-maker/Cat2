package com.cat2.app

import com.cat2.core.data.AppDatabase
import com.cat2.core.data.RoomDownloadRepository
import com.cat2.core.data.RoomHistoryRepository
import com.cat2.core.data.RoomLibraryRepository
import com.cat2.core.data.RoomSettingsRepository
import com.cat2.feature.AppServices
import com.cat2.feature.NotificationPermission
import com.cat2.mediaengine.ArchiveOrgProvider
import com.cat2.mediaengine.DirectUrlProvider
import com.cat2.mediaengine.FileVerifier
import com.cat2.mediaengine.HttpMediaEngine
import com.cat2.mediaengine.ProviderRegistry
import com.cat2.mediaengine.SourceAnalyzer
import com.cat2.mediaengine.TransferFiles
import com.cat2.mediaengine.TransferManager
import com.cat2.mediaengine.createHttpFetcher
import com.cat2.shared.logic.LegacyDataCleaner
import com.cat2.shared.platform.ErrorLog
import com.cat2.shared.platform.FolderPicker
import com.cat2.shared.platform.StorageInfoProvider
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

private const val USER_AGENT = "Cat2/0.2 (transferencias autorizadas)"

/**
 * Único lugar donde se conectan las piezas: base de datos, repositorios, proveedores, motor y gestor.
 * El ámbito de corrutinas es de la aplicación (no de la ventana ni de la pantalla): las transferencias
 * siguen mientras Cat2 esté en ejecución.
 */
fun createAppServices(
    database: AppDatabase,
    folderPicker: FolderPicker,
    storage: StorageInfoProvider,
    files: TransferFiles,
    notificationPermission: NotificationPermission,
    errorLog: ErrorLog,
): AppServices {
    // Un fallo inesperado en una corrutina se registra y no derriba la aplicación ni las demás transferencias.
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, error -> errorLog.log("Error no controlado en una tarea en segundo plano", error) },
    )
    val downloads = RoomDownloadRepository(database.downloadDao())
    val library = RoomLibraryRepository(database.libraryDao())
    val history = RoomHistoryRepository(database.historyDao())
    val settings = RoomSettingsRepository(database.settingsDao())

    val http = createHttpFetcher(USER_AGENT)
    val analyzer = SourceAnalyzer(ProviderRegistry(listOf(ArchiveOrgProvider(http), DirectUrlProvider(http))))
    val manager = TransferManager(
        scope = scope,
        downloads = downloads,
        library = library,
        history = history,
        settings = settings,
        storage = storage,
        engine = HttpMediaEngine(http, files),
        files = files,
        verifier = FileVerifier(files),
        errorLog = errorLog,
    )
    scope.launch {
        // Antes de arrancar la cola: retira los datos simulados de la fase 2.
        LegacyDataCleaner(downloads, library, history, settings).run()
        manager.start()
    }
    return AppServices(
        downloads, library, history, settings, manager, analyzer, folderPicker, storage, notificationPermission, errorLog,
    )
}
