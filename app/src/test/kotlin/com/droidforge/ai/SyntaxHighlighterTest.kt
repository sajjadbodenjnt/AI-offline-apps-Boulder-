package com.droidforge.ai

import com.droidforge.ai.ui.editor.CodeLanguage
import com.droidforge.ai.ui.editor.SyntaxHighlightTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SyntaxHighlighterTest {

    @Test
    fun `detects supported IDE languages from file extension`() {
        assertEquals(CodeLanguage.KOTLIN, CodeLanguage.fromFileName("MainActivity.kt"))
        assertEquals(CodeLanguage.GRADLE, CodeLanguage.fromFileName("build.gradle.kts"))
        assertEquals(CodeLanguage.JAVA, CodeLanguage.fromFileName("Helper.java"))
        assertEquals(CodeLanguage.XML, CodeLanguage.fromFileName("AndroidManifest.xml"))
        assertEquals(CodeLanguage.CPP, CodeLanguage.fromFileName("llama_jni.cpp"))
        assertEquals(CodeLanguage.JSON, CodeLanguage.fromFileName("package.json"))
        assertEquals(CodeLanguage.PYTHON, CodeLanguage.fromFileName("script.py"))
        assertEquals(CodeLanguage.MARKDOWN, CodeLanguage.fromFileName("README.md"))
    }

    @Test
    fun `applies span styles for Kotlin keywords and strings`() {
        val code = """
            package com.example
            fun hello() {
                val msg = "DroidForgeAI"
            }
        """.trimIndent()
        val highlighted = SyntaxHighlightTransformation.highlight(code, CodeLanguage.KOTLIN)
        assertEquals(code, highlighted.text)
        assertTrue(highlighted.spanStyles.isNotEmpty())
    }
}
