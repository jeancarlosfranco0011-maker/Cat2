package com.cat2.mediaengine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class HttpMediaEngineTest {
    private val servers = mutableListOf<TestServer>()
    private val dir = tempDir()
    private val files = JvmTransferFiles(dir)
    private val engine = HttpMediaEngine(JvmHttpFetcher("Cat2-test", NetworkPolicy.Permissive), files)

    @AfterTest fun cleanup() {
        servers.forEach { it.stop() }
        dir.deleteRecursively()
    }

    private fun server(content: ByteArray, block: (ByteArray) -> TestServer = { TestServer(it) }): TestServer =
        block(content).also { servers += it }

    private fun request(server: TestServer, id: String = "t1", expected: Long? = null) =
        TransferRequest(id, server.url, files.partPath(id), expected)

    @Test fun transfersCompleteFile() = runBlocking {
        val data = mp4Bytes(300_000)
        val s = server(data)
        val events = engine.transfer(request(s, expected = data.size.toLong())).toList()
        assertEquals(EngineEvent.Started(data.size.toLong(), 0), events.first())
        assertEquals(EngineEvent.Finished(data.size.toLong()), events.last())
        assertTrue(events.any { it is EngineEvent.Progress })
        assertContentEquals(data, File(files.partPath("t1")).readBytes())
    }

    @Test fun resumesFromPartialFile() = runBlocking {
        val data = mp4Bytes(400_000)
        val s = server(data)
        File(files.partPath("t1")).writeBytes(data.copyOfRange(0, 150_000))
        val events = engine.transfer(request(s, expected = data.size.toLong())).toList()
        assertEquals(EngineEvent.Started(data.size.toLong(), 150_000), events.first())
        assertContentEquals(data, File(files.partPath("t1")).readBytes())
        assertTrue(s.rangeRequests.get() >= 1)
    }

    @Test fun restartsWhenServerIgnoresRange() = runBlocking {
        val data = mp4Bytes(200_000)
        val s = server(data) { TestServer(it, supportsRange = false) }
        File(files.partPath("t1")).writeBytes(ByteArray(5_000) { 7 })
        val events = engine.transfer(request(s, expected = data.size.toLong())).toList()
        assertEquals(0L, (events.first() as EngineEvent.Started).resumedFrom)
        assertContentEquals(data, File(files.partPath("t1")).readBytes())
    }

    @Test fun alreadyCompletePartialSkipsNetwork() = runBlocking {
        val data = mp4Bytes(50_000)
        val s = server(data)
        File(files.partPath("t1")).writeBytes(data)
        val events = engine.transfer(request(s, expected = data.size.toLong())).toList()
        assertIs<EngineEvent.Finished>(events.last())
        assertEquals(0, s.requests.get())
    }

    @Test fun mapsAccessRestricted() = runBlocking {
        val s = server(mp4Bytes(10)) { TestServer(it, alwaysStatus = 403) }
        val e = assertFailsWith<Cat2Exception> { engine.transfer(request(s)).toList() }
        assertEquals(ErrorCode.ACCESS_RESTRICTED, e.error.code)
        assertFalse(e.error.retryable)
    }

    @Test fun mapsNotFound() = runBlocking {
        val s = server(mp4Bytes(10)) { TestServer(it, alwaysStatus = 404) }
        assertEquals(ErrorCode.NOT_FOUND, assertFailsWith<Cat2Exception> { engine.transfer(request(s)).toList() }.error.code)
    }

    @Test fun mapsServerError() = runBlocking {
        val s = server(mp4Bytes(10)) { TestServer(it, alwaysStatus = 503) }
        val e = assertFailsWith<Cat2Exception> { engine.transfer(request(s)).toList() }
        assertEquals(ErrorCode.SERVER_ERROR, e.error.code)
        assertTrue(e.error.retryable)
    }

    @Test fun rejectsHtmlPages() = runBlocking {
        val s = server("<html>hola</html>".encodeToByteArray()) { TestServer(it, contentType = "text/html") }
        assertEquals(ErrorCode.UNSUPPORTED_SOURCE, assertFailsWith<Cat2Exception> { engine.transfer(request(s)).toList() }.error.code)
    }

    @Test fun detectsTruncatedTransferAndKeepsPartial() = runBlocking {
        val data = mp4Bytes(500_000)
        val s = server(data) { TestServer(it, truncateAfter = 100_000) }
        val e = assertFailsWith<Cat2Exception> { engine.transfer(request(s)).toList() }
        assertEquals(ErrorCode.INTERRUPTED, e.error.code)
        assertTrue(e.error.retryable)
        assertTrue(files.size(files.partPath("t1")) in 1 until data.size.toLong())
    }

    @Test fun rejectsServerSizeThatDiffersFromExpected() = runBlocking {
        val s = server(mp4Bytes(1_000))
        val e = assertFailsWith<Cat2Exception> { engine.transfer(request(s, expected = 2_000)).toList() }
        assertEquals(ErrorCode.VERIFICATION_FAILED, e.error.code)
    }

    @Test fun cancellationStopsAStalledTransferQuickly() = runBlocking {
        val data = mp4Bytes(2_000_000)
        val s = server(data) { TestServer(it, stallAfterBytes = 64 * 1024) }
        val job = launch(Dispatchers.Default) { engine.transfer(request(s)).collect { } }
        withTimeout(10_000) { while (files.size(files.partPath("t1")) == 0L) delay(20) }
        val started = System.currentTimeMillis()
        withTimeout(8_000) { job.cancelAndJoin() }
        assertTrue(job.isCancelled)
        assertTrue(System.currentTimeMillis() - started < 6_000, "la cancelación debe cortar la conexión sin esperar al servidor")
    }
}

class FileVerifierTest {
    private val dir = tempDir()
    private val files = JvmTransferFiles(dir)
    private val verifier = FileVerifier(files)

    @AfterTest fun cleanup() {
        dir.deleteRecursively()
    }

    private fun write(name: String, bytes: ByteArray): String = File(dir, name).also { it.writeBytes(bytes) }.absolutePath

    @Test fun acceptsCompleteFileWithMatchingChecksum() {
        val data = mp4Bytes(10_000)
        val path = write("ok.part", data)
        val sha1 = files.checksum(path, ChecksumAlgorithm.SHA1)
        assertEquals(40, sha1.length)
        val report = verifier.verify(path, data.size.toLong(), Checksum(ChecksumAlgorithm.SHA1, sha1), "mp4")
        assertTrue(report.checksumVerified)
        assertEquals(data.size.toLong(), report.sizeBytes)
    }

    @Test fun computesKnownDigests() {
        val path = write("abc.bin", "abc".encodeToByteArray())
        assertEquals("900150983cd24fb0d6963f7d28e17f72", files.checksum(path, ChecksumAlgorithm.MD5))
        assertEquals("a9993e364706816aba3e25717850c26c9cd0d89d", files.checksum(path, ChecksumAlgorithm.SHA1))
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            files.checksum(path, ChecksumAlgorithm.SHA256),
        )
    }

    @Test fun rejectsWrongChecksum() {
        val data = mp4Bytes(2_000)
        val path = write("bad.part", data)
        val e = assertFailsWith<Cat2Exception> {
            verifier.verify(path, data.size.toLong(), Checksum(ChecksumAlgorithm.SHA1, "0".repeat(40)), "mp4")
        }
        assertEquals(ErrorCode.VERIFICATION_FAILED, e.error.code)
    }

    @Test fun rejectsWrongSizeEmptyAndHtmlFiles() {
        val data = mp4Bytes(2_000)
        assertFailsWith<Cat2Exception> { verifier.verify(write("a.part", data), 5_000, null, "mp4") }
        assertFailsWith<Cat2Exception> { verifier.verify(write("empty.part", ByteArray(0)), null, null, "mp4") }
        assertFailsWith<Cat2Exception> { verifier.verify(write("h.part", "<html>error</html>".encodeToByteArray()), null, null, "mp4") }
    }

    @Test fun withoutChecksumReportsSizeOnly() {
        val data = mp4Bytes(2_000)
        val report = verifier.verify(write("n.part", data), data.size.toLong(), null, "mp4")
        assertFalse(report.checksumVerified)
    }

    @Test fun publishMovesFileAndAvoidsOverwriting() {
        val out = File(dir, "salida")
        val first = write("p1.part", mp4Bytes(100))
        val second = write("p2.part", mp4Bytes(200))
        val a = files.publish(first, out.absolutePath, "Mi vídeo: prueba.mp4")
        val b = files.publish(second, out.absolutePath, "Mi vídeo: prueba.mp4")
        assertTrue(File(a.displayPath).isFile)
        assertTrue(File(b.displayPath).isFile)
        assertTrue(a.displayPath != b.displayPath)
        assertEquals(100L, a.sizeBytes)
        assertFalse(File(first).exists())
        assertTrue(File(a.displayPath).name.startsWith("Mi vídeo_ prueba"))
    }
}

class NetworkSecurityTest {
    private val servers = mutableListOf<TestServer>()
    private val strict = JvmHttpFetcher("Cat2-test", NetworkPolicy.Strict)
    private val permissive = JvmHttpFetcher("Cat2-test", NetworkPolicy.Permissive)

    @AfterTest fun cleanup() = servers.forEach { it.stop() }

    private fun server(block: () -> TestServer = { TestServer(mp4Bytes(2_000)) }) = block().also { servers += it }

    @Test fun strictPolicyNeverContactsLocalOrInsecureAddresses() {
        val s = server()
        val error = assertFailsWith<Cat2Exception> { strict.probe(s.url) }
        assertEquals(ErrorCode.INVALID_LINK, error.error.code)
        assertEquals(0, s.requests.get(), "no debe haberse conectado")
    }

    @Test fun redirectsAreFollowedAndValidated() {
        val s = server()
        val probe = permissive.probe(s.redirectUrl)
        assertEquals(206, probe.status)
        assertEquals(2_000L, probe.totalLength)
    }

    @Test fun redirectLoopsAreStopped() {
        val s = server()
        val error = assertFailsWith<Cat2Exception> { permissive.probe(s.loopUrl) }
        assertEquals(ErrorCode.SERVER_ERROR, error.error.code)
        assertTrue(s.requests.get() <= 7, "máximo de redirecciones")
    }

    @Test fun redirectsToOtherSchemesAreRejected() {
        val s = server()
        val error = assertFailsWith<Cat2Exception> { permissive.probe(s.toFileUrl) }
        assertEquals(ErrorCode.INVALID_LINK, error.error.code)
    }
}

class FileSafetyTest {
    private val root = tempDir()
    private val partsDir = File(root, "partes")
    private val files = JvmTransferFiles(partsDir)

    @AfterTest fun cleanup() {
        root.deleteRecursively()
    }

    @Test fun deleteOnlyTouchesTheTemporaryFolder() {
        val userFile = File(root, "importante.mp4").also { it.writeBytes(ByteArray(10)) }
        files.delete(userFile.absolutePath)
        assertTrue(userFile.exists(), "un archivo del usuario nunca se borra")
        val part = File(files.partPath("abc-123")).also { it.writeBytes(ByteArray(10)) }
        files.delete(part.absolutePath)
        assertFalse(part.exists())
    }

    @Test fun partPathCannotEscapeTheTemporaryFolder() {
        val path = File(files.partPath("../../etc/passwd"))
        assertEquals(partsDir.canonicalFile, path.canonicalFile.parentFile)
        assertTrue(path.name.endsWith(".part"))
    }

    @Test fun publishStaysInsideTheChosenFolderAndLeavesNoTempFiles() {
        val base = File(root, "salida")
        val part = File(files.partPath("t1")).also { it.writeBytes(mp4Bytes(500)) }
        val published = files.publish(part.absolutePath, base.absolutePath, "../../peligroso:\u202Efdp.mp4", "../escape")
        val file = File(published.displayPath)
        assertTrue(file.canonicalPath.startsWith(base.canonicalPath + File.separator))
        assertFalse(File(root, "escape").exists())
        assertFalse(file.name.contains(".."))
        assertTrue(file.name.endsWith(".mp4"))
        assertTrue(base.walkTopDown().none { it.name.endsWith(".cat2tmp") })
    }

    @Test fun fileExistsOnlyAnswersForRealPaths() {
        val real = File(root, "a.mp4").also { it.writeBytes(ByteArray(1)) }
        assertEquals(true, files.fileExists(real.absolutePath))
        real.delete()
        assertEquals(false, files.fileExists(real.absolutePath))
        assertNull(files.fileExists("Memoria interna › Download/Cat2/a.mp4"))
        assertNull(files.fileExists("content://tree/x"))
    }
}
