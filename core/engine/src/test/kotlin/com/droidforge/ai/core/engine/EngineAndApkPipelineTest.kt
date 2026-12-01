package com.droidforge.ai.core.engine

import com.droidforge.ai.core.project.ProjectManager
import com.droidforge.ai.core.project.ProjectTemplate
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class EngineAndApkPipelineTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `ElfHeaderInspector detects glibc desktop binary vs Android Bionic binary`() {
        val glibcElf = tempFolder.newFile("glibc_bin")
        glibcElf.writeBytes(buildMinimalElf64(eMachine = 183, interp = "/lib/ld-linux-aarch64.so.1"))
        val glibcRes = ElfHeaderInspector.inspect(glibcElf)
        assertTrue(glibcRes.isValidElf64)
        assertEquals("aarch64", glibcRes.machine)
        assertTrue(glibcRes.isGlibcDesktopBinary)
        assertFalse(glibcRes.isAndroidBionic)

        val bionicElf = tempFolder.newFile("bionic_bin")
        bionicElf.writeBytes(buildMinimalElf64(eMachine = 183, interp = "/system/bin/linker64"))
        val bionicRes = ElfHeaderInspector.inspect(bionicElf)
        assertTrue(bionicRes.isValidElf64)
        assertTrue(bionicRes.isAndroidBionic)
        assertFalse(bionicRes.isGlibcDesktopBinary)
    }

    @Test
    fun `EnginePackageInstaller rejects tampered checksum and preserves existing working engine`() = runTest {
        val filesRoot = tempFolder.newFolder("files")
        val existingEngine = File(filesRoot, "build-engine").apply { mkdirs() }
        val marker = File(existingEngine, "working_marker.txt").apply { writeText("keep-me") }

        val zipBytes = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("sdk/platforms/android-34/android.jar"))
                zos.write("fake-android-jar-bytes".toByteArray())
                zos.closeEntry()

                val manifest = EnginePackageManifest(
                    packageVersion = "1.0.0",
                    targetAbi = "arm64-v8a",
                    jdkVersion = "17.0.12",
                    gradleVersion = "8.7",
                    sdkPlatform = "android-34",
                    buildToolsVersion = "34.0.0",
                    filesSha256 = mapOf("sdk/platforms/android-34/android.jar" to "0".repeat(64))
                )
                zos.putNextEntry(ZipEntry(EnginePackageInstaller.MANIFEST_NAME))
                zos.write(Json.encodeToString(manifest).toByteArray())
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val installer = EnginePackageInstaller(context = null, filesRoot = filesRoot)
        val result = installer.installFromZipStream(ByteArrayInputStream(zipBytes))
        assertTrue(result.isFailure)
        assertTrue(marker.exists())
        assertEquals("keep-me", marker.readText())
    }

    @Test
    fun `OfflineBuildEngine fails gracefully when engine not installed`() = runTest {
        val root = tempFolder.newFolder("workspace")
        val pm = ProjectManager(File(root, "projects"))
        val project = pm.createProject("DemoApp", "com.droidforge.demo", ProjectTemplate.COMPOSE_STARTER).getOrThrow()

        val engine = OfflineBuildEngine(
            context = null,
            engineRoot = File(root, "missing-engine"),
            outputsRoot = File(root, "outputs"),
            projectManager = pm
        )

        val events = engine.buildApk(project, BuildRequest()).toList()
        assertEquals(BuildStage.FAILED, events.last().stage)
        assertTrue(events.last().errorSummary!!.contains("NOT_INSTALLED"))
    }

    private fun buildMinimalElf64(eMachine: Int, interp: String): ByteArray {
        val ehdrSize = 64
        val phdrSize = 56
        val interpBytes = interp.toByteArray(Charsets.US_ASCII) + byteArrayOf(0)
        val interpOffset = ehdrSize + phdrSize
        val total = ByteArray(interpOffset + interpBytes.size)
        total[0] = 0x7F; total[1] = 'E'.code.toByte(); total[2] = 'L'.code.toByte(); total[3] = 'F'.code.toByte()
        total[4] = 2; total[5] = 1; total[6] = 1
        total[18] = (eMachine and 0xFF).toByte()
        total[19] = ((eMachine shr 8) and 0xFF).toByte()
        total[32] = ehdrSize.toByte()
        total[54] = phdrSize.toByte()
        total[56] = 1
        total[ehdrSize] = 3
        total[ehdrSize + 8] = interpOffset.toByte()
        total[ehdrSize + 32] = interpBytes.size.toByte()
        System.arraycopy(interpBytes, 0, total, interpOffset, interpBytes.size)
        return total
    }
}
