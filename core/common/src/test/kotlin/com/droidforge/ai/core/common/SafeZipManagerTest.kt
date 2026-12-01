package com.droidforge.ai.core.common

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class SafeZipManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test(expected = SafeZipManager.ZipSecurityException::class)
    fun `extractSafely blocks zip slip traversal`() = runTest {
        val bytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("../../outside.txt"))
                zos.write("malicious".toByteArray())
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val dest = tempFolder.newFolder("sandbox")
        SafeZipManager.extractSafely(ByteArrayInputStream(bytes), dest)
    }

    @Test
    fun `createZipFromDirectory and extractSafely roundtrip cleanly`() = runTest {
        val src = tempFolder.newFolder("srcProject")
        val sub = File(src, "app/src").apply { mkdirs() }
        File(sub, "Main.kt").writeText("fun main() = println(\"OK\")")
        File(src, "build.gradle.kts").writeText("// gradle")

        val zipBytes = ByteArrayOutputStream().use { baos ->
            val count = SafeZipManager.createZipFromDirectory(src, baos)
            assertEquals(2, count)
            baos.toByteArray()
        }

        val dst = tempFolder.newFolder("dstProject")
        val summary = SafeZipManager.extractSafely(ByteArrayInputStream(zipBytes), dst)
        assertEquals(2, summary.fileCount)
        assertTrue(File(dst, "app/src/Main.kt").readText().contains("println(\"OK\")"))
    }
}
