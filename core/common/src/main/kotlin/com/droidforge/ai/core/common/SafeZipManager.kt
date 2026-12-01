package com.droidforge.ai.core.common

import kotlinx.coroutines.ensureActive
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlin.coroutines.coroutineContext

object SafeZipManager {

    data class Limits(
        val maxEntries: Int = 25_000,
        val maxTotalUncompressedBytes: Long = 2L * 1024L * 1024L * 1024L,
        val maxSingleEntryBytes: Long = 512L * 1024L * 1024L
    )

    data class ExtractSummary(
        val fileCount: Int,
        val directoryCount: Int,
        val totalBytesWritten: Long
    )

    class ZipSecurityException(message: String) : SecurityException(message)

    suspend fun extractSafely(
        zipInputStream: InputStream,
        destinationDir: File,
        limits: Limits = Limits(),
        onEntryExtracted: ((entryName: String, count: Int) -> Unit)? = null
    ): ExtractSummary {
        if (!destinationDir.exists() && !destinationDir.mkdirs()) {
            throw IllegalStateException("Failed to create destination directory: ${destinationDir.absolutePath}")
        }

        var entryCount = 0
        var dirCount = 0
        var fileCount = 0
        var totalWritten = 0L
        val buffer = ByteArray(64 * 1024)

        ZipInputStream(BufferedInputStream(zipInputStream)).use { zis ->
            while (true) {
                coroutineContext.ensureActive()
                val entry = zis.nextEntry ?: break
                entryCount++
                if (entryCount > limits.maxEntries) {
                    throw ZipSecurityException("ZIP archive exceeds maximum entry limit (${limits.maxEntries})")
                }

                val entryName = entry.name.replace('\\', '/').trimStart('/')
                if (entryName.isEmpty() || entryName == ".") {
                    zis.closeEntry()
                    continue
                }

                val targetFile = try {
                    SafePathResolver.resolveInside(destinationDir, entryName)
                } catch (e: SafePathResolver.PathEscapeException) {
                    throw ZipSecurityException("Blocked unsafe ZIP entry '${entry.name}': ${e.message}")
                }

                if (entry.isDirectory) {
                    if (!targetFile.exists() && !targetFile.mkdirs()) {
                        throw IllegalStateException("Failed to create directory: ${targetFile.absolutePath}")
                    }
                    dirCount++
                } else {
                    targetFile.parentFile?.let { parent ->
                        if (!parent.exists() && !parent.mkdirs()) {
                            throw IllegalStateException("Failed to create parent dir: ${parent.absolutePath}")
                        }
                    }

                    var entryWritten = 0L
                    FileOutputStream(targetFile).use { fos ->
                        BufferedOutputStream(fos).use { bos ->
                            while (true) {
                                coroutineContext.ensureActive()
                                val read = zis.read(buffer)
                                if (read <= 0) break
                                entryWritten += read
                                totalWritten += read
                                if (entryWritten > limits.maxSingleEntryBytes) {
                                    throw ZipSecurityException("Entry '${entry.name}' exceeds single-entry limit")
                                }
                                if (totalWritten > limits.maxTotalUncompressedBytes) {
                                    throw ZipSecurityException("Archive exceeds total uncompressed size limit")
                                }
                                bos.write(buffer, 0, read)
                            }
                        }
                    }
                    fileCount++
                }
                onEntryExtracted?.invoke(entryName, entryCount)
                zis.closeEntry()
            }
        }

        return ExtractSummary(fileCount, dirCount, totalWritten)
    }

    suspend fun createZipFromDirectory(
        sourceDir: File,
        outputStream: OutputStream,
        excludeDirectories: Set<String> = setOf(".git", "build", ".gradle")
    ): Int {
        require(sourceDir.exists() && sourceDir.isDirectory) {
            "Source directory does not exist: ${sourceDir.absolutePath}"
        }
        val canonicalRoot = sourceDir.canonicalFile
        var archivedFiles = 0
        val buffer = ByteArray(64 * 1024)

        ZipOutputStream(BufferedOutputStream(outputStream)).use { zos ->
            fun walk(current: File) {
                val children = current.listFiles()?.sortedBy { it.name } ?: return
                for (child in children) {
                    if (child.isDirectory && child.name in excludeDirectories) continue
                    val relative = child.canonicalFile.relativeTo(canonicalRoot).path.replace('\\', '/')
                    if (child.isDirectory) {
                        zos.putNextEntry(ZipEntry("$relative/"))
                        zos.closeEntry()
                        walk(child)
                    } else {
                        zos.putNextEntry(ZipEntry(relative).apply { time = child.lastModified() })
                        FileInputStream(child).use { fis ->
                            while (true) {
                                val read = fis.read(buffer)
                                if (read <= 0) break
                                zos.write(buffer, 0, read)
                            }
                        }
                        zos.closeEntry()
                        archivedFiles++
                    }
                }
            }
            walk(canonicalRoot)
        }
        return archivedFiles
    }
}
