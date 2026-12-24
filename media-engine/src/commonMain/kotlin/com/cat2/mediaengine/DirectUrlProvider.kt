package com.cat2.mediaengine

import com.cat2.shared.platform.ioDispatcher
import kotlinx.coroutines.withContext

/**
 * Enlaces directos https a archivos de audio o vídeo. Cat2 no puede comprobar los derechos sobre un enlace
 * arbitrario, por lo que exige que la persona declare la base de autorización (propio, con licencia o dominio
 * público). Se rechazan páginas web, manifiestos de streaming y cualquier recurso que pida autenticación.
 */
class DirectUrlProvider(
    private val http: HttpFetcher,
    private val allowInsecure: Boolean = false,
) : DownloadProvider {
    override val id: String = "direct"
    override val displayName: String = "Enlace directo"

    override fun supports(input: String): Boolean {
        val text = input.trim()
        val scheme = text.substringBefore("://", "").lowercase()
        if (scheme != "https" && scheme != "http") return false
        return MediaExtensions.typeOf(FileNames.extensionOf(UrlText.pathOf(text))) != null
    }

    override suspend fun analyze(input: String, options: AnalyzeOptions): SourceInfo {
        val url = input.trim()
        LinkValidator.check(url, if (allowInsecure) NetworkPolicy.Permissive else NetworkPolicy.Strict)
            ?.let { throw Cat2Exception(it) }
        val declaration = options.declaration
            ?: throw Cat2Exception(
                ErrorHandler.of(
                    ErrorCode.NOT_AUTHORIZED,
                    "Para un enlace directo indica la base que autoriza la descarga: contenido propio, con licencia o dominio público.",
                ),
            )
        val checksum = options.expectedSha256?.trim()?.takeIf { it.isNotEmpty() }?.let { text ->
            val hex = text.lowercase()
            if (hex.length != 64 || !hex.all { it in '0'..'9' || it in 'a'..'f' }) {
                throw Cat2Exception(
                    ErrorHandler.of(ErrorCode.UNSUPPORTED_SOURCE, "La suma SHA-256 debe tener 64 caracteres hexadecimales."),
                )
            }
            Checksum(ChecksumAlgorithm.SHA256, hex)
        }

        val probe = withContext(ioDispatcher) { http.probe(url) }
        if (probe.status != 200 && probe.status != 206) throw Cat2Exception(ErrorHandler.http(probe.status))
        val type = probe.contentType?.lowercase().orEmpty()
        if (type.startsWith("text/") || type.contains("mpegurl") || type.contains("dash+xml") || type.contains("json")) {
            throw Cat2Exception(
                ErrorHandler.of(
                    ErrorCode.UNSUPPORTED_SOURCE,
                    "El enlace devuelve una página o un manifiesto de streaming, no un archivo multimedia directo.",
                ),
            )
        }

        val path = UrlText.pathOf(url)
        val extension = FileNames.extensionOf(path)
        val mediaType = MediaExtensions.typeOf(extension)
            ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.UNSUPPORTED_SOURCE))
        val fileName = UrlText.decode(path.substringAfterLast('/'))
        val title = fileName.substringBeforeLast('.', fileName).ifBlank { "Archivo" }
        val size = probe.totalLength?.takeIf { it > 0 }

        val format = MediaFormat(
            id = "direct",
            label = "${extension.uppercase()} · archivo original",
            container = extension,
            mediaType = mediaType,
            qualityRank = 1,
            height = null,
            bitrateKbps = null,
            sizeBytes = size,
            durationSeconds = null,
            url = url,
            checksum = checksum,
            isOriginal = true,
        )
        return SourceInfo(
            providerId = id,
            providerName = displayName,
            sourceUrl = url,
            title = title,
            creator = null,
            description = null,
            durationSeconds = 0,
            authorization = declaration,
            licenseLabel = "${declaration.label} (declarado por ti)",
            licenseUrl = null,
            formats = listOf(format),
        )
    }
}
