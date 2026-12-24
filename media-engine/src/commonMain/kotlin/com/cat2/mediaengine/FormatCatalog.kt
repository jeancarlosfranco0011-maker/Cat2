package com.cat2.mediaengine

import com.cat2.shared.model.MediaType

enum class QualityPreference(val label: String) {
    BEST("Mejor calidad"),
    BALANCED("Equilibrada"),
    SMALLEST("Menor tamaño"),
    AUDIO_ONLY("Solo audio"),
}

/** Tamaño de un formato: exacto si la fuente lo publica, estimado si se calcula con la tasa de bits. */
data class SizeEstimate(val bytes: Long?, val isExact: Boolean)

/** Ordena formatos, aplica la preferencia de calidad y estima tamaños. Lógica pura, sin red ni disco. */
object FormatCatalog {
    fun sorted(formats: List<MediaFormat>): List<MediaFormat> =
        formats.sortedWith(
            compareBy<MediaFormat> { if (it.mediaType == MediaType.VIDEO) 0 else 1 }
                .thenByDescending { it.qualityRank }
                .thenByDescending { it.sizeBytes ?: 0L },
        )

    fun isAvailable(formats: List<MediaFormat>, preference: QualityPreference): Boolean =
        preference != QualityPreference.AUDIO_ONLY || formats.any { it.mediaType == MediaType.AUDIO }

    fun select(formats: List<MediaFormat>, preference: QualityPreference): MediaFormat? {
        if (formats.isEmpty()) return null
        val videos = formats.filter { it.mediaType == MediaType.VIDEO }
        val audios = formats.filter { it.mediaType == MediaType.AUDIO }
        return when (preference) {
            QualityPreference.AUDIO_ONLY -> audios.maxByOrNull { it.qualityRank }
            QualityPreference.BEST -> (videos.ifEmpty { audios }).maxByOrNull { it.qualityRank }
            QualityPreference.SMALLEST -> {
                val sized = formats.filter { (it.sizeBytes ?: 0L) > 0L }
                if (sized.isNotEmpty()) sized.minByOrNull { it.sizeBytes ?: Long.MAX_VALUE }
                else formats.minByOrNull { it.qualityRank }
            }
            QualityPreference.BALANCED -> {
                val pool = videos.ifEmpty { audios }
                val withHeight = pool.filter { it.height != null }
                if (withHeight.isNotEmpty()) {
                    val reasonable = withHeight.filter { (it.height ?: 0) <= 720 }
                    (reasonable.ifEmpty { withHeight }).let { candidates ->
                        if (reasonable.isNotEmpty()) candidates.maxByOrNull { it.qualityRank }
                        else candidates.minByOrNull { it.qualityRank }
                    }
                } else {
                    val ordered = pool.sortedBy { it.qualityRank }
                    ordered.getOrNull(ordered.size / 2)
                }
            }
        }
    }

    fun estimate(format: MediaFormat, fallbackDurationSeconds: Int): SizeEstimate {
        val exact = format.sizeBytes
        if (exact != null && exact > 0) return SizeEstimate(exact, true)
        val bitrate = format.bitrateKbps
        val duration = format.durationSeconds ?: fallbackDurationSeconds
        if (bitrate != null && bitrate > 0 && duration > 0) {
            return SizeEstimate(bitrate * 1000L / 8L * duration, false)
        }
        return SizeEstimate(null, false)
    }
}
