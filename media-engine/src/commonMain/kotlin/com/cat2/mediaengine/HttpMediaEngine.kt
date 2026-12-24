package com.cat2.mediaengine

import com.cat2.shared.platform.ioDispatcher
import com.cat2.shared.platform.nowMillis
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch

/**
 * Motor propio de Cat2: transferencia HTTP(S) de archivos con reanudación (Range), progreso y cancelación.
 * No usa credenciales ni cookies y rechaza páginas HTML y manifiestos (HLS/DASH).
 */
class HttpMediaEngine(
    private val http: HttpFetcher,
    private val files: TransferFiles,
) : MediaEngine {
    override val id: String = "http"
    override val displayName: String = "Motor de transferencia HTTP de Cat2"

    override fun transfer(request: TransferRequest): Flow<EngineEvent> = flow {
        var offset = files.size(request.partPath)
        val expected = request.expectedSize

        if (expected != null && expected > 0 && offset == expected) {
            emit(EngineEvent.Started(expected, offset))
            emit(EngineEvent.Finished(expected))
            return@flow
        }
        if (expected != null && offset > expected) {
            files.delete(request.partPath)
            offset = 0
        }

        var stream = http.open(request.url, offset)
        if (stream.status == 416 && offset > 0) {
            // El servidor no acepta ese rango: se descarta el parcial y se empieza de cero.
            stream.source?.close()
            files.delete(request.partPath)
            offset = 0
            stream = http.open(request.url, 0)
        }
        if (stream.status !in 200..299) {
            stream.source?.close()
            throw Cat2Exception(ErrorHandler.http(stream.status))
        }
        val source = stream.source ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.UNKNOWN, "respuesta sin cuerpo"))

        val type = stream.contentType?.lowercase().orEmpty()
        if (type.startsWith("text/") || type.contains("mpegurl") || type.contains("dash+xml") || type.contains("json")) {
            source.close()
            throw Cat2Exception(
                ErrorHandler.of(
                    ErrorCode.UNSUPPORTED_SOURCE,
                    "El servidor devolvió una página o un manifiesto de streaming, no un archivo multimedia directo.",
                ),
            )
        }

        val append = offset > 0 && stream.status == 206 && stream.contentRangeStart == offset
        if (!append) {
            offset = 0
            if (files.size(request.partPath) > 0) files.delete(request.partPath)
        }
        val total: Long? = (if (stream.status == 206) stream.contentRangeTotal else stream.contentLength) ?: expected
        if (expected != null && total != null && total != expected) {
            source.close()
            throw Cat2Exception(
                ErrorHandler.of(ErrorCode.VERIFICATION_FAILED, "el tamaño en el servidor ($total) no coincide con el esperado ($expected)"),
            )
        }

        emit(EngineEvent.Started(total, offset))
        val sink = try {
            files.openWrite(request.partPath, append)
        } catch (e: CancellationException) {
            source.close()
            throw e
        } catch (e: Exception) {
            source.close()
            throw Cat2Exception(ErrorHandler.storage(e), e)
        }
        var written = offset
        try {
            coroutineScope {
                // Si se cancela la transferencia, se corta la conexión para desbloquear la lectura.
                val watcher = launch(start = CoroutineStart.UNDISPATCHED) {
                    try {
                        awaitCancellation()
                    } finally {
                        source.abort()
                    }
                }
                try {
                    val buffer = ByteArray(BUFFER_SIZE)
                    var lastEmit = 0L
                    while (true) {
                        ensureActive()
                        val read = try {
                            source.read(buffer)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            throw Cat2Exception(ErrorHandler.handle(e), e)
                        }
                        if (read < 0) break
                        if (read == 0) continue
                        try {
                            sink.write(buffer, 0, read)
                        } catch (e: Exception) {
                            throw Cat2Exception(ErrorHandler.storage(e), e)
                        }
                        written += read
                        val now = nowMillis()
                        if (now - lastEmit >= PROGRESS_INTERVAL_MS) {
                            lastEmit = now
                            emit(EngineEvent.Progress(written))
                        }
                    }
                    sink.flush()
                } finally {
                    watcher.cancel()
                }
            }
        } finally {
            try {
                sink.close()
            } catch (_: Exception) {
            }
            source.close()
        }

        if (total != null && written != total) {
            throw Cat2Exception(ErrorHandler.of(ErrorCode.INTERRUPTED, "se recibieron $written de $total bytes"))
        }
        emit(EngineEvent.Progress(written))
        emit(EngineEvent.Finished(written))
    }.flowOn(ioDispatcher)

    private companion object {
        const val BUFFER_SIZE = 64 * 1024
        const val PROGRESS_INTERVAL_MS = 200L
    }
}
