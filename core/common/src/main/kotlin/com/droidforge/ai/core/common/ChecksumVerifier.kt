package com.droidforge.ai.core.common

import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

object ChecksumVerifier {

    private const val BUFFER_SIZE = 256 * 1024

    suspend fun sha256(
        file: File,
        onProgress: ((bytesHashed: Long, totalBytes: Long) -> Unit)? = null
    ): String {
        require(file.exists() && file.isFile) { "File does not exist: ${file.absolutePath}" }
        val total = file.length()
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(BUFFER_SIZE)
        var hashed = 0L

        FileInputStream(file).use { input ->
            while (true) {
                coroutineContext.ensureActive()
                val read = input.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
                hashed += read
                onProgress?.invoke(hashed, total)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    suspend fun verifySha256(
        file: File,
        expectedHex: String,
        onProgress: ((bytesHashed: Long, totalBytes: Long) -> Unit)? = null
    ): VerificationResult {
        val normalizedExpected = expectedHex.trim().lowercase()
        val actual = sha256(file, onProgress)
        return VerificationResult(
            matches = MessageDigest.isEqual(
                actual.toByteArray(Charsets.US_ASCII),
                normalizedExpected.toByteArray(Charsets.US_ASCII)
            ),
            expectedSha256 = normalizedExpected,
            actualSha256 = actual,
            fileSizeBytes = file.length()
        )
    }

    data class VerificationResult(
        val matches: Boolean,
        val expectedSha256: String,
        val actualSha256: String,
        val fileSizeBytes: Long
    )
}
