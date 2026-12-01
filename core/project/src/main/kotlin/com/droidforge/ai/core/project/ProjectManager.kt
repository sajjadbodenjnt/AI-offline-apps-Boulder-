package com.droidforge.ai.core.project

import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.SafePathResolver
import com.droidforge.ai.core.common.SafeZipManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

class ProjectManager(
    val projectsRoot: File
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }

    init {
        if (!projectsRoot.exists()) projectsRoot.mkdirs()
    }

    fun getProjectDir(metadata: ProjectMetadata): File {
        return SafePathResolver.resolveInside(projectsRoot, metadata.directoryName)
    }

    suspend fun listProjects(): List<ProjectMetadata> = withContext(Dispatchers.IO) {
        val dirs = projectsRoot.listFiles { f -> f.isDirectory && !f.name.startsWith(".") } ?: return@withContext emptyList()
        dirs.mapNotNull { dir ->
            val metaFile = File(dir, META_FILE_NAME)
            if (metaFile.exists()) {
                try {
                    json.decodeFromString<ProjectMetadata>(metaFile.readText())
                } catch (_: Exception) {
                    null
                }
            } else null
        }.sortedByDescending { it.lastOpenedAtMs }
    }

    suspend fun createProject(
        name: String,
        packageName: String,
        template: ProjectTemplate,
        minSdk: Int = 26,
        targetSdk: Int = 34
    ): Result<ProjectMetadata> = withContext(Dispatchers.IO) {
        try {
            val cleanName = SafePathResolver.validateSingleName(name)
            if (!SafePathResolver.isValidAndroidPackageName(packageName)) {
                return@withContext Result.failure(IllegalArgumentException("Invalid Android package name: $packageName"))
            }

            val id = UUID.randomUUID().toString()
            val dirName = "${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${id.take(6)}"
            val projectDir = SafePathResolver.resolveInside(projectsRoot, dirName)
            if (!projectDir.mkdirs()) {
                return@withContext Result.failure(IllegalStateException("Unable to create project directory"))
            }

            val files = ProjectTemplates.generateFiles(cleanName, packageName, template, minSdk, targetSdk)
            for ((relPath, content) in files) {
                val target = SafePathResolver.resolveInside(projectDir, relPath)
                target.parentFile?.mkdirs()
                target.writeText(content, Charsets.UTF_8)
            }

            val meta = ProjectMetadata(
                id = id,
                name = cleanName,
                packageName = packageName,
                template = template,
                minSdk = minSdk,
                targetSdk = targetSdk,
                createdAtMs = System.currentTimeMillis(),
                lastOpenedAtMs = System.currentTimeMillis(),
                directoryName = dirName
            )
            saveMetadata(projectDir, meta)
            AppLogger.info(TAG, "Created project '$cleanName' ($packageName)")
            Result.success(meta)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun touchLastOpened(meta: ProjectMetadata): ProjectMetadata = withContext(Dispatchers.IO) {
        val updated = meta.copy(lastOpenedAtMs = System.currentTimeMillis())
        saveMetadata(getProjectDir(updated), updated)
        updated
    }

    suspend fun updateMetadata(meta: ProjectMetadata): ProjectMetadata = withContext(Dispatchers.IO) {
        saveMetadata(getProjectDir(meta), meta)
        meta
    }

    suspend fun renameProject(meta: ProjectMetadata, newName: String): Result<ProjectMetadata> = withContext(Dispatchers.IO) {
        try {
            val clean = SafePathResolver.validateSingleName(newName)
            val updated = meta.copy(name = clean)
            saveMetadata(getProjectDir(meta), updated)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun duplicateProject(meta: ProjectMetadata, copyName: String): Result<ProjectMetadata> = withContext(Dispatchers.IO) {
        try {
            val clean = SafePathResolver.validateSingleName(copyName)
            val srcDir = getProjectDir(meta)
            val newId = UUID.randomUUID().toString()
            val dirName = "${clean.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${newId.take(6)}"
            val dstDir = SafePathResolver.resolveInside(projectsRoot, dirName)
            srcDir.copyRecursively(dstDir, overwrite = false)
            val updated = meta.copy(
                id = newId,
                name = clean,
                createdAtMs = System.currentTimeMillis(),
                lastOpenedAtMs = System.currentTimeMillis(),
                directoryName = dirName
            )
            saveMetadata(dstDir, updated)
            Result.success(updated)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteProject(meta: ProjectMetadata): Boolean = withContext(Dispatchers.IO) {
        getProjectDir(meta).deleteRecursively()
    }

    suspend fun listFiles(meta: ProjectMetadata): List<ProjectFileNode> = withContext(Dispatchers.IO) {
        val root = getProjectDir(meta)
        val result = mutableListOf<ProjectFileNode>()

        fun walk(dir: File, depth: Int) {
            val children = dir.listFiles()
                ?.filter { it.name != META_FILE_NAME && it.name != ".gradle" && it.name != "build" }
                ?.sortedWith(compareBy<File>({ !it.isDirectory }, { it.name.lowercase() }))
                ?: return

            for (child in children) {
                val rel = child.relativeTo(root).path.replace('\\', '/')
                result.add(
                    ProjectFileNode(
                        relativePath = rel,
                        name = child.name,
                        isDirectory = child.isDirectory,
                        sizeBytes = if (child.isFile) child.length() else 0L,
                        lastModifiedMs = child.lastModified(),
                        depth = depth
                    )
                )
                if (child.isDirectory) walk(child, depth + 1)
            }
        }
        walk(root, 0)
        result
    }

    suspend fun readFile(meta: ProjectMetadata, relativePath: String): String = withContext(Dispatchers.IO) {
        val target = SafePathResolver.resolveInside(getProjectDir(meta), relativePath)
        require(target.exists() && target.isFile) { "File not found: $relativePath" }
        target.readText(Charsets.UTF_8)
    }

    suspend fun saveFile(meta: ProjectMetadata, relativePath: String, content: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val target = SafePathResolver.resolveInside(getProjectDir(meta), relativePath)
            target.parentFile?.mkdirs()
            val tmp = File(target.parentFile, "${target.name}.df_tmp")
            tmp.writeText(content, Charsets.UTF_8)
            if (!tmp.renameTo(target)) {
                target.writeText(content, Charsets.UTF_8)
                tmp.delete()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createFileOrFolder(meta: ProjectMetadata, relativePath: String, isDirectory: Boolean): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val target = SafePathResolver.resolveInside(getProjectDir(meta), relativePath)
            if (target.exists()) return@withContext Result.failure(IllegalStateException("Target already exists: $relativePath"))
            if (isDirectory) {
                if (!target.mkdirs()) return@withContext Result.failure(IllegalStateException("Failed to create folder"))
            } else {
                target.parentFile?.mkdirs()
                target.createNewFile()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun renameOrMove(meta: ProjectMetadata, fromRelativePath: String, toRelativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val root = getProjectDir(meta)
            val src = SafePathResolver.resolveInside(root, fromRelativePath)
            val dst = SafePathResolver.resolveInside(root, toRelativePath)
            if (!src.exists()) return@withContext Result.failure(IllegalStateException("Source does not exist"))
            if (dst.exists()) return@withContext Result.failure(IllegalStateException("Destination already exists"))
            dst.parentFile?.mkdirs()
            if (!src.renameTo(dst)) return@withContext Result.failure(IllegalStateException("Rename/move failed"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun duplicateFile(meta: ProjectMetadata, relativePath: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val root = getProjectDir(meta)
            val src = SafePathResolver.resolveInside(root, relativePath)
            if (!src.isFile) return@withContext Result.failure(IllegalArgumentException("Only files can be duplicated"))
            val baseName = src.nameWithoutExtension
            val ext = src.extension.let { if (it.isEmpty()) "" else ".$it" }
            val parentRel = src.parentFile.relativeTo(root).path.replace('\\', '/')
            val newName = "${baseName}_copy$ext"
            val dstRel = if (parentRel.isEmpty() || parentRel == ".") newName else "$parentRel/$newName"
            val dst = SafePathResolver.resolveInside(root, dstRel)
            src.copyTo(dst, overwrite = false)
            Result.success(dstRel)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteFileOrFolder(meta: ProjectMetadata, relativePath: String): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val target = SafePathResolver.resolveInside(getProjectDir(meta), relativePath)
            if (!target.exists()) return@withContext Result.failure(IllegalStateException("Target not found"))
            if (!target.deleteRecursively()) return@withContext Result.failure(IllegalStateException("Delete failed"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchInProject(meta: ProjectMetadata, query: String): List<Pair<String, Int>> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        val root = getProjectDir(meta)
        val matches = mutableListOf<Pair<String, Int>>()
        listFiles(meta).filter { !it.isDirectory }.forEach { node ->
            val file = SafePathResolver.resolveInside(root, node.relativePath)
            if (file.length() < 512 * 1024) {
                file.readLines().forEachIndexed { idx, line ->
                    if (line.contains(query, ignoreCase = true)) matches.add(node.relativePath to (idx + 1))
                }
            }
        }
        matches
    }

    suspend fun importFromZip(projectName: String, zipStream: InputStream): Result<ProjectMetadata> = withContext(Dispatchers.IO) {
        val stagingDir = File(projectsRoot, ".import_stage_${UUID.randomUUID().toString().take(8)}")
        try {
            val cleanName = SafePathResolver.validateSingleName(projectName)
            SafeZipManager.extractSafely(zipStream, stagingDir)
            val children = stagingDir.listFiles() ?: emptyArray()
            val effectiveRoot = if (children.size == 1 && children[0].isDirectory) children[0] else stagingDir

            val id = UUID.randomUUID().toString()
            val dirName = "${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_')}_${id.take(6)}"
            val finalDir = SafePathResolver.resolveInside(projectsRoot, dirName)
            effectiveRoot.copyRecursively(finalDir, overwrite = false)

            val inferredPackage = inferPackageName(finalDir) ?: "com.droidforge.imported"
            val meta = ProjectMetadata(
                id = id,
                name = cleanName,
                packageName = inferredPackage,
                directoryName = dirName
            )
            saveMetadata(finalDir, meta)
            Result.success(meta)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            stagingDir.deleteRecursively()
        }
    }

    suspend fun exportToZip(meta: ProjectMetadata, outputStream: OutputStream): Result<Int> = withContext(Dispatchers.IO) {
        try {
            Result.success(SafeZipManager.createZipFromDirectory(getProjectDir(meta), outputStream))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun runStaticChecks(meta: ProjectMetadata): List<ProjectDiagnostic> = withContext(Dispatchers.IO) {
        val root = getProjectDir(meta)
        val diagnostics = mutableListOf<ProjectDiagnostic>()

        if (!SafePathResolver.isValidAndroidPackageName(meta.packageName)) {
            diagnostics.add(ProjectDiagnostic(DiagnosticSeverity.ERROR, "app/build.gradle.kts", 1, "Invalid package name '${meta.packageName}'"))
        }
        if (!File(root, "settings.gradle.kts").exists() && !File(root, "settings.gradle").exists()) {
            diagnostics.add(ProjectDiagnostic(DiagnosticSeverity.ERROR, "settings.gradle.kts", 1, "Missing settings.gradle(.kts)"))
        }
        if (!File(root, "app/build.gradle.kts").exists() && !File(root, "app/build.gradle").exists()) {
            diagnostics.add(ProjectDiagnostic(DiagnosticSeverity.ERROR, "app/build.gradle.kts", 1, "Missing app/build.gradle(.kts)"))
        }
        if (!File(root, "app/src/main/AndroidManifest.xml").exists()) {
            diagnostics.add(ProjectDiagnostic(DiagnosticSeverity.ERROR, "app/src/main/AndroidManifest.xml", 1, "Missing AndroidManifest.xml"))
        }

        listFiles(meta).filter { !it.isDirectory && (it.name.endsWith(".kt") || it.name.endsWith(".java")) }.forEach { node ->
            val text = SafePathResolver.resolveInside(root, node.relativePath).readText()
            val opens = text.count { it == '{' }
            val closes = text.count { it == '}' }
            if (opens != closes) {
                diagnostics.add(ProjectDiagnostic(DiagnosticSeverity.WARNING, node.relativePath, 1, "Unbalanced braces ($opens '{' vs $closes '}')"))
            }
        }
        diagnostics
    }

    private fun inferPackageName(root: File): String? {
        val buildFile = File(root, "app/build.gradle.kts").takeIf { it.exists() }
            ?: File(root, "app/build.gradle").takeIf { it.exists() }
            ?: return null
        val match = Regex("""applicationId\s*=?\s*["']([^"']+)["']""").find(buildFile.readText())
        return match?.groupValues?.get(1)
    }

    private fun saveMetadata(dir: File, meta: ProjectMetadata) {
        File(dir, META_FILE_NAME).writeText(json.encodeToString(meta), Charsets.UTF_8)
    }

    companion object {
        private const val TAG = "ProjectManager"
        const val META_FILE_NAME = ".droidforge-project.json"
    }
}
