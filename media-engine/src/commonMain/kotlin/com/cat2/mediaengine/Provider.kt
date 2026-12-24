package com.cat2.mediaengine

/**
 * Proveedor de fuentes autorizadas. Cada proveedor decide, con la información que publica la propia
 * fuente (licencia, acceso), si el contenido se puede transferir, y lanza [Cat2Exception] si no.
 */
interface DownloadProvider {
    val id: String
    val displayName: String
    fun supports(input: String): Boolean
    suspend fun analyze(input: String, options: AnalyzeOptions): SourceInfo
}

class ProviderRegistry(private val providers: List<DownloadProvider>) {
    fun find(input: String): DownloadProvider? = providers.firstOrNull { it.supports(input) }
    fun all(): List<DownloadProvider> = providers
}
