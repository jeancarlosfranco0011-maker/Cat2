package com.cat2.mediaengine

import com.cat2.shared.model.MediaType

/** Extensiones de archivo multimedia que Cat2 sabe transferir como archivos completos. */
object MediaExtensions {
    private val video = setOf("mp4", "m4v", "mkv", "ogv", "webm", "avi", "mov", "mpg", "mpeg")
    private val audio = setOf("mp3", "ogg", "oga", "flac", "wav", "m4a", "opus")

    fun typeOf(extension: String): MediaType? = when (extension.lowercase()) {
        in video -> MediaType.VIDEO
        in audio -> MediaType.AUDIO
        else -> null
    }

    fun isLossless(extension: String): Boolean = extension.lowercase() in setOf("flac", "wav")

    fun mimeOf(extension: String): String = when (extension.lowercase()) {
        "mp4", "m4v" -> "video/mp4"
        "mkv" -> "video/x-matroska"
        "ogv" -> "video/ogg"
        "webm" -> "video/webm"
        "avi" -> "video/x-msvideo"
        "mov" -> "video/quicktime"
        "mpg", "mpeg" -> "video/mpeg"
        "mp3" -> "audio/mpeg"
        "ogg", "oga", "opus" -> "audio/ogg"
        "flac" -> "audio/flac"
        "wav" -> "audio/wav"
        "m4a" -> "audio/mp4"
        else -> "application/octet-stream"
    }
}

/** Codificación porcentual de rutas y nombres (UTF-8), sin depender de la plataforma. */
object UrlText {
    private const val HEX = "0123456789ABCDEF"

    fun encodePath(path: String): String {
        val out = StringBuilder()
        for (byte in path.encodeToByteArray()) {
            val v = byte.toInt() and 0xFF
            val c = v.toChar()
            if (c in 'A'..'Z' || c in 'a'..'z' || c in '0'..'9' || c == '-' || c == '.' || c == '_' || c == '~' || c == '/') {
                out.append(c)
            } else {
                out.append('%').append(HEX[v shr 4]).append(HEX[v and 0x0F])
            }
        }
        return out.toString()
    }

    fun decode(text: String): String {
        if (!text.contains('%')) return text
        val bytes = ArrayList<Byte>()
        var i = 0
        while (i < text.length) {
            val c = text[i]
            if (c == '%' && i + 2 < text.length) {
                val hex = text.substring(i + 1, i + 3).toIntOrNull(16)
                if (hex != null) {
                    bytes.add(hex.toByte())
                    i += 3
                    continue
                }
            }
            bytes.addAll(c.toString().encodeToByteArray().toList())
            i++
        }
        return bytes.toByteArray().decodeToString()
    }

    /** Ruta de una URL sin esquema, consulta ni fragmento. */
    fun pathOf(url: String): String {
        val noScheme = url.substringAfter("://", url)
        val afterHost = if (noScheme.contains('/')) noScheme.substring(noScheme.indexOf('/')) else ""
        return afterHost.substringBefore('?').substringBefore('#')
    }
}
