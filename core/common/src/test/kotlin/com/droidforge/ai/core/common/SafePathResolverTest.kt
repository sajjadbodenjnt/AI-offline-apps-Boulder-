package com.droidforge.ai.core.common

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class SafePathResolverTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `resolveInside permits valid nested paths`() {
        val root = tempFolder.newFolder("project")
        val resolved = SafePathResolver.resolveInside(root, "app/src/main/kotlin/MainActivity.kt")
        assertTrue(resolved.canonicalPath.startsWith(root.canonicalPath + File.separator))
    }

    @Test(expected = SafePathResolver.PathEscapeException::class)
    fun `resolveInside blocks parent traversal`() {
        val root = tempFolder.newFolder("project")
        SafePathResolver.resolveInside(root, "../../etc/passwd")
    }

    @Test(expected = SafePathResolver.PathEscapeException::class)
    fun `resolveInside blocks absolute path`() {
        val root = tempFolder.newFolder("project")
        SafePathResolver.resolveInside(root, "/data/local/tmp/evil")
    }

    @Test(expected = SafePathResolver.PathEscapeException::class)
    fun `resolveInside blocks null byte injection`() {
        val root = tempFolder.newFolder("project")
        SafePathResolver.resolveInside(root, "Main.kt\u0000.txt")
    }

    @Test
    fun `validateAndroidPackageName accepts standard packages and rejects invalid ones`() {
        assertTrue(SafePathResolver.isValidAndroidPackageName("com.example.calculator"))
        assertTrue(SafePathResolver.isValidAndroidPackageName("org.droidforge.my_app2"))
        assertFalse(SafePathResolver.isValidAndroidPackageName("SingleSegment"))
        assertFalse(SafePathResolver.isValidAndroidPackageName("com.123invalid.app"))
        assertFalse(SafePathResolver.isValidAndroidPackageName("com.example..app"))
    }
}
