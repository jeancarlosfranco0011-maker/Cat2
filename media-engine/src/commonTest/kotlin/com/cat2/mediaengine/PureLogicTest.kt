package com.cat2.mediaengine

import com.cat2.shared.model.DownloadItem
import com.cat2.shared.model.DownloadStatus
import com.cat2.shared.model.MediaType
import com.cat2.shared.model.OrganizationMode
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

private fun fmt(
    id: String, type: MediaType, rank: Int, height: Int? = null, size: Long? = null,
    bitrate: Int? = null, duration: Int? = null,
) = MediaFormat(id, id, "mp4", type, rank, height, bitrate, size, duration, "https://x/$id", null, true)

class FormatCatalogTest {
    private val formats = listOf(
        fmt("v360", MediaType.VIDEO, 360, 360, 30_000_000),
        fmt("v720", MediaType.VIDEO, 720, 720, 90_000_000),
        fmt("v1080", MediaType.VIDEO, 1080, 1080, 200_000_000),
        fmt("a128", MediaType.AUDIO, 128, null, 5_000_000, 128),
    )

    @Test fun best_picksHighestVideo() = assertEquals("v1080", FormatCatalog.select(formats, QualityPreference.BEST)?.id)

    @Test fun balanced_picksHighestUpTo720() = assertEquals("v720", FormatCatalog.select(formats, QualityPreference.BALANCED)?.id)

    @Test fun smallest_picksSmallestKnownSize() = assertEquals("a128", FormatCatalog.select(formats, QualityPreference.SMALLEST)?.id)

    @Test fun audioOnly_picksAudio() = assertEquals("a128", FormatCatalog.select(formats, QualityPreference.AUDIO_ONLY)?.id)

    @Test fun audioOnly_withoutAudio_isNullAndUnavailable() {
        val videos = formats.filter { it.mediaType == MediaType.VIDEO }
        assertNull(FormatCatalog.select(videos, QualityPreference.AUDIO_ONLY))
        assertFalse(FormatCatalog.isAvailable(videos, QualityPreference.AUDIO_ONLY))
    }

    @Test fun sorted_putsVideoFirstThenByQuality() =
        assertEquals(listOf("v1080", "v720", "v360", "a128"), FormatCatalog.sorted(formats.shuffled()).map { it.id })

    @Test fun estimate_exactWhenSizeKnown() {
        val e = FormatCatalog.estimate(formats[0], 0)
        assertEquals(30_000_000L, e.bytes)
        assertTrue(e.isExact)
    }

    @Test fun estimate_fromBitrateAndDuration() {
        val e = FormatCatalog.estimate(fmt("x", MediaType.AUDIO, 1, bitrate = 128), 100)
        assertEquals(1_600_000L, e.bytes)
        assertFalse(e.isExact)
    }

    @Test fun estimate_unknownWithoutData() = assertNull(FormatCatalog.estimate(fmt("x", MediaType.VIDEO, 1), 0).bytes)
}

class SmallUtilitiesTest {
    @Test fun fileNames_sanitizeInvalidAndReserved() {
        assertEquals("a_b_c.mp4", FileNames.sanitize("a:b?c.mp4"))
        assertEquals("_CON.mp4", FileNames.sanitize("CON.mp4"))
        assertEquals("archivo", FileNames.sanitize("..."))
        assertEquals("mp4", FileNames.extensionOf("Video.MP4"))
    }

    @Test fun urlText_roundTrips() {
        assertEquals("a%20b/%C3%A1.mp4", UrlText.encodePath("a b/á.mp4"))
        assertEquals("a b/á.mp4", UrlText.decode("a%20b/%C3%A1.mp4"))
        assertEquals("/dir/file.mp4", UrlText.pathOf("https://host.example/dir/file.mp4?x=1#y"))
    }

    @Test fun checksum_encodeDecode() {
        val c = Checksum(ChecksumAlgorithm.SHA1, "ABCDEF0123")
        assertEquals("sha1:abcdef0123", c.encode())
        assertEquals(c.copy(hex = "abcdef0123"), Checksum.decode("sha1:abcdef0123"))
        assertNull(Checksum.decode("sha1:zzz"))
        assertNull(Checksum.decode("nada"))
    }

    @Test fun errorHandler_mapsHttpStatuses() {
        assertEquals(ErrorCode.ACCESS_RESTRICTED, ErrorHandler.http(401).code)
        assertEquals(ErrorCode.ACCESS_RESTRICTED, ErrorHandler.http(403).code)
        assertEquals(ErrorCode.NOT_FOUND, ErrorHandler.http(404).code)
        assertTrue(ErrorHandler.http(503).retryable)
        assertFalse(ErrorHandler.http(404).retryable)
    }

    @Test fun errorHandler_mapsCommonExceptions() {
        assertEquals(ErrorCode.STORAGE_FULL, ErrorHandler.storage(Exception("No space left on device")).code)
        assertEquals(ErrorCode.UNKNOWN, ErrorHandler.handle(IllegalStateException("x")).code)
        val wrapped = Cat2Exception(ErrorHandler.of(ErrorCode.NOT_AUTHORIZED))
        assertEquals(ErrorCode.NOT_AUTHORIZED, ErrorHandler.handle(wrapped).code)
    }

    @Test fun mediaSignature_acceptsRealHeadersAndRejectsText() {
        val mp4 = byteArrayOf(0, 0, 0, 0x18, 'f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
        assertTrue(MediaSignature.matches("mp4", mp4))
        assertTrue(MediaSignature.matches("ogv", "OggS....".encodeToByteArray()))
        assertTrue(MediaSignature.matches("mp3", "ID3....".encodeToByteArray()))
        assertFalse(MediaSignature.matches("mp4", "<!DOCTYPE html>".encodeToByteArray()))
        assertFalse(MediaSignature.matches("webm", "{\"error\":1}".encodeToByteArray()))
        assertFalse(MediaSignature.matches("mp4", ByteArray(0)))
    }
}

class ArchiveOrgProviderTest {
    private val unusedHttp = object : HttpFetcher {
        override fun getText(url: String, maxBytes: Int) = error("no se usa")
        override fun probe(url: String) = error("no se usa")
        override fun open(url: String, startByte: Long) = error("no se usa")
    }
    private val provider = ArchiveOrgProvider(unusedHttp)

    private fun item(licenseLine: String, extra: String = "") = """
        {"metadata":{"identifier":"demo-item","title":"Película de prueba","creator":"Autora",
         "description":"<p>Descripción <b>breve</b></p>"$licenseLine$extra},
         "files":[
          {"name":"demo item.mp4","source":"original","format":"MPEG4","size":"1000","height":"480","length":"65.5","sha1":"AA11","md5":"bb22"},
          {"name":"demo-item_512kb.mp4","source":"derivative","format":"512Kb MPEG4","size":"400","height":"360","length":"65.5","md5":"cc33"},
          {"name":"demo-item.ogv","source":"derivative","format":"Ogg Video","size":"700"},
          {"name":"demo-item.mp3","source":"derivative","format":"VBR MP3","size":"90","bitrate":"128","length":"01:05"},
          {"name":"demo-item_meta.xml","source":"metadata","format":"Metadata","size":"10"},
          {"name":"demo-item.torrent","source":"metadata","format":"Archive BitTorrent"},
          {"name":"secret.mp4","source":"original","private":"true","size":"5"}
         ]}
    """.trimIndent()

    @Test fun extractIdentifier_acceptsDetailsAndDownloadLinks() {
        assertEquals("abc-1", provider.extractIdentifier("https://archive.org/details/abc-1"))
        assertEquals("abc-1", provider.extractIdentifier("archive.org/details/abc-1?x=1"))
        assertEquals("abc-1", provider.extractIdentifier("https://www.archive.org/download/abc-1/file.mp4"))
        assertNull(provider.extractIdentifier("https://example.com/details/abc"))
        assertNull(provider.extractIdentifier("https://archive.org/"))
    }

    @Test fun parse_creativeCommonsItem_listsOnlyPublicMediaFiles() {
        val info = provider.parse("demo-item", item(""","licenseurl":"https://creativecommons.org/licenses/by/4.0/""""))
        assertEquals(Authorization.LICENSED, info.authorization)
        assertEquals("Creative Commons BY 4.0", info.licenseLabel)
        assertEquals("Película de prueba", info.title)
        assertEquals("Descripción breve", info.description)
        assertEquals(4, info.formats.size)
        assertEquals("demo item.mp4", info.formats.first().id)
        assertEquals(65, info.durationSeconds)
        val original = info.formats.first()
        assertEquals("https://archive.org/download/demo-item/demo%20item.mp4", original.url)
        assertEquals(Checksum(ChecksumAlgorithm.SHA1, "aa11"), original.checksum)
        assertEquals(Checksum(ChecksumAlgorithm.MD5, "cc33"), info.formats.first { it.id == "demo-item_512kb.mp4" }.checksum)
        assertTrue(info.formats.none { it.id == "secret.mp4" || it.id.endsWith(".xml") || it.id.endsWith(".torrent") })
        assertEquals(65, info.formats.first { it.container == "mp3" }.durationSeconds)
    }

    @Test fun parse_publicDomainMarkAndNotInCopyright() {
        assertEquals(
            Authorization.PUBLIC_DOMAIN,
            provider.parse("demo-item", item(""","licenseurl":"https://creativecommons.org/publicdomain/zero/1.0/"""")).authorization,
        )
        val notInCopyright = provider.parse("demo-item", item("""""", ""","possible-copyright-status":"NOT_IN_COPYRIGHT""""))
        assertEquals(Authorization.PUBLIC_DOMAIN, notInCopyright.authorization)
    }

    @Test fun parse_withoutLicense_isRejected() {
        val e = assertFailsWith<Cat2Exception> { provider.parse("demo-item", item("")) }
        assertEquals(ErrorCode.NOT_AUTHORIZED, e.error.code)
    }

    @Test fun parse_restrictedItems_areRejected() {
        val lending = item(""","licenseurl":"https://creativecommons.org/licenses/by/4.0/"""", ""","access-restricted-item":"true"""")
        assertEquals(ErrorCode.ACCESS_RESTRICTED, assertFailsWith<Cat2Exception> { provider.parse("demo-item", lending) }.error.code)
    }

    @Test fun parse_missingItem_isNotFound() {
        assertEquals(ErrorCode.NOT_FOUND, assertFailsWith<Cat2Exception> { provider.parse("x", "{}") }.error.code)
        assertNotNull(provider.displayName)
    }
}

class PoliciesTest {
    @Test fun retryPolicy_doublesUntilTheCap() {
        val policy = RetryPolicy(baseDelayMs = 2_000, maxDelayMs = 10_000)
        assertEquals(2_000L, policy.delayMs(0))
        assertEquals(4_000L, policy.delayMs(1))
        assertEquals(8_000L, policy.delayMs(2))
        assertEquals(10_000L, policy.delayMs(3))
        assertEquals(10_000L, policy.delayMs(50))
    }

    @Test fun retryPolicy_onlyRetriesTemporaryErrors() {
        assertTrue(RetryPolicy.isRetryable(ErrorHandler.of(ErrorCode.NETWORK_UNAVAILABLE)))
        assertTrue(RetryPolicy.isRetryable(ErrorHandler.of(ErrorCode.TIMEOUT)))
        assertTrue(RetryPolicy.isRetryable(ErrorHandler.http(503)))
        assertTrue(RetryPolicy.isRetryable(ErrorHandler.of(ErrorCode.INTERRUPTED)))
        assertFalse(RetryPolicy.isRetryable(ErrorHandler.of(ErrorCode.VERIFICATION_FAILED)))
        assertFalse(RetryPolicy.isRetryable(ErrorHandler.http(404)))
        assertFalse(RetryPolicy.isRetryable(ErrorHandler.http(403)))
        assertFalse(RetryPolicy.isRetryable(ErrorHandler.of(ErrorCode.STORAGE_FULL)))
        assertFalse(RetryPolicy.isRetryable(ErrorHandler.of(ErrorCode.NOT_AUTHORIZED)))
    }

    private fun item(type: MediaType, provider: String) = DownloadItem(
        "1", "t", "u", provider, type, DownloadStatus.COMPLETED, 1f, 1, 1, 0, null, 0, 0,
    )

    @Test fun organization_choosesSubfolders() {
        assertNull(OrganizationPlanner.subfolder(OrganizationMode.NONE, item(MediaType.VIDEO, "direct"), 0))
        assertEquals("Vídeo", OrganizationPlanner.subfolder(OrganizationMode.BY_TYPE, item(MediaType.VIDEO, "direct"), 0))
        assertEquals("Audio", OrganizationPlanner.subfolder(OrganizationMode.BY_TYPE, item(MediaType.AUDIO, "direct"), 0))
        assertEquals("Internet Archive", OrganizationPlanner.subfolder(OrganizationMode.BY_SOURCE, item(MediaType.VIDEO, "archive.org"), 0))
        assertEquals("Enlaces directos", OrganizationPlanner.subfolder(OrganizationMode.BY_SOURCE, item(MediaType.VIDEO, "direct"), 0))
        val month = OrganizationPlanner.subfolder(OrganizationMode.BY_DATE, item(MediaType.VIDEO, "direct"), 1_700_000_000_000)!!
        assertEquals(7, month.length)
        assertEquals('-', month[4])
    }
}

class LinkValidatorTest {
    private fun code(url: String, policy: NetworkPolicy = NetworkPolicy.Strict) = LinkValidator.check(url, policy)?.code

    @Test fun acceptsNormalHttpsLinks() {
        assertNull(code("https://example.com/video.mp4"))
        assertNull(code("https://cdn.example.org:8443/a/b.mp3?x=1#y"))
        assertNull(code("https://download.blender.org/peach/bigbuckbunny_movies/BigBuckBunny_320x180.mp4"))
    }

    @Test fun rejectsInsecureAndUnknownSchemes() {
        assertEquals(ErrorCode.INVALID_LINK, code("http://example.com/a.mp4"))
        assertEquals(ErrorCode.INVALID_LINK, code("file:///etc/passwd"))
        assertEquals(ErrorCode.INVALID_LINK, code("ftp://example.com/a.mp4"))
        assertEquals(ErrorCode.INVALID_LINK, code("javascript:alert(1)"))
        assertNull(code("http://example.com/a.mp4", NetworkPolicy(allowInsecure = true)))
    }

    @Test fun rejectsCredentialsAndOddCharacters() {
        assertEquals(ErrorCode.INVALID_LINK, code("https://user:pass@example.com/a.mp4"))
        assertEquals(ErrorCode.INVALID_LINK, code("https://example.com/a b.mp4"))
        assertEquals(ErrorCode.INVALID_LINK, code("https://example.com/a\u0000.mp4"))
        assertEquals(ErrorCode.INVALID_LINK, code("https://" + "a".repeat(3000) + ".com/x.mp4"))
        assertEquals(ErrorCode.INVALID_LINK, code("https:///a.mp4"))
    }

    @Test fun rejectsLocalAndInternalHosts() {
        val blocked = listOf(
            "https://localhost/a.mp4", "https://127.0.0.1/a.mp4", "https://127.1/a.mp4", "https://2130706433/a.mp4",
            "https://0x7f.0.0.1/a.mp4", "https://10.0.0.5/a.mp4", "https://172.16.0.1/a.mp4", "https://172.31.255.1/a.mp4",
            "https://192.168.1.1/a.mp4", "https://169.254.169.254/latest/meta-data", "https://100.64.0.1/a.mp4",
            "https://0.0.0.0/a.mp4", "https://[::1]/a.mp4", "https://[fe80::1]/a.mp4", "https://[fd00::1]/a.mp4",
            "https://[::ffff:127.0.0.1]/a.mp4", "https://router/a.mp4", "https://nas.local/a.mp4",
            "https://servidor.internal/a.mp4", "https://example.com:22/a.mp4",
        )
        blocked.forEach { assertEquals(ErrorCode.INVALID_LINK, code(it), it) }
        assertNull(code("https://172.32.0.1/a.mp4"), "172.32 ya no es red privada")
        assertNull(code("https://8.8.8.8/a.mp4"))
        assertNull(code("https://example.com:8443/a.mp4"))
        assertNull(code("https://127.0.0.1/a.mp4", NetworkPolicy.Permissive))
    }

    @Test fun basicCheckAcceptsSchemelessArchiveLinks() {
        assertNull(LinkValidator.checkBasic("archive.org/details/algo"))
        assertEquals(ErrorCode.INVALID_LINK, LinkValidator.checkBasic("archive.org/details/a b")?.code)
    }
}

class FileNameSecurityTest {
    @Test fun stripsInvisibleAndDirectionCharactersUsedToDisguiseExtensions() {
        val rlo = "\u202E"
        assertEquals("evilfdp.exe", FileNames.sanitize("evil${rlo}fdp.exe").let { it })
        assertEquals("ab.mp4", FileNames.sanitize("a\u200Bb\u0007.mp4"))
        assertEquals("film.mp4", FileNames.sanitize("fi\u2028lm.mp4"))
    }

    @Test fun neutralizesPathsHiddenFilesAndLongNames() {
        assertEquals("passwd", FileNames.sanitize("../../etc/passwd").substringAfterLast('_'))
        assertEquals("oculto.mp4", FileNames.sanitize(".oculto.mp4"))
        assertEquals("archivo", FileNames.sanitize("   "))
        assertEquals("archivo", FileNames.sanitize("..."))
        assertTrue(FileNames.sanitize("x".repeat(500) + ".mp4").length <= 125)
        assertEquals("_NUL.mp4", FileNames.sanitize("NUL.mp4"))
        assertEquals("a_b.mp4", FileNames.sanitize("a:b.mp4"))
    }
}

class ArchiveOrgLimitsTest {
    private val provider = ArchiveOrgProvider(object : HttpFetcher {
        override fun getText(url: String, maxBytes: Int) = error("no se usa")
        override fun probe(url: String) = error("no se usa")
        override fun open(url: String, startByte: Long) = error("no se usa")
    })

    @Test fun hugeFileListsAreCappedAndUnsafeNamesIgnored() {
        val videos = (1..100).joinToString(",") { """{"name":"v$it.mp4","source":"derivative","size":"${it * 10}","height":"${it + 100}"}""" }
        val audios = (1..50).joinToString(",") { """{"name":"a$it.mp3","source":"derivative","size":"${it * 5}","bitrate":"128"}""" }
        val unsafe = """{"name":"../evil.mp4","source":"original","size":"5"},{"name":"/abs.mp4","source":"original","size":"5"},{"name":"a/../b.mp4","source":"original","size":"5"}"""
        val json = """{"metadata":{"title":"${"T".repeat(500)}","licenseurl":"https://creativecommons.org/licenses/by/4.0/"},"files":[$videos,$audios,$unsafe]}"""
        val info = provider.parse("grande", json)
        assertEquals(20, info.formats.count { it.mediaType == MediaType.VIDEO })
        assertEquals(10, info.formats.count { it.mediaType == MediaType.AUDIO })
        assertTrue(info.formats.none { it.id.contains("..") || it.id.startsWith("/") })
        assertEquals(200, info.title.length)
        assertEquals("v100.mp4", info.formats.first().id, "se conservan los de mayor calidad")
    }
}
