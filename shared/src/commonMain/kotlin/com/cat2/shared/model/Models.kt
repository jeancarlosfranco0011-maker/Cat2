package com.cat2.shared.model

enum class MediaType { VIDEO, AUDIO }

enum class DownloadStatus { QUEUED, DOWNLOADING, VERIFYING, PAUSED, COMPLETED, FAILED, CANCELED }

/** Una tarea de descarga. [progress] va de 0f a 1f. */
data class DownloadItem(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val providerId: String,
    val mediaType: MediaType,
    val status: DownloadStatus,
    val progress: Float,
    val totalBytes: Long,
    val downloadedBytes: Long,
    val durationSeconds: Int,
    val errorMessage: String?,
    val createdAt: Long,
    val updatedAt: Long,
    // Datos de la transferencia real (fase 4). Los valores por defecto mantienen compatibilidad.
    val remoteUrl: String = "",
    val formatId: String = "",
    val formatLabel: String = "",
    val fileName: String = "",
    /** Suma de comprobación esperada con el formato "algoritmo:hex" (p. ej. "sha1:ab12..."). */
    val checksum: String? = null,
    val licenseLabel: String = "",
    val authorization: String = "",
    /** Reintentos automáticos ya realizados tras errores temporales. */
    val retryCount: Int = 0,
    /** Marca de tiempo (ms) antes de la cual la tarea en cola espera para reintentar; 0 = sin espera. */
    val nextRetryAt: Long = 0,
) {
    val isFinished: Boolean
        get() = status == DownloadStatus.COMPLETED ||
            status == DownloadStatus.FAILED ||
            status == DownloadStatus.CANCELED
}

/** Un archivo registrado en la biblioteca. */
data class LibraryItem(
    val id: String,
    val title: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val durationSeconds: Int,
    val path: String,
    val addedAt: Long,
    val sourceUrl: String,
    /** El archivo se comprobó (tamaño y firma) antes de guardarse. */
    val verified: Boolean = false,
    /** Suma de comprobación coincidente, si la fuente la publicaba. */
    val checksum: String? = null,
    val licenseLabel: String = "",
)

enum class HistoryEvent { COMPLETED, FAILED, CANCELED }

data class HistoryEntry(
    val id: Long,
    val title: String,
    val event: HistoryEvent,
    val sizeBytes: Long,
    val timestamp: Long,
    val detail: String?,
    /** Velocidad media de la transferencia completada, en bytes por segundo (0 si no se conoce). */
    val avgSpeedBps: Long = 0,
)

enum class ThemeMode { SYSTEM, LIGHT, DARK }

/** Carpeta personalizada. Si [customLocation] es null se usa la carpeta predeterminada de la plataforma. */
data class StorageSettings(
    val customLocation: String? = null,
    val customLabel: String? = null,
)

/** Cómo se organizan los archivos dentro de la carpeta de destino. */
enum class OrganizationMode(val label: String) {
    NONE("Sin subcarpetas"),
    BY_TYPE("Por tipo (Vídeo / Audio)"),
    BY_SOURCE("Por fuente"),
    BY_DATE("Por mes"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val storage: StorageSettings = StorageSettings(),
    val maxConcurrentDownloads: Int = 2,
    val autoRetry: Boolean = true,
    val maxRetries: Int = 3,
    val organization: OrganizationMode = OrganizationMode.NONE,
) {
    companion object {
        const val MIN_CONCURRENT = 1
        const val MAX_CONCURRENT = 5
        const val MIN_RETRIES = 1
        const val MAX_RETRIES = 6
    }
}

data class DayCount(val label: String, val count: Int)

data class Stats(
    val totalEvents: Int,
    val completed: Int,
    val failed: Int,
    val canceled: Int,
    val downloadedBytes: Long,
    val libraryItems: Int,
    val videoItems: Int,
    val audioItems: Int,
    val last7Days: List<DayCount>,
    val successRatePercent: Int = 0,
    val averageSizeBytes: Long = 0,
    val largestBytes: Long = 0,
    val videoBytes: Long = 0,
    val audioBytes: Long = 0,
    val thisWeek: Int = 0,
    val previousWeek: Int = 0,
    val averageSpeedBps: Long = 0,
)
