package com.droidforge.ai.core.common

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ChecksumVerifierTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `verifySha256 validates known digest`() = runTest {
        val file = tempFolder.newFile("sample.txt")
        file.writeText("DroidForgeAI")
        val actual = ChecksumVerifier.sha256(file)
        assertEquals(64, actual.length)

        val validResult = ChecksumVerifier.verifySha256(file, actual.uppercase())
        assertTrue(validResult.matches)

        val invalidResult = ChecksumVerifier.verifySha256(file, "0".repeat(64))
        assertFalse(invalidResult.matches)
    }
}
