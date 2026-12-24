package com.cat2.mediaengine

import com.cat2.shared.model.MediaType

/** Base que autoriza la transferencia. Siempre debe constar; sin ella Cat2 no transfiere. */
enum class Authorization(val label: String) {
    OWN_CONTENT("Contenido propio"),
    LICENSED("Con licencia que lo permite"),
    PUBLIC_DOMAIN("Dominio público"),
}

enum class ChecksumAlgorithm(val label: String) {
    MD5("md5"),
    SHA1("sha1"),
    SHA256("sha256"),
}

data class Checksum(val algorithm: ChecksumAlgorithm, val hex: String) {
    fun encode(): String = "${algorithm.label}:${hex.lowercase()}"

    companion object {
        /** Lee el formato "algoritmo:hex". Devuelve null si no es válido. */
        fun decode(text: String?): Checksum? {
            if (text.isNullOrBlank()) return null
            val parts = text.split(":", limit = 2)
            if (parts.size != 2) return null
            val algorithm = ChecksumAlgorithm.entries.firstOrNull { it.label == parts[0] } ?: return null
            val hex = parts[1].trim().lowercase()
            if (hex.isEmpty() || !hex.all { it in '0'..'9' || it in 'a'..'f' }) return null
            return Checksum(algorithm, hex)
        }
    }
}

/** Una variante transferible de un contenido (contenedor, calidad, tamaño). */
data class MediaFormat(
    val id: String,
    val label: String,
    val container: String,
    val mediaType: MediaType,
    /** Mayor valor = mayor calidad. Solo es comparable entre formatos del mismo contenido. */
    val qualityRank: Int,
    val height: Int?,
    val bitrateKbps: Int?,
    val sizeBytes: Long?,
    val durationSeconds: Int?,
    val url: String,
    val checksum: Checksum?,
    val isOriginal: Boolean,
)

/** Resultado del análisis de una fuente autorizada. */
data class SourceInfo(
    val providerId: String,
    val providerName: String,
    val sourceUrl: String,
    val title: String,
    val creator: String?,
    val description: String?,
    val durationSeconds: Int,
    val authorization: Authorization,
    val licenseLabel: String,
    val licenseUrl: String?,
    val formats: List<MediaFormat>,
)

/**
 * Opciones del análisis. [declaration] es la base de autorización que declara la persona para enlaces
 * directos (Cat2 no puede comprobarla). [expectedSha256] permite verificar el archivo si se conoce.
 */
data class AnalyzeOptions(
    val declaration: Authorization? = null,
    val expectedSha256: String? = null,
)
