package com.droidforge.ai.core.ai

import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.SafePathResolver
import java.io.File

data class ProposedFileEdit(
    val relativePath: String,
    val content: String,
    val isNewFile: Boolean
)

data class AppliedFileResult(
    val writtenFiles: List<String>,
    val rejectedPaths: List<Pair<String, String>>
)

object AiAppGenerator {

    private val FILE_BLOCK_REGEX = Regex(
        """<droidforge_file\s+path=["']([^"']+)["']\s*>\s*\n?(.*?)\n?</droidforge_file>""",
        setOf(RegexOption.DOT_MATCHES_ALL)
    )

    fun parseProposedEdits(modelOutput: String, projectRoot: File? = null): List<ProposedFileEdit> {
        val edits = mutableListOf<ProposedFileEdit>()
        for (match in FILE_BLOCK_REGEX.findAll(modelOutput)) {
            val rawPath = match.groupValues[1].trim()
            val content = match.groupValues[2]
            val exists = projectRoot?.let {
                try {
                    SafePathResolver.resolveInside(it, rawPath).exists()
                } catch (_: Exception) {
                    false
                }
            } ?: false

            edits.add(ProposedFileEdit(rawPath, content, !exists))
        }
        return edits
    }

    fun applyEditsSafely(projectRoot: File, edits: List<ProposedFileEdit>): AppliedFileResult {
        val written = mutableListOf<String>()
        val rejected = mutableListOf<Pair<String, String>>()

        for (edit in edits) {
            try {
                val target = SafePathResolver.resolveInside(projectRoot, edit.relativePath)
                if (edit.relativePath.endsWith(".apk") || edit.relativePath.endsWith(".so")) {
                    rejected.add(edit.relativePath to "Binary artifacts cannot be written by AI text output")
                    continue
                }
                target.parentFile?.mkdirs()
                val tmp = File(target.parentFile, "${target.name}.df_tmp")
                tmp.writeText(edit.content, Charsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    target.writeText(edit.content, Charsets.UTF_8)
                    tmp.delete()
                }
                written.add(edit.relativePath)
                AppLogger.info("AiAppGenerator", "Applied AI edit: ${edit.relativePath}")
            } catch (e: Exception) {
                AppLogger.warn("AiAppGenerator", "Rejected unsafe AI path '${edit.relativePath}': ${e.message}")
                rejected.add(edit.relativePath to (e.message ?: "Rejected path"))
            }
        }

        return AppliedFileResult(writtenFiles = written, rejectedPaths = rejected)
    }

    fun buildProjectContextSummary(projectRoot: File, maxFiles: Int = 20): String {
        if (!projectRoot.exists()) return ""
        val files = projectRoot.walkTopDown()
            .filter { it.isFile && !it.path.contains("/build/") && !it.path.contains("/.gradle/") }
            .take(maxFiles)
            .toList()

        val sb = StringBuilder("Project Files:\n")
        for (file in files) {
            val rel = file.relativeTo(projectRoot).path.replace('\\', '/')
            sb.append("- ").append(rel).append(" (${file.length()} bytes)\n")
        }
        return sb.toString()
    }
}
