package com.cat2.mediaengine

import kotlinx.coroutines.runBlocking
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class DirectUrlProviderTest {
    private val servers = mutableListOf<TestServer>()
    private val http = JvmHttpFetcher("Cat2-test", NetworkPolicy.Permissive)
    private val provider = DirectUrlProvider(http, allowInsecure = true)
    private val analyzer = SourceAnalyzer(ProviderRegistry(listOf(ArchiveOrgProvider(http), provider)), NetworkPolicy.Permissive)

    @AfterTest fun cleanup() = servers.forEach { it.stop() }

    private fun server(block: () -> TestServer) = block().also { servers += it }

    @Test fun analyzesSizeAndNameWhenAuthorizationIsDeclared() = runBlocking {
        val s = server { TestServer(mp4Bytes(123_456)) }
        val info = analyzer.analyze(s.url, AnalyzeOptions(Authorization.OWN_CONTENT)).getOrThrow()
        assertEquals("video", info.title)
        assertEquals(123_456L, info.formats.single().sizeBytes)
        assertEquals(Authorization.OWN_CONTENT, info.authorization)
        assertTrue(info.licenseLabel.contains("declarado"))
    }

    @Test fun refusesWithoutDeclaration() = runBlocking {
        val s = server { TestServer(mp4Bytes(1_000)) }
        val error = (analyzer.analyze(s.url).exceptionOrNull() as Cat2Exception).error
        assertEquals(ErrorCode.NOT_AUTHORIZED, error.code)
    }

    @Test fun refusesRestrictedHtmlAndUnsupportedLinks() = runBlocking {
        val forbidden = server { TestServer(mp4Bytes(10), alwaysStatus = 403) }
        assertEquals(
            ErrorCode.ACCESS_RESTRICTED,
            (analyzer.analyze(forbidden.url, AnalyzeOptions(Authorization.LICENSED)).exceptionOrNull() as Cat2Exception).error.code,
        )
        val html = server { TestServer("<html/>".encodeToByteArray(), contentType = "text/html") }
        assertEquals(
            ErrorCode.UNSUPPORTED_SOURCE,
            (analyzer.analyze(html.url, AnalyzeOptions(Authorization.LICENSED)).exceptionOrNull() as Cat2Exception).error.code,
        )
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, (analyzer.analyze("https://example.com/pagina").exceptionOrNull() as Cat2Exception).error.code)
        assertEquals(ErrorCode.EMPTY_INPUT, (analyzer.analyze("  ").exceptionOrNull() as Cat2Exception).error.code)
    }

    @Test fun rejectsMalformedSha256() = runBlocking {
        val s = server { TestServer(mp4Bytes(1_000)) }
        val result = analyzer.analyze(s.url, AnalyzeOptions(Authorization.OWN_CONTENT, expectedSha256 = "1234"))
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, (result.exceptionOrNull() as Cat2Exception).error.code)
    }

    @Test fun httpIsRejectedByDefault() = runBlocking {
        val strict = DirectUrlProvider(http)
        val result = runCatching { strict.analyze("http://example.com/a.mp4", AnalyzeOptions(Authorization.OWN_CONTENT)) }
        assertEquals(ErrorCode.INVALID_LINK, (result.exceptionOrNull() as Cat2Exception).error.code)
    }
}
