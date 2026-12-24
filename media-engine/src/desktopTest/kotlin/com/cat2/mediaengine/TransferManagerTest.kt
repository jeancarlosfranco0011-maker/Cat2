package com.cat2.mediaengine

import com.cat2.shared.model.AppSettings
import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.DownloadStatus
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.model.MediaType
import com.cat2.shared.model.OrganizationMode
import com.cat2.shared.model.StorageSettings
import com.cat2.shared.model.ThemeMode
import com.cat2.shared.platform.StorageInfoProvider
import com.cat2.shared.repository.DownloadRepository
import com.cat2.shared.repository.HistoryRepository
import com.cat2.shared.repository.LibraryRepository
import com.cat2.shared.repository.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

private class MemDownloads : DownloadRepository {
    val state = MutableStateFlow<List<DownloadItem>>(emptyList())
    override fun observeAll(): Flow<List<DownloadItem>> = state
    override suspend fun snapshot() = state.value
    override suspend fun get(id: String) = state.value.firstOrNull { it.id == id }
    override suspend fun upsert(item: DownloadItem) {
        state.update { list -> list.filter { it.id != item.id } + item }
    }
    override suspend fun delete(id: String) {
        state.update { list -> list.filter { it.id != id } }
    }
    override suspend fun deleteFinished() {
        state.update { list -> list.filter { !it.isFinished } }
    }
}

private class MemLibrary : LibraryRepository {
    val state = MutableStateFlow<List<LibraryItem>>(emptyList())
    override fun observeAll(): Flow<List<LibraryItem>> = state
    override suspend fun upsert(item: LibraryItem) {
        state.update { list -> list.filter { it.id != item.id } + item }
    }
    override suspend fun delete(id: String) {
        state.update { list -> list.filter { it.id != id } }
    }
    override suspend fun clear() {
        state.value = emptyList()
    }
}

private class MemHistory : HistoryRepository {
    val state = MutableStateFlow<List<HistoryEntry>>(emptyList())
    private var next = 1L
    override fun observeAll(): Flow<List<HistoryEntry>> = state
    override suspend fun add(entry: HistoryEntry) {
        val saved = entry.copy(id = next++)
        state.update { list -> list + saved }
    }
    var trimmedTo: Int? = null
    override suspend fun trim(maxEntries: Int) {
        trimmedTo = maxEntries
    }
    override suspend fun delete(id: Long) {
        state.update { list -> list.filter { it.id != id } }
    }
    override suspend fun clear() {
        state.value = emptyList()
    }
}

private class MemSettings(var maxConcurrent: Int = 2) : SettingsRepository {
    private val state = MutableStateFlow(AppSettings(maxConcurrentDownloads = maxConcurrent))
    private val flags = mutableMapOf<String, Boolean>()
    override fun observe(): Flow<AppSettings> = state
    override suspend fun current() = state.value
    override suspend fun setThemeMode(mode: ThemeMode) {
        state.value = state.value.copy(themeMode = mode)
    }
    override suspend fun setMaxConcurrentDownloads(value: Int) {
        state.value = state.value.copy(maxConcurrentDownloads = value)
    }
    override suspend fun setAutoRetry(enabled: Boolean) {
        state.value = state.value.copy(autoRetry = enabled)
    }
    override suspend fun setMaxRetries(value: Int) {
        state.value = state.value.copy(maxRetries = value)
    }
    override suspend fun setOrganization(mode: OrganizationMode) {
        state.value = state.value.copy(organization = mode)
    }
    override suspend fun setCustomStorage(storage: StorageSettings) {
        state.value = state.value.copy(storage = storage)
    }
    override suspend fun resetStorage() {
        state.value = state.value.copy(storage = StorageSettings())
    }
    override suspend fun getFlag(name: String) = flags[name] == true
    override suspend fun setFlag(name: String, value: Boolean) {
        flags[name] = value
    }
}

class TransferManagerTest {
    private val root = tempDir()
    private val outDir = File(root, "salida")
    private val files = JvmTransferFiles(File(root, "partes"))
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val downloads = MemDownloads()
    private val library = MemLibrary()
    private val history = MemHistory()
    private val settings = MemSettings()
    private val servers = mutableListOf<TestServer>()
    private val unusableFolders = mutableSetOf<String>()
    private val storage = object : StorageInfoProvider {
        override fun defaultLocation() = outDir.absolutePath
        override fun defaultLabel() = "prueba"
        override fun isUsable(location: String) = location !in unusableFolders
    }
    private val manager = TransferManager(
        scope, downloads, library, history, settings, storage,
        HttpMediaEngine(JvmHttpFetcher("Cat2-test", NetworkPolicy.Permissive), files), files, FileVerifier(files),
        retryPolicy = RetryPolicy(baseDelayMs = 50, maxDelayMs = 200),
    ).also { it.start() }

    @AfterTest fun cleanup() {
        scope.cancel()
        servers.forEach { it.stop() }
        root.deleteRecursively()
    }

    private fun server(data: ByteArray, block: (ByteArray) -> TestServer = { TestServer(it) }) =
        block(data).also { servers += it }

    private fun sourceFor(url: String, size: Long, checksum: Checksum? = null): Pair<SourceInfo, MediaFormat> {
        val format = MediaFormat("f", "MP4 · original", "mp4", MediaType.VIDEO, 1, null, null, size, 60, url, checksum, true)
        val info = SourceInfo(
            "direct", "Enlace directo", url, "Vídeo de prueba", null, null, 60,
            Authorization.OWN_CONTENT, "Contenido propio (declarado por ti)", null, listOf(format),
        )
        return info to format
    }

    private suspend fun waitFor(timeoutMs: Long = 20_000, condition: suspend () -> Boolean) {
        withTimeout(timeoutMs) { while (!condition()) delay(40) }
    }

    private suspend fun statusOf(id: String) = downloads.get(id)?.status

    @Test fun completesVerifiesAndSavesToLibrary() = runBlocking {
        val data = mp4Bytes(800_000)
        val s = server(data)
        val sha1 = files.run {
            val tmp = File(root, "ref.bin").also { it.writeBytes(data) }
            checksum(tmp.absolutePath, ChecksumAlgorithm.SHA1)
        }
        val (info, format) = sourceFor(s.url, data.size.toLong(), Checksum(ChecksumAlgorithm.SHA1, sha1))
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }

        val saved = library.state.value.single()
        assertTrue(saved.verified)
        assertEquals("sha1:$sha1", saved.checksum)
        assertEquals(data.size.toLong(), saved.sizeBytes)
        assertContentEquals(data, File(saved.path).readBytes())
        assertEquals(HistoryEvent.COMPLETED, history.state.value.single().event)
        assertFalse(File(files.partPath(item.id)).exists())
        assertEquals(ActiveSummary.Idle.activeCount, manager.activeSummary.first { !it.hasWork }.activeCount)
    }

    @Test fun reportsErrorAndRetrySucceeds() = runBlocking {
        val data = mp4Bytes(200_000)
        settings.setAutoRetry(false)
        val s = server(data) { TestServer(it, failFirstRequestsWith = 503) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        val failed = downloads.get(item.id)!!
        assertTrue(failed.errorMessage!!.isNotBlank())
        assertEquals(HistoryEvent.FAILED, history.state.value.single().event)

        manager.retry(item.id)
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertContentEquals(data, File(library.state.value.single().path).readBytes())
    }

    @Test fun failedVerificationDiscardsFileAndNeverReachesLibrary() = runBlocking {
        val data = mp4Bytes(100_000)
        val s = server(data)
        val (info, format) = sourceFor(s.url, data.size.toLong(), Checksum(ChecksumAlgorithm.SHA1, "0".repeat(40)))
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        assertTrue(library.state.value.isEmpty())
        assertFalse(File(files.partPath(item.id)).exists())
        assertFalse(outDir.exists() && (outDir.listFiles()?.isNotEmpty() == true))
    }

    @Test fun cancelDeletesPartialFileAndDoesNotSave() = runBlocking {
        val data = mp4Bytes(6_000_000)
        val s = server(data) { TestServer(it, chunkDelayMs = 20) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { (downloads.get(item.id)?.downloadedBytes ?: 0L) > 0L }
        manager.cancel(item.id)
        waitFor { statusOf(item.id) == DownloadStatus.CANCELED }
        assertFalse(File(files.partPath(item.id)).exists())
        assertTrue(library.state.value.isEmpty())
        assertEquals(HistoryEvent.CANCELED, history.state.value.single().event)
    }

    @Test fun pauseKeepsPartialAndResumeCompletesWithRange() = runBlocking {
        val data = mp4Bytes(6_000_000)
        val s = server(data) { TestServer(it, chunkDelayMs = 15) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { (downloads.get(item.id)?.downloadedBytes ?: 0L) > 100_000L }
        manager.pause(item.id)
        waitFor { statusOf(item.id) == DownloadStatus.PAUSED }
        val partial = files.size(files.partPath(item.id))
        assertTrue(partial in 1 until data.size.toLong())

        manager.resume(item.id)
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertContentEquals(data, File(library.state.value.single().path).readBytes())
        assertTrue(s.rangeRequests.get() >= 1, "debe reanudar con una petición Range")
    }

    @Test fun respectsConcurrencyLimit() = runBlocking {
        settings.setMaxConcurrentDownloads(1)
        val data = mp4Bytes(3_000_000)
        val s = server(data) { TestServer(it, chunkDelayMs = 15) }
        val ids = (1..3).map {
            val (info, format) = sourceFor(s.url + "?n=$it", data.size.toLong())
            manager.enqueue(info, format).getOrThrow().id
        }
        var maxActive = 0
        waitFor(40_000) {
            val items = downloads.snapshot()
            maxActive = maxOf(maxActive, items.count { it.status == DownloadStatus.DOWNLOADING })
            items.size == 3 && items.all { it.status == DownloadStatus.COMPLETED }
        }
        assertEquals(1, maxActive)
        assertEquals(3, library.state.value.size)
        assertEquals(3, ids.toSet().size)
    }

    @Test fun refusesWhenThereIsNotEnoughSpace() = runBlocking {
        val (info, format) = sourceFor("http://127.0.0.1:1/x.mp4", Long.MAX_VALUE / 4)
        val result = manager.enqueue(info, format)
        assertTrue(result.isFailure)
        assertEquals(ErrorCode.STORAGE_FULL, (result.exceptionOrNull() as Cat2Exception).error.code)
    }

    @Test fun eventsAnnounceCompletion() = runBlocking {
        val data = mp4Bytes(50_000)
        val s = server(data)
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val firstEvent = async(Dispatchers.Default) { withTimeout(20_000) { manager.events.first() } }
        delay(100)
        manager.enqueue(info, format).getOrThrow()
        assertTrue(firstEvent.await() is TransferEvent.Completed)
    }

    @Test fun startRemovesOrphanPartialFilesButKeepsActiveOnes() = runBlocking {
        val orphan = files.partPath("tarea-inexistente")
        File(orphan).writeBytes(ByteArray(1_000))
        val kept = files.partPath("tarea-pausada")
        File(kept).writeBytes(ByteArray(1_000))
        downloads.upsert(
            DownloadItem(
                "tarea-pausada", "x", "u", "direct", MediaType.VIDEO, DownloadStatus.PAUSED, 0.1f, 10_000, 1_000, 0, null, 1, 1,
            ),
        )
        TransferManager(
            scope, downloads, library, history, settings, storage,
            HttpMediaEngine(JvmHttpFetcher("Cat2-test", NetworkPolicy.Permissive), files), files, FileVerifier(files),
        ).start()
        waitFor { !File(orphan).exists() }
        assertTrue(File(kept).exists())
    }

    @Test fun fallsBackToDefaultFolderWhenChosenOneIsNotUsable() = runBlocking {
        val missing = File(root, "unidad-desconectada").absolutePath
        settings.setCustomStorage(StorageSettings(missing, missing))
        unusableFolders += missing
        val data = mp4Bytes(60_000)
        val s = server(data)
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertTrue(File(library.state.value.single().path).absolutePath.startsWith(outDir.absolutePath))
        assertFalse(File(missing).exists())
    }

    @Test fun usesChosenFolderWhenItIsUsable() = runBlocking {
        val chosen = File(root, "elegida").absolutePath
        settings.setCustomStorage(StorageSettings(chosen, chosen))
        val data = mp4Bytes(60_000)
        val s = server(data)
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertTrue(library.state.value.single().path.startsWith(chosen))
    }

    @Test fun historyKeepsOneEntryPerOutcome() = runBlocking {
        val data = mp4Bytes(80_000)
        settings.setAutoRetry(false)
        val s = server(data) { TestServer(it, failFirstRequestsWith = 500) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        manager.retry(item.id)
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        val events = history.state.value.map { it.event }
        assertEquals(listOf(HistoryEvent.FAILED, HistoryEvent.COMPLETED), events)
    }

    @Test fun autoRetryRecoversFromTransientErrorsWithoutShowingFailure() = runBlocking {
        val data = mp4Bytes(120_000)
        val s = server(data) { TestServer(it, failFirstRequestsWith = 503, failFirstCount = 2) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertTrue(s.requests.get() >= 3, "debe haber reintentado dos veces")
        assertEquals(0, downloads.get(item.id)!!.retryCount)
        assertEquals(listOf(HistoryEvent.COMPLETED), history.state.value.map { it.event })
    }

    @Test fun autoRetryShowsWaitStateAndGivesUpAfterTheLimit() = runBlocking {
        settings.setMaxRetries(2)
        val s = server(mp4Bytes(10_000)) { TestServer(it, alwaysStatus = 503) }
        val (info, format) = sourceFor(s.url, 10_000)
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        assertEquals(3, s.requests.get(), "un intento inicial y dos reintentos")
        assertEquals(2, downloads.get(item.id)!!.retryCount)
        assertEquals(listOf(HistoryEvent.FAILED), history.state.value.map { it.event })
    }

    @Test fun permanentErrorsAreNotRetried() = runBlocking {
        val s = server(mp4Bytes(10_000)) { TestServer(it, alwaysStatus = 404) }
        val (info, format) = sourceFor(s.url, 10_000)
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        assertEquals(1, s.requests.get())
    }

    @Test fun autoRetryCanBeDisabled() = runBlocking {
        settings.setAutoRetry(false)
        val s = server(mp4Bytes(10_000)) { TestServer(it, alwaysStatus = 503) }
        val (info, format) = sourceFor(s.url, 10_000)
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        assertEquals(1, s.requests.get())
        assertEquals(0, downloads.get(item.id)!!.retryCount)
    }

    @Test fun manualRetryResetsTheAutomaticCounter() = runBlocking {
        settings.setMaxRetries(1)
        val data = mp4Bytes(50_000)
        val s = server(data) { TestServer(it, failFirstRequestsWith = 503, failFirstCount = 2) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.FAILED }
        assertEquals(1, downloads.get(item.id)!!.retryCount)
        manager.retry(item.id)
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertEquals(0, downloads.get(item.id)!!.retryCount)
    }

    @Test fun duplicateTransfersAreRejected() = runBlocking {
        val data = mp4Bytes(3_000_000)
        val s = server(data) { TestServer(it, chunkDelayMs = 20) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        manager.enqueue(info, format).getOrThrow()
        val second = manager.enqueue(info, format)
        assertTrue(second.isFailure)
        assertEquals(ErrorCode.ALREADY_QUEUED, (second.exceptionOrNull() as Cat2Exception).error.code)
        assertEquals(1, downloads.state.value.size)
    }

    @Test fun filesAreOrganizedIntoSubfolders() = runBlocking {
        val data = mp4Bytes(40_000)
        val s = server(data)
        settings.setOrganization(OrganizationMode.BY_TYPE)
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val first = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(first.id) == DownloadStatus.COMPLETED }
        assertEquals("Vídeo", File(library.state.value.single().path).parentFile.name)

        settings.setOrganization(OrganizationMode.BY_SOURCE)
        val (info2, format2) = sourceFor(s.url + "?otro=1", data.size.toLong())
        val second = manager.enqueue(info2, format2).getOrThrow()
        waitFor { statusOf(second.id) == DownloadStatus.COMPLETED }
        assertTrue(library.state.value.any { File(it.path).parentFile.name == "Enlaces directos" })
    }

    @Test fun reportsLiveSpeedAndStoresAverageSpeedInHistory() = runBlocking {
        val data = mp4Bytes(3_000_000)
        val s = server(data) { TestServer(it, chunkDelayMs = 15) }
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { manager.liveStats.value.values.any { it.bytesPerSecond > 0 } }
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        assertTrue(history.state.value.single().avgSpeedBps > 0)
        assertTrue(manager.liveStats.value.isEmpty(), "al terminar no deben quedar velocidades en vivo")
    }

    @Test fun sameFileAlreadyInLibraryIsRejectedBeforeTransferring() = runBlocking {
        val data = mp4Bytes(60_000)
        val s = server(data)
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        val before = s.requests.get()
        val again = manager.enqueue(info, format)
        assertTrue(again.isFailure)
        assertEquals(ErrorCode.ALREADY_IN_LIBRARY, (again.exceptionOrNull() as Cat2Exception).error.code)
        assertEquals(before, s.requests.get(), "no debe tocar la red")
        assertEquals(1, library.state.value.size)
    }

    @Test fun reDownloadIsAllowedWhenTheSavedFileWasDeleted() = runBlocking {
        val data = mp4Bytes(60_000)
        val s = server(data)
        val (info, format) = sourceFor(s.url, data.size.toLong())
        val item = manager.enqueue(info, format).getOrThrow()
        waitFor { statusOf(item.id) == DownloadStatus.COMPLETED }
        File(library.state.value.single().path).delete()
        downloads.delete(item.id)
        assertTrue(manager.enqueue(info, format).isSuccess)
    }

    @Test fun identicalContentFinishingAtTheSameTimeIsStoredOnce() = runBlocking {
        settings.setMaxConcurrentDownloads(2)
        val data = mp4Bytes(400_000)
        val sha1 = File(root, "ref.bin").also { it.writeBytes(data) }.let { files.checksum(it.absolutePath, ChecksumAlgorithm.SHA1) }
        val a = server(data) { TestServer(it, chunkDelayMs = 5) }
        val b = server(data) { TestServer(it, chunkDelayMs = 5) }
        val checksum = Checksum(ChecksumAlgorithm.SHA1, sha1)
        val (infoA, formatA) = sourceFor(a.url, data.size.toLong(), checksum)
        val (infoB, formatB) = sourceFor(b.url, data.size.toLong(), checksum)
        val first = manager.enqueue(infoA, formatA).getOrThrow()
        val second = manager.enqueue(infoB, formatB).getOrThrow()
        waitFor { statusOf(first.id) == DownloadStatus.COMPLETED && statusOf(second.id) == DownloadStatus.COMPLETED }
        assertEquals(1, library.state.value.size)
        assertEquals(1, outDir.listFiles()?.size)
        val completed = history.state.value
        assertEquals(2, completed.size)
        assertEquals(1, completed.count { it.detail?.startsWith("Ya estaba en la biblioteca") == true })
    }

    @Test fun executableFormatsAreRejected() = runBlocking {
        val (info, format) = sourceFor("http://127.0.0.1:1/x.exe", 100)
        val result = manager.enqueue(info, format.copy(container = "exe"))
        assertTrue(result.isFailure)
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, (result.exceptionOrNull() as Cat2Exception).error.code)
    }

    @Test fun startTrimsTheHistory() = runBlocking {
        waitFor { history.trimmedTo != null }
        assertEquals(5000, history.trimmedTo)
    }
}
