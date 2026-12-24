package com.cat2.mediaengine

import com.cat2.shared.model.MediaType
import com.cat2.shared.platform.ioDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * Proveedor de Internet Archive (archive.org). Solo acepta elementos cuya propia ficha declara una licencia
 * Creative Commons, de dominio público o "sin copyright" y que no tengan acceso restringido (préstamo, ocultos).
 * Las sumas MD5/SHA-1 y los tamaños publicados permiten verificar cada archivo.
 */
class ArchiveOrgProvider(
    private val http: HttpFetcher,
    private val baseUrl: String = "https://archive.org",
) : DownloadProvider {
    override val id: String = "archive.org"
    override val displayName: String = "Internet Archive"

    override fun supports(input: String): Boolean = extractIdentifier(input) != null

    override suspend fun analyze(input: String, options: AnalyzeOptions): SourceInfo {
        val identifier = extractIdentifier(input)
            ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.UNSUPPORTED_SOURCE))
        val response = withContext(ioDispatcher) { http.getText("$baseUrl/metadata/$identifier") }
        if (response.status != 200) throw Cat2Exception(ErrorHandler.http(response.status))
        return parse(identifier, response.body)
    }

    internal fun parse(identifier: String, body: String): SourceInfo {
        val root = try {
            Json.parseToJsonElement(body).jsonObject
        } catch (e: Exception) {
            throw Cat2Exception(ErrorHandler.of(ErrorCode.SERVER_ERROR, "respuesta no válida"), e)
        }
        val meta = root["metadata"] as? JsonObject
            ?: throw Cat2Exception(ErrorHandler.of(ErrorCode.NOT_FOUND, "elemento inexistente"))

        if (meta["access-restricted-item"].asText() == "true" || meta["is_dark"].asText() == "true") {
            throw Cat2Exception(ErrorHandler.of(ErrorCode.ACCESS_RESTRICTED, "elemento restringido"))
        }
        val licenseUrl = meta["licenseurl"].asText()
        val copyrightStatus = meta["possible-copyright-status"].asText()
        val authorization: Authorization
        val licenseLabel: String
        when {
            licenseUrl != null && licenseUrl.contains("publicdomain", ignoreCase = true) -> {
                authorization = Authorization.PUBLIC_DOMAIN
                licenseLabel = licenseLabelOf(licenseUrl)
            }
            licenseUrl != null && licenseUrl.contains("creativecommons.org", ignoreCase = true) -> {
                authorization = Authorization.LICENSED
                licenseLabel = licenseLabelOf(licenseUrl)
            }
            copyrightStatus == "NOT_IN_COPYRIGHT" -> {
                authorization = Authorization.PUBLIC_DOMAIN
                licenseLabel = "Sin copyright (según Internet Archive)"
            }
            else -> throw Cat2Exception(
                ErrorHandler.of(
                    ErrorCode.NOT_AUTHORIZED,
                    "Este elemento de Internet Archive no declara una licencia abierta ni dominio público, " +
                        "así que Cat2 no lo transferirá.",
                ),
            )
        }

        val files = (root["files"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val formats = files.mapNotNull { toFormat(identifier, it) }
        val duration = formats.mapNotNull { it.durationSeconds }.maxOrNull() ?: 0

        return SourceInfo(
            providerId = id,
            providerName = displayName,
            sourceUrl = "https://archive.org/details/$identifier",
            title = meta["title"].asText()?.trim().takeUnless { it.isNullOrEmpty() }?.take(MAX_TITLE) ?: identifier,
            creator = meta["creator"].asText()?.trim()?.take(MAX_CREATOR),
            description = meta["description"].asText()?.let { stripTags(it).take(500) },
            durationSeconds = duration,
            authorization = authorization,
            licenseLabel = licenseLabel,
            licenseUrl = licenseUrl,
            formats = capFormats(FormatCatalog.sorted(formats)),
        )
    }

    private fun toFormat(identifier: String, file: JsonObject): MediaFormat? {
        val name = file["name"].asText() ?: return null
        if (file["private"].asText() == "true") return null
        if (file["source"].asText() == "metadata") return null
        if (name.startsWith("__ia_thumb")) return null
        // Nombres con rutas relativas o separadores raros: se ignoran (evita salir de la carpeta del elemento).
        if (name.startsWith("/") || name.contains('\\') || name.split('/').any { it.isEmpty() || it == "." || it == ".." }) return null
        val extension = FileNames.extensionOf(name)
        val type = MediaExtensions.typeOf(extension) ?: return null

        val size = file["size"].asText()?.toLongOrNull()
        val height = file["height"].asText()?.toIntOrNull()?.takeIf { it > 0 }
        val bitrate = file["bitrate"].asText()?.toIntOrNull()
        val duration = parseDuration(file["length"].asText())
        val checksum = file["sha1"].asText()?.let { Checksum(ChecksumAlgorithm.SHA1, it.lowercase()) }
            ?: file["md5"].asText()?.let { Checksum(ChecksumAlgorithm.MD5, it.lowercase()) }
        val sizeRank = ((size ?: 0L) / 1024L).coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        val rank = when {
            type == MediaType.VIDEO && height != null -> height
            type == MediaType.AUDIO && MediaExtensions.isLossless(extension) -> 100_000
            type == MediaType.AUDIO && bitrate != null -> bitrate
            else -> sizeRank
        }
        val original = file["source"].asText() == "original"
        val label = listOfNotNull(
            extension.uppercase(),
            height?.let { "${it}p" },
            if (type == MediaType.AUDIO && bitrate != null) "$bitrate kbps" else null,
            if (original) "original" else null,
        ).joinToString(" · ")

        return MediaFormat(
            id = name,
            label = label,
            container = extension,
            mediaType = type,
            qualityRank = rank,
            height = height,
            bitrateKbps = bitrate,
            sizeBytes = size,
            durationSeconds = duration,
            url = "$baseUrl/download/$identifier/${UrlText.encodePath(name)}",
            checksum = checksum,
            isOriginal = original,
        )
    }

    /** Una ficha puede listar miles de archivos: se limita la lista para no bloquear la interfaz. */
    private fun capFormats(sorted: List<MediaFormat>): List<MediaFormat> =
        sorted.filter { it.mediaType == MediaType.VIDEO }.take(MAX_VIDEO_FORMATS) +
            sorted.filter { it.mediaType == MediaType.AUDIO }.take(MAX_AUDIO_FORMATS)

    private fun parseDuration(text: String?): Int? {
        if (text == null) return null
        if (text.contains(':')) {
            val parts = text.split(':').map { it.toDoubleOrNull() ?: return null }
            return parts.fold(0.0) { acc, v -> acc * 60 + v }.toInt()
        }
        return text.toDoubleOrNull()?.toInt()
    }

    private fun licenseLabelOf(url: String): String {
        val lower = url.lowercase()
        if (lower.contains("publicdomain/zero")) return "CC0 1.0 (dominio público)"
        if (lower.contains("publicdomain/mark")) return "Marca de dominio público"
        val match = Regex("/licenses/([a-z\\-]+)/([0-9.]+)").find(lower)
        if (match != null) return "Creative Commons ${match.groupValues[1].uppercase()} ${match.groupValues[2]}"
        return url
    }

    private fun stripTags(text: String): String =
        text.replace(Regex("<[^>]*>"), " ").replace(Regex("\\s+"), " ").trim()

    private fun JsonElement?.asText(): String? = when (this) {
        null -> null
        is JsonNull -> null
        is JsonPrimitive -> content
        is JsonArray -> firstOrNull().asText()
        else -> null
    }

    private companion object {
        const val MAX_VIDEO_FORMATS = 20
        const val MAX_AUDIO_FORMATS = 10
        const val MAX_TITLE = 200
        const val MAX_CREATOR = 120
    }

    private val idPattern = Regex("^[A-Za-z0-9][A-Za-z0-9._-]{0,200}$")

    internal fun extractIdentifier(input: String): String? {
        val text = input.trim()
        val noScheme = text.removePrefix("https://").removePrefix("http://")
        val host = noScheme.substringBefore('/').lowercase()
        if (host != "archive.org" && host != "www.archive.org") return null
        val path = noScheme.substringAfter('/', "").substringBefore('?').substringBefore('#')
        val parts = path.split('/').filter { it.isNotEmpty() }
        if (parts.size < 2 || (parts[0] != "details" && parts[0] != "download")) return null
        val identifier = parts[1]
        return if (idPattern.matches(identifier)) identifier else null
    }
}
