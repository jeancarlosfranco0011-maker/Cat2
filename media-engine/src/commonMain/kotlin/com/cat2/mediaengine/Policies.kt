package com.cat2.mediaengine

import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.MediaType
import com.cat2.shared.model.OrganizationMode
import com.cat2.shared.platform.localYearMonth

/** Espera entre reintentos automáticos: se duplica en cada intento hasta un máximo. */
data class RetryPolicy(
    val baseDelayMs: Long = 2_000,
    val maxDelayMs: Long = 60_000,
) {
    /** Espera antes del reintento número [retryNumber] (0 = primer reintento): 2 s, 4 s, 8 s... */
    fun delayMs(retryNumber: Int): Long {
        var delay = baseDelayMs
        repeat(retryNumber.coerceIn(0, 20)) { delay = minOf(delay * 2, maxDelayMs) }
        return minOf(delay, maxDelayMs)
    }

    companion object {
        /** Solo los errores temporales se reintentan solos. */
        fun isRetryable(error: Cat2Error): Boolean = error.retryable && error.code != ErrorCode.VERIFICATION_FAILED
    }
}

/** Decide en qué subcarpeta de la carpeta de destino se guarda cada archivo. */
object OrganizationPlanner {
    fun subfolder(mode: OrganizationMode, item: DownloadItem, nowMillis: Long): String? = when (mode) {
        OrganizationMode.NONE -> null
        OrganizationMode.BY_TYPE -> if (item.mediaType == MediaType.AUDIO) "Audio" else "Vídeo"
        OrganizationMode.BY_SOURCE -> FileNames.sanitize(sourceName(item.providerId))
        OrganizationMode.BY_DATE -> localYearMonth(nowMillis)
    }

    fun sourceName(providerId: String): String = when (providerId) {
        "archive.org" -> "Internet Archive"
        "direct" -> "Enlaces directos"
        "" -> "Otras fuentes"
        else -> providerId
    }
}
