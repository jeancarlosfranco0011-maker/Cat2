package com.cat2.mediaengine

import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.DownloadStatus
import com.cat2.shared.model.HistoryEntry
import com.cat2.shared.model.HistoryEvent
import com.cat2.shared.model.LibraryItem
import com.cat2.shared.platform.ErrorLog
import com.cat2.shared.platform.StorageInfoProvider
import com.cat2.shared.platform.ioDispatcher
import com.cat2.shared.platform.newId
import com.cat2.shared.platform.nowMillis
import com.cat2.shared.repository.DownloadRepository
import com.cat2.shared.repository.HistoryRepository
import com.cat2.shared.repository.LibraryRepository
import com.cat2.shared.repository.SettingsRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Resumen de lo que se está transfiriendo; lo usan las notificaciones de cada plataforma. */
data class ActiveSummary(
    val activeCount: Int,
    val queuedCount: Int,
    /** Progreso global de las transferencias activas (0f a 1f). */
    val progress: Float,
    val title: String?,
) {
    val hasWork: Boolean get() = activeCount + queuedCount > 0

    companion object {
        val Idle = ActiveSummary(0, 0, 0f, null)
    }
}

data class LiveStat(val bytesPerSecond: Long, val etaSeconds: Long?)

sealed interface TransferEvent {
    val title: String

    data class Completed(override val title: String, val location: String) : TransferEvent
    data class Failed(override val title: String, val message: String) : TransferEvent
    data class Canceled(override val title: String) : TransferEvent
}

/**
 * Gestor de transferencias: cola con concurrencia configurable, pausa/reanudación, cancelación, reintentos,
 * verificación y guardado en la biblioteca. No conoce la interfaz ni el sistema operativo; las plataformas
 * observan [activeSummary], [liveStats] y [events] para mostrar progreso y notificaciones.
 */
class TransferManager(
    private val scope: CoroutineScope,
    private val downloads: DownloadRepository,
    private val library: LibraryRepository,
    private val history: HistoryRepository,
    private val settings: SettingsRepository,
    private val storage: StorageInfoProvider,
    private val engine: MediaEngine,
    private val files: TransferFiles,
    private val verifier: FileVerifier,
    private val retryPolicy: RetryPolicy = RetryPolicy(),
    private val errorLog: ErrorLog? = null,
) {
    private enum class StopReason { PAUSE, CANCEL, REMOVE }

    private val mutex = Mutex()
    private val publishMutex = Mutex()
    private val jobs = mutableMapOf<String, Job>()
    private val stopReasons = mutableMapOf<String, StopReason>()
    private var wakeJob: Job? = null

    private val _liveStats = MutableStateFlow<Map<String, LiveStat>>(emptyMap())
    val liveStats: StateFlow<Map<String, LiveStat>> = _liveStats.asStateFlow()

    private val _events = MutableSharedFlow<TransferEvent>(extraBufferCapacity = 32)
    val events: SharedFlow<TransferEvent> = _events.asSharedFlow()

    val activeSummary: StateFlow<ActiveSummary> = downloads.observeAll()
        .map { items -> summarize(items) }
        .distinctUntilChanged()
        .stateIn(scope, SharingStarted.Eagerly, ActiveSummary.Idle)

    val engineName: String get() = engine.displayName

    /** Recupera la cola tras un reinicio y vigila cambios en el límite de transferencias simultáneas. */
    fun start() {
        scope.launch {
            downloads.snapshot().forEach { item ->
                when (item.status) {
                    DownloadStatus.DOWNLOADING ->
                        downloads.upsert(item.copy(status = DownloadStatus.PAUSED, updatedAt = nowMillis()))
                    DownloadStatus.VERIFYING ->
                        downloads.upsert(item.copy(status = DownloadStatus.QUEUED, updatedAt = nowMillis()))
                    else -> Unit
                }
            }
            removeOrphanPartials()
            history.trim(MAX_HISTORY_ENTRIES)
            settings.observe().map { it.maxConcurrentDownloads }.distinctUntilChanged().collect { pump() }
        }
    }

    /** Borra los parciales de tareas que ya no existen o terminaron: liberan espacio de almacenamiento. */
    private suspend fun removeOrphanPartials() {
        val keep = downloads.snapshot()
            .filter { it.status != DownloadStatus.COMPLETED && it.status != DownloadStatus.CANCELED }
            .map { it.id }
            .toSet()
        withContext(ioDispatcher) {
            files.listPartTaskIds().filter { it !in keep }.forEach { files.delete(files.partPath(it)) }
        }
    }

    /** Pone en cola la transferencia del formato elegido. Falla si no hay espacio suficiente. */
    suspend fun enqueue(info: SourceInfo, format: MediaFormat): Result<DownloadItem> =
        try {
            enqueueChecked(info, format)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            errorLog?.log("Error al poner en cola una transferencia", e)
            Result.failure(Cat2Exception(ErrorHandler.handle(e), e))
        }

    private suspend fun enqueueChecked(info: SourceInfo, format: MediaFormat): Result<DownloadItem> {
        // Defensa en profundidad: solo contenedores multimedia conocidos (nunca ejecutables ni scripts).
        if (MediaExtensions.typeOf(format.container) == null) {
            return Result.failure(
                Cat2Exception(ErrorHandler.of(ErrorCode.UNSUPPORTED_SOURCE, "Tipo de archivo no admitido (.${format.container}).")),
            )
        }
        findDuplicate(info.sourceUrl, format.sizeBytes, format.checksum?.encode())?.let {
            return Result.failure(Cat2Exception(ErrorHandler.of(ErrorCode.ALREADY_IN_LIBRARY, it.path)))
        }
        if (downloads.snapshot().any { it.remoteUrl == format.url && !it.isFinished }) {
            return Result.failure(Cat2Exception(ErrorHandler.of(ErrorCode.ALREADY_QUEUED)))
        }
        val needed = format.sizeBytes
        if (needed != null && needed > 0) {
            val destination = currentLocation()
            val free = listOfNotNull(files.partsFreeSpace(), files.freeSpace(destination)).minOrNull()
            if (free != null && free < needed + SPACE_MARGIN_BYTES) {
                return Result.failure(Cat2Exception(ErrorHandler.of(ErrorCode.STORAGE_FULL)))
            }
        }
        val now = nowMillis()
        val extension = format.container.ifBlank { "bin" }
        val item = DownloadItem(
            id = newId(),
            title = info.title,
            sourceUrl = info.sourceUrl,
            providerId = info.providerId,
            mediaType = format.mediaType,
            status = DownloadStatus.QUEUED,
            progress = 0f,
            totalBytes = format.sizeBytes ?: 0L,
            downloadedBytes = 0L,
            durationSeconds = format.durationSeconds ?: info.durationSeconds,
            errorMessage = null,
            createdAt = now,
            updatedAt = now,
            remoteUrl = format.url,
            formatId = format.id,
            formatLabel = format.label,
            fileName = FileNames.sanitize(info.title.take(100) + "." + extension),
            checksum = format.checksum?.encode(),
            licenseLabel = info.licenseLabel,
            authorization = info.authorization.name,
        )
        downloads.upsert(item)
        pump()
        return Result.success(item)
    }

    fun pause(id: String) {
        scope.launch { pauseInternal(id) }
    }

    fun pauseAll() {
        scope.launch {
            downloads.snapshot()
                .filter { it.status == DownloadStatus.QUEUED || it.status == DownloadStatus.DOWNLOADING }
                .forEach { pauseInternal(it.id) }
        }
    }

    fun resume(id: String) {
        scope.launch {
            downloads.get(id)?.takeIf { it.status == DownloadStatus.PAUSED }
                ?.let {
                    downloads.upsert(
                        it.copy(status = DownloadStatus.QUEUED, retryCount = 0, nextRetryAt = 0, errorMessage = null, updatedAt = nowMillis()),
                    )
                }
            pump()
        }
    }

    /** Reintenta una transferencia fallida o cancelada. Conserva lo ya descargado si el archivo parcial sigue siendo válido. */
    fun retry(id: String) {
        scope.launch {
            val item = downloads.get(id)
                ?.takeIf { it.status == DownloadStatus.FAILED || it.status == DownloadStatus.CANCELED }
            if (item != null) {
                val partial = files.size(files.partPath(item.id))
                downloads.upsert(
                    item.copy(
                        status = DownloadStatus.QUEUED,
                        downloadedBytes = partial,
                        progress = if (item.totalBytes > 0) (partial.toFloat() / item.totalBytes).coerceIn(0f, 1f) else 0f,
                        errorMessage = null,
                        retryCount = 0,
                        nextRetryAt = 0,
                        updatedAt = nowMillis(),
                    ),
                )
            }
            pump()
        }
    }

    fun cancel(id: String) {
        scope.launch {
            mutex.withLock {
                val job = jobs[id]
                if (job != null) {
                    stopReasons[id] = StopReason.CANCEL
                    job.cancel()
                } else {
                    markCanceled(id)
                }
            }
        }
    }

    fun remove(id: String) {
        scope.launch {
            mutex.withLock {
                jobs[id]?.let {
                    stopReasons[id] = StopReason.REMOVE
                    it.cancel()
                }
            }
            withContext(ioDispatcher) { files.delete(files.partPath(id)) }
            downloads.delete(id)
            clearLive(id)
        }
    }

    fun clearFinished() {
        scope.launch { downloads.deleteFinished() }
    }

    // ---------------------------------------------------------------------------------------------

    private suspend fun pauseInternal(id: String) {
        mutex.withLock {
            val job = jobs[id]
            if (job != null) {
                stopReasons[id] = StopReason.PAUSE
                job.cancel()
            } else {
                downloads.get(id)?.takeIf { it.status == DownloadStatus.QUEUED }
                    ?.let {
                        downloads.upsert(
                            it.copy(status = DownloadStatus.PAUSED, nextRetryAt = 0, errorMessage = null, updatedAt = nowMillis()),
                        )
                    }
            }
        }
    }

    /** Carpeta de destino: la elegida si sigue siendo utilizable; si no, la predeterminada de la plataforma. */
    private suspend fun currentLocation(): String {
        val custom = settings.current().storage.customLocation
        return if (custom != null && storage.isUsable(custom)) custom else storage.defaultLocation()
    }

    private suspend fun pump() {
        mutex.withLock {
            val max = settings.current().maxConcurrentDownloads
            val now = nowMillis()
            val queued = downloads.snapshot().filter { it.status == DownloadStatus.QUEUED }
            val ready = queued.filter { it.nextRetryAt <= now }.sortedBy { it.createdAt }
            var free = max - jobs.size
            for (item in ready) {
                if (free <= 0) break
                if (jobs.containsKey(item.id)) continue
                launchJob(item)
                free--
            }
            // Si hay tareas esperando para reintentar, se programa una nueva pasada cuando venza la primera espera.
            val nextWake = queued.filter { it.nextRetryAt > now }.minOfOrNull { it.nextRetryAt }
            wakeJob?.cancel()
            wakeJob = if (nextWake != null) {
                scope.launch {
                    delay(nextWake - now + 20)
                    mutex.withLock { wakeJob = null }
                    pump()
                }
            } else {
                null
            }
        }
    }

    // Debe llamarse con el mutex tomado.
    private suspend fun launchJob(item: DownloadItem) {
        downloads.upsert(
            item.copy(status = DownloadStatus.DOWNLOADING, errorMessage = null, nextRetryAt = 0, updatedAt = nowMillis()),
        )
        val job = scope.launch(start = CoroutineStart.LAZY) { runTransfer(item) }
        jobs[item.id] = job
        job.start()
    }

    private suspend fun runTransfer(item: DownloadItem) {
        val part = files.partPath(item.id)
        try {
            var total = item.totalBytes
            var lastDbWrite = 0L
            var lastLive = 0L
            val runStart = nowMillis()
            var resumedFrom = 0L
            var sampleTime = nowMillis()
            var sampleBytes = 0L
            var smoothed = 0.0
            engine.transfer(
                TransferRequest(
                    taskId = item.id,
                    url = item.remoteUrl,
                    partPath = part,
                    expectedSize = item.totalBytes.takeIf { it > 0 },
                ),
            ).collect { event ->
                when (event) {
                    is EngineEvent.Started -> {
                        total = event.totalBytes ?: total
                        sampleBytes = event.resumedFrom
                        resumedFrom = event.resumedFrom
                        update(item.id) {
                            it.copy(totalBytes = total, downloadedBytes = event.resumedFrom, updatedAt = nowMillis())
                        }
                    }
                    is EngineEvent.Progress -> {
                        val now = nowMillis()
                        val elapsed = now - sampleTime
                        if (elapsed > 0) {
                            val instant = (event.downloadedBytes - sampleBytes) * 1000.0 / elapsed
                            smoothed = if (smoothed == 0.0) instant else smoothed * 0.7 + instant * 0.3
                            sampleTime = now
                            sampleBytes = event.downloadedBytes
                        }
                        val remaining = if (total > 0) total - event.downloadedBytes else 0L
                        val eta = if (smoothed > 1.0 && remaining > 0) (remaining / smoothed).toLong() else null
                        // La velocidad se publica cada medio segundo: menos recomposiciones y menos asignaciones.
                        if (now - lastLive >= LIVE_INTERVAL_MS) {
                            lastLive = now
                            setLive(item.id, LiveStat(smoothed.toLong(), eta))
                        }
                        if (now - lastDbWrite >= DB_WRITE_INTERVAL_MS) {
                            lastDbWrite = now
                            val fraction = if (total > 0) (event.downloadedBytes.toFloat() / total).coerceIn(0f, 1f) else 0f
                            update(item.id) {
                                it.copy(downloadedBytes = event.downloadedBytes, progress = fraction, updatedAt = now)
                            }
                        }
                    }
                    is EngineEvent.Finished -> Unit
                }
            }
            clearLive(item.id)
            update(item.id) { it.copy(status = DownloadStatus.VERIFYING, progress = 1f, updatedAt = nowMillis()) }

            val expectedSize = total.takeIf { it > 0 }
            val container = FileNames.extensionOf(item.fileName)
            val report = withContext(ioDispatcher) {
                verifier.verify(part, expectedSize, Checksum.decode(item.checksum), container)
            }
            publishMutex.withLock {
            val duplicate = findDuplicate(item.sourceUrl, report.sizeBytes, report.checksum?.takeIf { report.checksumVerified }?.encode())
            if (duplicate != null) {
                // Mismo contenido que un archivo ya guardado: no se crea otra copia.
                withContext(ioDispatcher) { files.delete(part) }
                val doneAt = nowMillis()
                update(item.id) {
                    it.copy(
                        status = DownloadStatus.COMPLETED,
                        progress = 1f,
                        totalBytes = report.sizeBytes,
                        downloadedBytes = report.sizeBytes,
                        retryCount = 0,
                        nextRetryAt = 0,
                        errorMessage = null,
                        updatedAt = doneAt,
                    )
                }
                history.add(
                    HistoryEntry(0, item.title, HistoryEvent.COMPLETED, report.sizeBytes, doneAt, "Ya estaba en la biblioteca: ${duplicate.path}"),
                )
                _events.tryEmit(TransferEvent.Completed(item.title, duplicate.path))
                return
            }
            val location = currentLocation()
            val subfolder = OrganizationPlanner.subfolder(settings.current().organization, item, nowMillis())
            val published = withContext(ioDispatcher) { files.publish(part, location, item.fileName, subfolder) }

            val now = nowMillis()
            val runMs = now - runStart
            val avgSpeed = if (runMs > 0) ((report.sizeBytes - resumedFrom).coerceAtLeast(0) * 1000 / runMs) else 0L
            update(item.id) {
                it.copy(
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    totalBytes = report.sizeBytes,
                    downloadedBytes = report.sizeBytes,
                    retryCount = 0,
                    nextRetryAt = 0,
                    errorMessage = null,
                    updatedAt = now,
                )
            }
            library.upsert(
                LibraryItem(
                    id = newId(),
                    title = item.title,
                    mediaType = item.mediaType,
                    sizeBytes = published.sizeBytes,
                    durationSeconds = item.durationSeconds,
                    path = published.displayPath,
                    addedAt = now,
                    sourceUrl = item.sourceUrl,
                    verified = true,
                    checksum = report.checksum?.takeIf { report.checksumVerified }?.encode(),
                    licenseLabel = item.licenseLabel,
                ),
            )
            history.add(HistoryEntry(0, item.title, HistoryEvent.COMPLETED, published.sizeBytes, now, published.displayPath, avgSpeed))
            _events.tryEmit(TransferEvent.Completed(item.title, published.displayPath))
            }
        } catch (e: CancellationException) {
            withContext(NonCancellable) {
                clearLive(item.id)
                when (mutex.withLock { stopReasons.remove(item.id) } ?: StopReason.PAUSE) {
                    StopReason.PAUSE -> update(item.id) {
                        it.copy(status = DownloadStatus.PAUSED, updatedAt = nowMillis())
                    }
                    StopReason.CANCEL -> markCanceled(item.id)
                    StopReason.REMOVE -> Unit
                }
            }
            throw e
        } catch (e: Throwable) {
            withContext(NonCancellable) {
                clearLive(item.id)
                val error = ErrorHandler.handle(e)
                if (error.code == ErrorCode.UNKNOWN) errorLog?.log("Error inesperado en la transferencia ${item.id}", e)
                // Un archivo que no supera la verificación no se reutiliza.
                if (error.code == ErrorCode.VERIFICATION_FAILED) withContext(ioDispatcher) { files.delete(part) }
                val partial = withContext(ioDispatcher) { files.size(part) }
                val current = settings.current()
                val willRetry = current.autoRetry && RetryPolicy.isRetryable(error) && item.retryCount < current.maxRetries
                if (willRetry) {
                    // Error temporal: vuelve a la cola con una espera creciente, conservando lo ya descargado.
                    val waitMs = retryPolicy.delayMs(item.retryCount)
                    val attempt = item.retryCount + 1
                    update(item.id) {
                        it.copy(
                            status = DownloadStatus.QUEUED,
                            downloadedBytes = partial,
                            retryCount = attempt,
                            nextRetryAt = nowMillis() + waitMs,
                            errorMessage = "Reintento $attempt de ${current.maxRetries} en ${(waitMs + 999) / 1000} s. ${error.message}",
                            updatedAt = nowMillis(),
                        )
                    }
                } else {
                    update(item.id) {
                        it.copy(
                            status = DownloadStatus.FAILED,
                            errorMessage = error.message,
                            downloadedBytes = partial,
                            nextRetryAt = 0,
                            updatedAt = nowMillis(),
                        )
                    }
                    history.add(HistoryEntry(0, item.title, HistoryEvent.FAILED, 0, nowMillis(), error.message))
                    _events.tryEmit(TransferEvent.Failed(item.title, error.message))
                }
            }
        } finally {
            withContext(NonCancellable) {
                mutex.withLock { jobs.remove(item.id) }
                pump()
            }
        }
    }

    /** Busca en la biblioteca un archivo equivalente (misma suma, o misma fuente y tamaño) que siga existiendo. */
    private suspend fun findDuplicate(sourceUrl: String, size: Long?, checksum: String?): LibraryItem? {
        val items = library.observeAll().first()
        return items.firstOrNull { existing ->
            val same = (checksum != null && existing.checksum == checksum) ||
                (size != null && size > 0 && existing.sourceUrl == sourceUrl && existing.sizeBytes == size)
            same && withContext(ioDispatcher) { files.fileExists(existing.path) } != false
        }
    }

    private suspend fun update(id: String, change: (DownloadItem) -> DownloadItem) {
        val current = downloads.get(id) ?: return
        downloads.upsert(change(current))
    }

    private suspend fun markCanceled(id: String) {
        val item = downloads.get(id) ?: return
        withContext(ioDispatcher) { files.delete(files.partPath(id)) }
        downloads.upsert(item.copy(status = DownloadStatus.CANCELED, downloadedBytes = 0L, progress = 0f, updatedAt = nowMillis()))
        history.add(HistoryEntry(0, item.title, HistoryEvent.CANCELED, 0, nowMillis(), null))
        _events.tryEmit(TransferEvent.Canceled(item.title))
    }

    private fun setLive(id: String, stat: LiveStat) {
        _liveStats.value = _liveStats.value + (id to stat)
    }

    private fun clearLive(id: String) {
        if (_liveStats.value.containsKey(id)) _liveStats.value = _liveStats.value - id
    }

    private fun summarize(items: List<DownloadItem>): ActiveSummary {
        val active = items.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.VERIFYING }
        val queued = items.count { it.status == DownloadStatus.QUEUED }
        val totalBytes = active.sumOf { it.totalBytes }
        val doneBytes = active.sumOf { it.downloadedBytes }
        val progress = if (totalBytes > 0) (doneBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
        return ActiveSummary(active.size, queued, progress, active.firstOrNull()?.title)
    }

    private companion object {
        const val MAX_HISTORY_ENTRIES = 5000
        const val DB_WRITE_INTERVAL_MS = 500L
        const val LIVE_INTERVAL_MS = 500L
        const val SPACE_MARGIN_BYTES = 8L * 1024 * 1024
    }
}
