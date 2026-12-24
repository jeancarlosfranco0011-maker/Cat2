package com.cat2.mediaengine

import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.util.concurrent.atomic.AtomicInteger

/** Bytes con firma de MP4 ("ftyp") para superar la verificación; el resto es un patrón repetible. */
fun mp4Bytes(size: Int): ByteArray = ByteArray(size) { ((it * 31) % 251).toByte() }.also {
    "ftypisom".encodeToByteArray().copyInto(it, 4)
}

fun tempDir(prefix: String = "cat2test"): File = Files.createTempDirectory(prefix).toFile()

/**
 * Servidor HTTP local para probar transferencias reales sin Internet.
 * Permite simular reanudación (Range), errores, cortes, páginas HTML y servidores lentos.
 */
class TestServer(
    private val content: ByteArray,
    private val supportsRange: Boolean = true,
    private val contentType: String = "video/mp4",
    private val truncateAfter: Int? = null,
    private val chunkDelayMs: Long = 0,
    private val stallAfterBytes: Int? = null,
    private val failFirstRequestsWith: Int? = null,
    private val failFirstCount: Int = 1,
    private val alwaysStatus: Int? = null,
) {
    val requests = AtomicInteger(0)
    val rangeRequests = AtomicInteger(0)
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)

    val url: String get() = "http://127.0.0.1:${server.address.port}/video.mp4"
    val redirectUrl: String get() = "http://127.0.0.1:${server.address.port}/redirect"
    val loopUrl: String get() = "http://127.0.0.1:${server.address.port}/loop"
    val toFileUrl: String get() = "http://127.0.0.1:${server.address.port}/to-file"

    init {
        server.createContext("/") { ex ->
            val n = requests.incrementAndGet()
            try {
                val redirect = when (ex.requestURI.path) {
                    "/redirect" -> "http://127.0.0.1:${server.address.port}/video.mp4"
                    "/loop" -> "/loop"
                    "/to-file" -> "file:///etc/passwd"
                    else -> null
                }
                if (redirect != null) {
                    ex.responseHeaders.add("Location", redirect)
                    ex.sendResponseHeaders(302, -1)
                    return@createContext
                }
                val forced = alwaysStatus ?: if (failFirstRequestsWith != null && n <= failFirstCount) failFirstRequestsWith else null
                if (forced != null) {
                    ex.sendResponseHeaders(forced, -1)
                    return@createContext
                }
                ex.responseHeaders.add("Content-Type", contentType)
                val range = ex.requestHeaders.getFirst("Range")
                var start = 0
                var status = 200
                if (range != null) rangeRequests.incrementAndGet()
                if (range != null && supportsRange && range != "bytes=0-0") {
                    start = range.removePrefix("bytes=").substringBefore('-').toInt()
                    status = 206
                    ex.responseHeaders.add("Content-Range", "bytes $start-${content.size - 1}/${content.size}")
                } else if (range == "bytes=0-0") {
                    // Sondeo de tamaño (probe): un solo byte con Content-Range.
                    ex.responseHeaders.add("Content-Range", "bytes 0-0/${content.size}")
                    ex.sendResponseHeaders(206, 1)
                    ex.responseBody.use { it.write(content[0].toInt()) }
                    return@createContext
                }
                val body = content.copyOfRange(start, content.size)
                ex.sendResponseHeaders(status, body.size.toLong())
                val out = ex.responseBody
                val limit = truncateAfter ?: body.size
                var sent = 0
                val chunk = 32 * 1024
                while (sent < minOf(limit, body.size)) {
                    val size = minOf(chunk, minOf(limit, body.size) - sent)
                    out.write(body, sent, size)
                    out.flush()
                    sent += size
                    if (stallAfterBytes != null && sent >= stallAfterBytes) Thread.sleep(15_000)
                    if (chunkDelayMs > 0) Thread.sleep(chunkDelayMs)
                }
                if (truncateAfter != null && truncateAfter < body.size) {
                    ex.close()
                    return@createContext
                }
                out.close()
            } catch (_: Exception) {
                // El cliente cortó la conexión (cancelación o fallo simulado): es esperado.
            } finally {
                ex.close()
            }
        }
        server.start()
    }

    fun stop() = server.stop(0)
}
