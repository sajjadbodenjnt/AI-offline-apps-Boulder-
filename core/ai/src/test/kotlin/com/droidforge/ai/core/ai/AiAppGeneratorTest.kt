package com.droidforge.ai.core.ai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AiAppGeneratorTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `parses valid edits and blocks traversal paths`() {
        val root = tempFolder.newFolder("app_project")
        val response = """
            Here is your calculator screen:
            <droidforge_file path="app/src/main/kotlin/com/example/calc/MainActivity.kt">
            package com.example.calc
            class MainActivity
            </droidforge_file>
            <droidforge_file path="../../evil.sh">
            rm -rf /
            </droidforge_file>
        """.trimIndent()

        val edits = AiAppGenerator.parseProposedEdits(response, root)
        assertEquals(2, edits.size)

        val applied = AiAppGenerator.applyEditsSafely(root, edits)
        assertEquals(listOf("app/src/main/kotlin/com/example/calc/MainActivity.kt"), applied.writtenFiles)
        assertEquals(1, applied.rejectedPaths.size)
        assertTrue(File(root, "app/src/main/kotlin/com/example/calc/MainActivity.kt").exists())
    }

    @Test
    fun `builds Qwen ChatML prompt properly`() {
        val prompt = PromptTemplates.buildQwenChatMlPrompt(
            mode = AiAssistantMode.APP_ARCHITECT,
            history = listOf(ChatTurn("user", "Hello")),
            userMessage = "Build a calculator app"
        )
        assertTrue(prompt.contains("<|im_start|>system"))
        assertTrue(prompt.contains("<|im_start|>user\nBuild a calculator app<|im_end|>"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
    }
}
