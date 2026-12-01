package com.droidforge.ai.core.ai

import kotlinx.serialization.Serializable

enum class AiAssistantMode(val title: String, val subtitle: String) {
    APP_ARCHITECT("App Architect", "Generate or modify full Android project files"),
    CODE_GENERATION("Code Gen", "Write Kotlin, Jetpack Compose, or XML code"),
    CODE_EXPLANATION("Explain", "Explain architecture, APIs, and code behavior"),
    DEBUGGING("Debug", "Diagnose Gradle, Kotlin, or runtime errors")
}

@Serializable
data class ChatTurn(
    val role: String,
    val content: String,
    val timestampMs: Long = System.currentTimeMillis()
)

object PromptTemplates {

    fun systemPromptFor(mode: AiAssistantMode, customSystemPrompt: String? = null): String {
        val base = when (mode) {
            AiAssistantMode.APP_ARCHITECT -> """
You are DroidForgeAI, an offline senior Android Kotlin & Jetpack Compose engineer.
When creating or modifying Android project files, output EVERY file inside an explicit XML tag block:
<droidforge_file path="relative/path/from/project/root">
...complete file contents...
</droidforge_file>
Rules:
- Use valid relative paths only (never absolute paths or '..').
- Use valid Android package names (e.g. com.example.myapp).
- Provide complete, compilable Kotlin/Compose, AndroidManifest.xml, and Gradle files without placeholders or TODOs.
- Target Android minSdk 26, compileSdk 34, Material 3, and Jetpack Compose.
""".trimIndent()

            AiAssistantMode.CODE_GENERATION -> """
You are DroidForgeAI, an offline Android Kotlin & Jetpack Compose developer.
Generate clean, production-ready Kotlin, Jetpack Compose, XML, or Gradle code.
If proposing file changes, wrap each file in:
<droidforge_file path="relative/path">
...file content...
</droidforge_file>
""".trimIndent()

            AiAssistantMode.CODE_EXPLANATION -> """
You are DroidForgeAI, an offline Android systems educator.
Explain the provided code, Android lifecycle behavior, or Gradle configuration clearly and concisely with concrete references to the symbols shown.
""".trimIndent()

            AiAssistantMode.DEBUGGING -> """
You are DroidForgeAI, an offline Android build and runtime debugger.
Identify the root cause of compiler, Gradle, AAPT2, D8, or runtime errors and provide exact corrected file edits using <droidforge_file path="...">...</droidforge_file> when code changes are needed.
""".trimIndent()
        }

        return if (!customSystemPrompt.isNullOrBlank()) {
            "$base\n\nUser Custom Instructions:\n${customSystemPrompt.trim()}"
        } else {
            base
        }
    }

    fun buildQwenChatMlPrompt(
        mode: AiAssistantMode,
        history: List<ChatTurn>,
        userMessage: String,
        projectContextSummary: String? = null,
        customSystemPrompt: String? = null
    ): String {
        val sb = StringBuilder()
        sb.append("<|im_start|>system\n")
        sb.append(systemPromptFor(mode, customSystemPrompt))
        if (!projectContextSummary.isNullOrBlank()) {
            sb.append("\n\nActive Android Project Context:\n")
            sb.append(projectContextSummary.take(3500))
        }
        sb.append("<|im_end|>\n")

        for (turn in history.takeLast(6)) {
            val role = if (turn.role == "assistant") "assistant" else "user"
            sb.append("<|im_start|>").append(role).append("\n")
            sb.append(turn.content.take(2500))
            sb.append("<|im_end|>\n")
        }

        sb.append("<|im_start|>user\n")
        sb.append(userMessage.trim())
        sb.append("<|im_end|>\n<|im_start|>assistant\n")
        return sb.toString()
    }
}
