package com.cat2.mediaengine

interface ByteSink {
    fun write(buffer: ByteArray, offset: Int, length: Int)
    fun flush()
    fun close()
}

/** Archivo ya guardado en su destino final. [displayPath] es lo que se muestra en la biblioteca. */
data class PublishedFile(val displayPath: String, val sizeBytes: Long)

/**
 * Acceso a archivos que cambia según la plataforma. Los archivos parciales viven en una carpeta propia de la
 * app; solo se publican en el destino definitivo después de verificarlos.
 */
interface TransferFiles {
    fun partPath(taskId: String): String
    fun size(path: String): Long
    fun openWrite(path: String, append: Boolean): ByteSink
    fun openRead(path: String): ByteSource
    fun delete(path: String)

    /** Identificadores de las transferencias que tienen un archivo parcial en disco. */
    fun listPartTaskIds(): List<String>

    fun checksum(path: String, algorithm: ChecksumAlgorithm): String

    /** Espacio libre en el destino, o null si no se puede conocer (p. ej. carpeta elegida con el selector de Android). */
    fun freeSpace(location: String): Long?
    fun partsFreeSpace(): Long?

    /**
     * Mueve o copia el archivo verificado al destino y devuelve su ubicación final. Si [subfolder] no es null,
     * se crea (o reutiliza) dentro de [location].
     */
    fun publish(partPath: String, location: String, fileName: String, subfolder: String? = null): PublishedFile

    /** Indica si un archivo ya guardado sigue existiendo, o null si no se puede comprobar (carpetas de Android elegidas con SAF). */
    fun fileExists(displayPath: String): Boolean?
}

object FileNames {
    private val invalidChars = setOf('<', '>', ':', '"', '/', '\\', '|', '?', '*')
    private val reserved = setOf(
        "CON", "PRN", "AUX", "NUL",
        "COM1", "COM2", "COM3", "COM4", "COM5", "COM6", "COM7", "COM8", "COM9",
        "LPT1", "LPT2", "LPT3", "LPT4", "LPT5", "LPT6", "LPT7", "LPT8", "LPT9",
    )

    /**
     * Nombre de archivo seguro en Android y Windows: sin separadores de ruta, caracteres de control ni caracteres
     * invisibles o de dirección (que sirven para disfrazar extensiones), sin punto inicial (archivo oculto), sin
     * nombres reservados de Windows y con longitud limitada.
     */
    fun sanitize(name: String): String {
        val visible = name.filter { !isUnsafe(it) }
        var cleaned = visible.map { if (it in invalidChars) '_' else it }.joinToString("").trim()
        // Nunca queda ".." en un nombre: se colapsan los puntos seguidos.
        while (cleaned.contains("..")) cleaned = cleaned.replace("..", ".")
        cleaned = cleaned.trimStart('.').trimEnd('.', ' ')
        // Solo se considera extensión un sufijo corto y alfanumérico.
        val dot = cleaned.lastIndexOf('.')
        val hasExtension = dot > 0 && cleaned.length - dot - 1 in 1..10 && cleaned.substring(dot + 1).all { it.isLetterOrDigit() }
        var base = if (hasExtension) cleaned.substring(0, dot) else cleaned
        val ext = if (hasExtension) cleaned.substring(dot) else ""
        if (base.length > 120) base = base.substring(0, 120).trimEnd('.', ' ')
        if (base.uppercase() in reserved) base = "_$base"
        if (base.isEmpty()) base = "archivo"
        return base + ext
    }

    private fun isUnsafe(c: Char): Boolean =
        c.code < 32 || c.code in 0x7F..0x9F ||
            c.category == CharCategory.FORMAT ||
            c.category == CharCategory.LINE_SEPARATOR ||
            c.category == CharCategory.PARAGRAPH_SEPARATOR ||
            c.category == CharCategory.PRIVATE_USE

    fun extensionOf(name: String): String {
        val dot = name.lastIndexOf('.')
        return if (dot >= 0 && dot < name.length - 1) name.substring(dot + 1).lowercase() else ""
    }
}
