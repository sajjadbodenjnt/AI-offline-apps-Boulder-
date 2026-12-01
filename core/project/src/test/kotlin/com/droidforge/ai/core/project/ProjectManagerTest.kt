package com.droidforge.ai.core.project

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `creates project, edits files, searches, and exports-imports ZIP cleanly`() = runTest {
        val root = tempFolder.newFolder("projects")
        val pm = ProjectManager(root)

        val created = pm.createProject("CalcPro", "com.droidforge.calcpro", ProjectTemplate.CALCULATOR_PRO)
        assertTrue(created.isSuccess)
        val meta = created.getOrThrow()

        val files = pm.listFiles(meta)
        assertTrue(files.any { it.relativePath == "app/src/main/AndroidManifest.xml" })

        val mainKt = "app/src/main/kotlin/com/droidforge/calcpro/MainActivity.kt"
        val original = pm.readFile(meta, mainKt)
        assertTrue(original.contains("CalculatorScreen"))

        assertTrue(pm.saveFile(meta, "app/src/main/kotlin/com/droidforge/calcpro/Helper.kt", "package com.droidforge.calcpro\nfun helperValue() = 42\n").isSuccess)
        val matches = pm.searchInProject(meta, "helperValue")
        assertEquals(1, matches.size)

        val zipOut = ByteArrayOutputStream()
        val exported = pm.exportToZip(meta, zipOut)
        assertTrue(exported.isSuccess)

        val imported = pm.importFromZip("CalcProImported", ByteArrayInputStream(zipOut.toByteArray()))
        assertTrue(imported.isSuccess)
        assertEquals("com.droidforge.calcpro", imported.getOrThrow().packageName)
        assertTrue(pm.runStaticChecks(imported.getOrThrow()).isEmpty())
    }

    @Test
    fun `rejects malicious ZIP traversal on import`() = runTest {
        val root = tempFolder.newFolder("projects_sec")
        val pm = ProjectManager(root)

        val badZip = ByteArrayOutputStream().use { baos ->
            ZipOutputStream(baos).use { zos ->
                zos.putNextEntry(ZipEntry("../../../escaped.txt"))
                zos.write("bad".toByteArray())
                zos.closeEntry()
            }
            baos.toByteArray()
        }

        val res = pm.importFromZip("EvilApp", ByteArrayInputStream(badZip))
        assertFalse(res.isSuccess)
    }
}
