package com.cat2.mediaengine

/** Lectura de bytes de una respuesta HTTP. Las operaciones son bloqueantes: usar en un dispatcher de E/S. */
interface ByteSource {
    /** Devuelve los bytes leídos o -1 al terminar. */
    fun read(buffer: ByteArray): Int

    /** Corta la conexión de inmediato, también si otro hilo está bloqueado en [read]. */
    fun abort()

    fun close()
}

class HttpTextResult(val status: Int, val body: String)

class HttpProbe(val status: Int, val contentType: String?, val totalLength: Long?)

class HttpStream(
    val status: Int,
    val contentLength: Long?,
    /** Inicio indicado por Content-Range cuando el servidor respondió 206. */
    val contentRangeStart: Long?,
    val contentRangeTotal: Long?,
    val contentType: String?,
    /** Es null cuando el estado no es exitoso. */
    val source: ByteSource?,
)

/**
 * Cliente HTTP mínimo. Nunca envía credenciales ni cookies: si una fuente exige autenticación,
 * responde con 401/403 y la transferencia se rechaza.
 */
interface HttpFetcher {
    fun getText(url: String, maxBytes: Int = 4_000_000): HttpTextResult

    /** Pide un solo byte (Range 0-0) para conocer el tipo y el tamaño sin descargar el archivo. */
    fun probe(url: String): HttpProbe

    /** Abre el cuerpo desde [startByte]. Con startByte > 0 envía una cabecera Range. */
    fun open(url: String, startByte: Long): HttpStream
}

/** Cliente HTTP de la plataforma (en ambas plataformas usa HttpURLConnection, sin dependencias externas). */
expect fun createHttpFetcher(userAgent: String): HttpFetcher
