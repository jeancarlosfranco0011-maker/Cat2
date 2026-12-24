package com.cat2.mediaengine

data class VerificationReport(
    val sizeBytes: Long,
    /** true si la suma de comprobación publicada por la fuente coincidió. */
    val checksumVerified: Boolean,
    val checksum: Checksum?,
)

/** Comprueba que un archivo descargado esté completo y sea del tipo esperado antes de guardarlo. */
class FileVerifier(private val files: TransferFiles) {
    /** Operación bloqueante (lee el archivo): ejecutar en un dispatcher de E/S. */
    fun verify(path: String, expectedSize: Long?, expectedChecksum: Checksum?, container: String): VerificationReport {
        val size = files.size(path)
        if (size <= 0L) fail("el archivo está vacío")
        if (expectedSize != null && expectedSize > 0 && size != expectedSize) {
            fail("tamaño $size, se esperaban $expectedSize bytes")
        }
        val header = ByteArray(HEADER_SIZE)
        var filled = 0
        val source = files.openRead(path)
        try {
            while (filled < HEADER_SIZE) {
                val chunk = ByteArray(HEADER_SIZE - filled)
                val n = source.read(chunk)
                if (n <= 0) break
                chunk.copyInto(header, filled, 0, n)
                filled += n
            }
        } finally {
            source.close()
        }
        if (!MediaSignature.matches(container, header.copyOf(filled))) {
            fail("el contenido no es un archivo .$container válido")
        }
        if (expectedChecksum != null) {
            val actual = files.checksum(path, expectedChecksum.algorithm)
            if (!actual.equals(expectedChecksum.hex, ignoreCase = true)) fail("la suma ${expectedChecksum.algorithm.label} no coincide")
            return VerificationReport(size, true, expectedChecksum)
        }
        return VerificationReport(size, false, null)
    }

    private fun fail(detail: String): Nothing =
        throw Cat2Exception(ErrorHandler.of(ErrorCode.VERIFICATION_FAILED, detail))

    private companion object {
        const val HEADER_SIZE = 16
    }
}

/** Firmas (primeros bytes) de los formatos multimedia más comunes. */
object MediaSignature {
    private val mp4Atoms = listOf("ftyp", "moov", "mdat", "free", "skip", "wide", "pnot")

    fun matches(container: String, header: ByteArray): Boolean {
        if (header.isEmpty()) return false
        if (looksLikeText(header)) return false
        return when (container.lowercase()) {
            "mp4", "m4a", "m4v" -> header.size >= 8 && mp4Atoms.contains(ascii(header, 4, 4))
            "mp3" -> ascii(header, 0, 3) == "ID3" || (header.size >= 2 && (header[0].toInt() and 0xFF) == 0xFF && (header[1].toInt() and 0xE0) == 0xE0)
            "ogg", "ogv", "oga", "opus" -> ascii(header, 0, 4) == "OggS"
            "webm", "mkv" -> header.size >= 4 && (header[0].toInt() and 0xFF) == 0x1A && (header[1].toInt() and 0xFF) == 0x45 &&
                (header[2].toInt() and 0xFF) == 0xDF && (header[3].toInt() and 0xFF) == 0xA3
            "flac" -> ascii(header, 0, 4) == "fLaC"
            "wav", "avi" -> ascii(header, 0, 4) == "RIFF"
            else -> true
        }
    }

    /** Detecta páginas HTML, JSON o XML guardadas por error con extensión de vídeo o audio. */
    private fun looksLikeText(header: ByteArray): Boolean {
        val first = header[0].toInt().toChar()
        return first == '<' || first == '{' || ascii(header, 0, 5).lowercase() == "<!doc"
    }

    private fun ascii(bytes: ByteArray, start: Int, length: Int): String {
        if (bytes.size < start + length) return ""
        return CharArray(length) { (bytes[start + it].toInt() and 0xFF).toChar() }.concatToString()
    }
}
