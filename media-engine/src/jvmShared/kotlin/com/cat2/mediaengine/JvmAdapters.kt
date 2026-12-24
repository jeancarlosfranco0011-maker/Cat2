package com.cat2.mediaengine

// Fuente única para Android y Windows: la carpeta src/jvmShared se añade como origen de androidMain y desktopMain
// (ver build.gradle.kts). No hay copias.

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.URL
import java.security.MessageDigest

private const val CONNECT_TIMEOUT_MS = 15_000
private const val READ_TIMEOUT_MS = 30_000
private const val MAX_REDIRECTS = 5

actual fun createHttpFetcher(userAgent: String): HttpFetcher = JvmHttpFetcher(userAgent, NetworkPolicy.Strict)

/**
 * Cliente HTTP basado en HttpURLConnection. Sin credenciales, sin cookies y sin compresión (Content-Length fiable).
 *
 * Seguridad: las redirecciones se siguen a mano (máximo [MAX_REDIRECTS]) y **cada salto** se valida con [LinkValidator] y se
 * resuelve por DNS para rechazar direcciones locales o internas. Con la política estricta no se admite http ni la bajada de
 * https a http. Limitación conocida: entre la comprobación DNS y la conexión real un servidor malicioso podría cambiar
 * la respuesta (DNS rebinding); ver docs/SEGURIDAD.md.
 */
class JvmHttpFetcher(
    private val userAgent: String,
    private val policy: NetworkPolicy = NetworkPolicy.Strict,
) : HttpFetcher {

    /** Abre la conexión final tras seguir y validar las redirecciones. El estado de la respuesta ya está leído. */
    private fun connect(startUrl: String, range: String? = null, accept: String? = null): HttpURLConnection {
        var current = startUrl
        for (hop in 0..MAX_REDIRECTS) {
            guard(current)
            val connection = URL(current).openConnection() as HttpURLConnection
            connection.connectTimeout = CONNECT_TIMEOUT_MS
            connection.readTimeout = READ_TIMEOUT_MS
            connection.instanceFollowRedirects = false
            connection.setRequestProperty("User-Agent", userAgent)
            connection.setRequestProperty("Accept-Encoding", "identity")
            if (accept != null) connection.setRequestProperty("Accept", accept)
            if (range != null) connection.setRequestProperty("Range", range)
            val status = connection.responseCode
            if (status in 300..399 && status != 304) {
                val location = connection.getHeaderField("Location")
                connection.disconnect()
                if (location.isNullOrBlank() || hop == MAX_REDIRECTS) {
                    throw Cat2Exception(ErrorHandler.of(ErrorCode.SERVER_ERROR, "demasiadas redirecciones"))
                }
                current = try {
                    URL(URL(current), location).toString()
                } catch (e: java.net.MalformedURLException) {
                    throw Cat2Exception(ErrorHandler.of(ErrorCode.INVALID_LINK, "El servidor indicó una redirección no válida."), e)
                }
                continue
            }
            return connection
        }
        throw Cat2Exception(ErrorHandler.of(ErrorCode.SERVER_ERROR, "demasiadas redirecciones"))
    }

    /** Valida el enlace y, si la política lo exige, comprueba que ninguna dirección resuelta sea local o interna. */
    private fun guard(url: String) {
        LinkValidator.check(url, policy)?.let { throw Cat2Exception(it) }
        if (policy.allowPrivateHosts) return
        val host = URL(url).host.removePrefix("[").removeSuffix("]")
        for (address in InetAddress.getAllByName(host)) {
            if (isInternalAddress(address)) {
                throw Cat2Exception(
                    ErrorHandler.of(ErrorCode.INVALID_LINK, "El servidor del enlace resuelve a una dirección de red local o interna."),
                )
            }
        }
    }

    private fun isInternalAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress
        ) {
            return true
        }
        val bytes = address.address
        if (bytes.size == 4) {
            val a = bytes[0].toInt() and 0xFF
            val b = bytes[1].toInt() and 0xFF
            return (a == 100 && b in 64..127) || (a == 198 && b in 18..19) || a >= 240
        }
        // IPv6: direcciones locales únicas (fc00::/7).
        return bytes.size == 16 && (bytes[0].toInt() and 0xFE) == 0xFC
    }

    override fun getText(url: String, maxBytes: Int): HttpTextResult {
        val connection = connect(url, accept = "application/json, */*")
        try {
            val status = connection.responseCode
            val stream = if (status in 200..299) connection.inputStream else connection.errorStream
            val bytes = stream?.use { readLimited(it, maxBytes) } ?: ByteArray(0)
            return HttpTextResult(status, bytes.decodeToString())
        } finally {
            connection.disconnect()
        }
    }

    override fun probe(url: String): HttpProbe {
        val connection = connect(url, "bytes=0-0")
        try {
            val status = connection.responseCode
            val type = connection.contentType
            val total = when (status) {
                206 -> parseContentRange(connection.getHeaderField("Content-Range")).second
                200 -> connection.getHeaderField("Content-Length")?.toLongOrNull()
                else -> null
            }
            return HttpProbe(status, type, total)
        } finally {
            connection.disconnect()
        }
    }

    override fun open(url: String, startByte: Long): HttpStream {
        val connection = connect(url, if (startByte > 0) "bytes=$startByte-" else null)
        val status = connection.responseCode
        val type = connection.contentType
        if (status !in 200..299) {
            try {
                connection.errorStream?.close()
            } catch (_: Exception) {
            }
            connection.disconnect()
            return HttpStream(status, null, null, null, type, null)
        }
        val length = connection.getHeaderField("Content-Length")?.toLongOrNull()
        val range = parseContentRange(connection.getHeaderField("Content-Range"))
        return HttpStream(status, length, range.first, range.second, type, JvmByteSource(connection, connection.inputStream))
    }

    private fun readLimited(input: InputStream, max: Int): ByteArray {
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            total += read
            if (total > max) throw Cat2Exception(ErrorHandler.of(ErrorCode.SERVER_ERROR, "respuesta demasiado grande"))
            out.write(buffer, 0, read)
        }
        return out.toByteArray()
    }

    private fun parseContentRange(header: String?): Pair<Long?, Long?> {
        if (header == null) return null to null
        val value = header.trim().removePrefix("bytes").trim()
        val total = value.substringAfter('/', "").trim().toLongOrNull()
        val start = value.substringBefore('/').substringBefore('-').trim().toLongOrNull()
        return start to total
    }
}

private class JvmByteSource(
    private val connection: HttpURLConnection,
    private val stream: InputStream,
) : ByteSource {
    override fun read(buffer: ByteArray): Int = stream.read(buffer)

    override fun abort() {
        try {
            connection.disconnect()
        } catch (_: Exception) {
        }
    }

    override fun close() {
        try {
            stream.close()
        } catch (_: Exception) {
        }
        abort()
    }
}

/** Acceso a archivos con java.io. Android y Windows lo extienden o lo usan tal cual. */
open class JvmTransferFiles(private val partsDir: File) : TransferFiles {
    init {
        partsDir.mkdirs()
        restrictToOwner(partsDir)
    }

    /** Solo el propietario accede a la carpeta de parciales (en sistemas que lo permiten). */
    private fun restrictToOwner(dir: File) {
        try {
            dir.setReadable(false, false)
            dir.setReadable(true, true)
            dir.setWritable(false, false)
            dir.setWritable(true, true)
            dir.setExecutable(false, false)
            dir.setExecutable(true, true)
        } catch (_: Exception) {
            // Mejor esfuerzo: en Windows los permisos los gestionan las ACL del perfil del usuario.
        }
    }

    /** El identificador solo puede contener letras, números y guiones: nunca separadores ni "..". */
    override fun partPath(taskId: String): String {
        val safe = taskId.filter { it.isLetterOrDigit() || it == '-' }.ifEmpty { "tarea" }
        return File(partsDir, "$safe.part").absolutePath
    }

    private fun isInsideParts(file: File): Boolean =
        try {
            file.canonicalFile.parentFile == partsDir.canonicalFile
        } catch (_: Exception) {
            false
        }

    override fun size(path: String): Long {
        val file = File(path)
        return if (file.isFile) file.length() else 0L
    }

    override fun openWrite(path: String, append: Boolean): ByteSink {
        val out = FileOutputStream(File(path), append)
        return object : ByteSink {
            override fun write(buffer: ByteArray, offset: Int, length: Int) = out.write(buffer, offset, length)
            override fun flush() = out.flush()
            override fun close() = out.close()
        }
    }

    override fun openRead(path: String): ByteSource {
        val input = FileInputStream(File(path))
        return object : ByteSource {
            override fun read(buffer: ByteArray): Int = input.read(buffer)
            override fun abort() = input.close()
            override fun close() = input.close()
        }
    }

    /** Solo borra archivos de la carpeta de parciales: nunca archivos del usuario ni rutas ajenas. */
    override fun delete(path: String) {
        val file = File(path)
        if (isInsideParts(file)) file.delete()
    }

    override fun fileExists(displayPath: String): Boolean? {
        // Las ubicaciones de carpetas elegidas con el selector de Android no son rutas reales: no se pueden comprobar.
        if (displayPath.startsWith("content://")) return null
        val file = File(displayPath)
        return if (file.isAbsolute) file.exists() else null
    }

    override fun listPartTaskIds(): List<String> =
        partsDir.listFiles { file -> file.isFile && file.name.endsWith(".part") }
            ?.map { it.name.removeSuffix(".part") }
            .orEmpty()

    override fun checksum(path: String, algorithm: ChecksumAlgorithm): String {
        val name = when (algorithm) {
            ChecksumAlgorithm.MD5 -> "MD5"
            ChecksumAlgorithm.SHA1 -> "SHA-1"
            ChecksumAlgorithm.SHA256 -> "SHA-256"
        }
        val digest = MessageDigest.getInstance(name)
        FileInputStream(File(path)).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    override fun freeSpace(location: String): Long? {
        if (location.startsWith("content://")) return null
        return usableSpaceOf(File(location))
    }

    override fun partsFreeSpace(): Long? = usableSpaceOf(partsDir)

    private fun usableSpaceOf(directory: File): Long? {
        var dir: File? = directory
        while (dir != null && !dir.exists()) dir = dir.parentFile
        return dir?.usableSpace
    }

    override fun publish(partPath: String, location: String, fileName: String, subfolder: String?): PublishedFile {
        val base = File(location)
        val dir = if (subfolder.isNullOrBlank()) base else File(base, FileNames.sanitize(subfolder))
        dir.mkdirs()
        if (!dir.isDirectory) throw Cat2Exception(ErrorHandler.of(ErrorCode.STORAGE_ERROR))
        // El destino final debe quedar dentro de la carpeta elegida (también si hay enlaces simbólicos).
        val baseCanonical = base.canonicalFile
        val dirCanonical = dir.canonicalFile
        if (dirCanonical != baseCanonical && !dirCanonical.path.startsWith(baseCanonical.path + File.separator)) {
            throw Cat2Exception(ErrorHandler.of(ErrorCode.STORAGE_ERROR, "La subcarpeta de destino no es válida."))
        }
        val target = uniqueTarget(dirCanonical, FileNames.sanitize(fileName))
        val source = File(partPath)
        if (!source.renameTo(target)) {
            // Otro sistema de archivos: se copia a un archivo temporal y se renombra, así nunca queda un archivo
            // incompleto con el nombre final.
            val temp = File(dirCanonical, "${target.name}.cat2tmp")
            try {
                source.copyTo(temp, overwrite = true)
                if (!temp.renameTo(target)) throw java.io.IOException("No se pudo completar el guardado")
            } catch (e: Exception) {
                temp.delete()
                throw Cat2Exception(ErrorHandler.storage(e), e)
            }
            source.delete()
        }
        return PublishedFile(target.absolutePath, target.length())
    }

    /** Evita sobrescribir: "nombre.mp4", "nombre (1).mp4", "nombre (2).mp4"... */
    protected fun uniqueTarget(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var n = 1
        while (candidate.exists()) {
            candidate = File(dir, "$base ($n)$ext")
            n++
        }
        return candidate
    }
}
