package com.droidforge.ai.core.model

import com.droidforge.ai.core.common.ChecksumVerifier
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.security.MessageDigest

class ResumableDownloadManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var server: MockWebServer

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun `resumes partial download with HTTP Range and verifies SHA-256`() = runTest {
        val payload = "DroidForgeAI-GGUF-Test-Payload-0123456789ABCDEF".repeat(256).toByteArray()
        val digestHex = MessageDigest.getInstance("SHA-256")
            .digest(payload)
            .joinToString("") { "%02x".format(it) }

        val splitOffset = 1024
        val modelsDir = tempFolder.newFolder("models")
        val partFile = File(modelsDir, "test-model.gguf.part")
        partFile.writeBytes(payload.copyOfRange(0, splitOffset))

        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest): MockResponse {
                val range = request.getHeader("Range")
                return if (range == "bytes=$splitOffset-") {
                    val remaining = payload.copyOfRange(splitOffset, payload.size)
                    MockResponse()
                        .setResponseCode(206)
                        .addHeader("Content-Range", "bytes $splitOffset-${payload.size - 1}/${payload.size}")
                        .addHeader("Content-Length", remaining.size)
                        .setBody(Buffer().write(remaining))
                } else {
                    MockResponse().setResponseCode(200).setBody(Buffer().write(payload))
                }
            }
        }

        val spec = ModelSpec(
            id = "test-model",
            displayName = "Test Model",
            quantization = "Q4_K_M",
            parameterCount = "3B",
            fileName = "test-model.gguf",
            downloadUrl = server.url("/model.gguf").toString(),
            sourceRepo = "https://example.test",
            expectedBytes = payload.size.toLong(),
            sha256 = digestHex,
            licenseName = "Apache-2.0",
            licenseUrl = "https://example.test/LICENSE",
            isCommercialAllowed = true,
            recommendedMinRamGb = 4,
            defaultContextLength = 2048,
            description = "Test"
        )

        val manager = ResumableDownloadManager(modelsDir)
        val result = manager.downloadAndVerify(spec)

        assertTrue(result.isSuccess)
        val finalFile = result.getOrThrow()
        assertTrue(finalFile.exists())
        assertFalse(partFile.exists())
        assertEquals(digestHex, ChecksumVerifier.sha256(finalFile))
        assertEquals("bytes=$splitOffset-", server.takeRequest().getHeader("Range"))
    }

    @Test
    fun `rejects corrupted download and preserves previous working model`() = runTest {
        val modelsDir = tempFolder.newFolder("models_safe")
        val spec = ModelSpec(
            id = "safe-model",
            displayName = "Safe Model",
            quantization = "Q4_K_M",
            parameterCount = "3B",
            fileName = "safe-model.gguf",
            downloadUrl = server.url("/bad.gguf").toString(),
            sourceRepo = "https://example.test",
            expectedBytes = 100L,
            sha256 = "f".repeat(64),
            licenseName = "Apache-2.0",
            licenseUrl = "https://example.test/LICENSE",
            isCommercialAllowed = true,
            recommendedMinRamGb = 4,
            defaultContextLength = 2048,
            description = "Test"
        )

        server.enqueue(MockResponse().setResponseCode(200).setBody("corrupted-bytes"))
        val manager = ResumableDownloadManager(modelsDir)
        val result = manager.downloadAndVerify(spec)

        assertTrue(result.isFailure)
        assertFalse(File(modelsDir, "safe-model.gguf").exists())
        assertFalse(File(modelsDir, "safe-model.gguf.part").exists())
    }
}
