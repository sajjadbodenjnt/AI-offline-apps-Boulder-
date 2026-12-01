package com.droidforge.ai.core.engine

import android.content.Context
import android.os.Build
import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.ChecksumVerifier
import com.droidforge.ai.core.common.DeviceCapabilities
import com.droidforge.ai.core.common.SafePathResolver
import com.droidforge.ai.core.common.SafeZipManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.util.UUID

class EnginePackageInstaller(
    private val context: Context?,
    private val filesRoot: File
) {
    private val json = Json { ignoreUnknownKeys = true }

    val activeEngineDir: File = File(filesRoot, "build-engine")

    suspend fun installFromZipStream(
        zipStream: InputStream,
        expectedPackageBytes: Long = 0L,
        onProgress: ((String) -> Unit)? = null
    ): Result<EngineHealthReport> = withContext(Dispatchers.IO) {
        if (expectedPackageBytes > 0L && !DeviceCapabilities.hasEnoughStorage(filesRoot, expectedPackageBytes * 2)) {
            return@withContext Result.failure(IllegalStateException("Insufficient storage to extract and stage Engine Package"))
        }

        val stagingDir = File(filesRoot, ".engine_staging_${UUID.randomUUID().toString().take(8)}")
        val backupDir = File(filesRoot, ".engine_backup_${UUID.randomUUID().toString().take(8)}")

        try {
            onProgress?.invoke("Extracting engine package safely to staging storage...")
            SafeZipManager.extractSafely(
                zipInputStream = zipStream,
                destinationDir = stagingDir,
                limits = SafeZipManager.Limits(maxEntries = 100_000, maxTotalUncompressedBytes = 4L * 1024L * 1024L * 1024L)
            )

            val children = stagingDir.listFiles() ?: emptyArray()
            val candidateRoot = if (children.size == 1 && children[0].isDirectory && File(children[0], MANIFEST_NAME).exists()) {
                children[0]
            } else {
                stagingDir
            }

            val manifestFile = File(candidateRoot, MANIFEST_NAME)
            if (!manifestFile.exists()) {
                return@withContext Result.failure(IllegalArgumentException("Engine package missing required $MANIFEST_NAME"))
            }

            onProgress?.invoke("Validating engine manifest and SHA-256 hashes...")
            val manifest = json.decodeFromString<EnginePackageManifest>(manifestFile.readText())
            val deviceAbis = Build.SUPPORTED_ABIS.toSet()
            if (manifest.targetAbi !in deviceAbis) {
                return@withContext Result.failure(IllegalArgumentException("Engine ABI ${manifest.targetAbi} is incompatible with this device"))
            }
            if (manifest.filesSha256.isEmpty()) {
                return@withContext Result.failure(IllegalArgumentException("Engine manifest has no SHA-256 entries"))
            }
            val requiredPaths = listOf(
                "jdk/bin/java", "gradle/bin/gradle",
                "sdk/platforms/${manifest.sdkPlatform}/android.jar",
                "sdk/build-tools/${manifest.buildToolsVersion}/lib/d8.jar"
            )
            val missingRequired = requiredPaths.filterNot { File(candidateRoot, it).isFile }
            if (missingRequired.isNotEmpty()) {
                return@withContext Result.failure(IllegalStateException("Engine package is incomplete: ${missingRequired.joinToString()}"))
            }
            for ((relPath, expectedHash) in manifest.filesSha256) {
                val target = SafePathResolver.resolveInside(candidateRoot, relPath)
                if (!target.exists() || !target.isFile) {
                    return@withContext Result.failure(IllegalStateException("Manifest entry missing from package: $relPath"))
                }
                val check = ChecksumVerifier.verifySha256(target, expectedHash)
                if (!check.matches) {
                    return@withContext Result.failure(SecurityException("SHA-256 mismatch for engine component '$relPath'"))
                }
            }

            listOf("jdk/bin", "gradle/bin", "sdk/build-tools").forEach { sub ->
                val dir = File(candidateRoot, sub)
                if (dir.exists()) {
                    dir.walkTopDown().filter { it.isFile }.forEach { it.setExecutable(true, true) }
                }
            }

            onProgress?.invoke("Verifying staged engine runtime compatibility...")
            val stagedReport = EngineVerifier(context, candidateRoot).verify()
            if (stagedReport.overallStatus != EngineOverallStatus.VERIFIED) {
                return@withContext Result.failure(
                    IllegalStateException("Staged engine failed verification: ${stagedReport.diagnosticMessages.joinToString("; ")}")
                )
            }

            onProgress?.invoke("Installing verified engine atomically...")
            if (activeEngineDir.exists()) {
                if (!activeEngineDir.renameTo(backupDir)) {
                    return@withContext Result.failure(IllegalStateException("Unable to back up existing engine"))
                }
            }
            if (!candidateRoot.renameTo(activeEngineDir)) {
                if (backupDir.exists()) backupDir.renameTo(activeEngineDir)
                return@withContext Result.failure(IllegalStateException("Atomic engine activation failed"))
            }
            // Keep the previous engine backup until the activated directory has
            // passed its own verification. Deleting it before this check made the
            // advertised rollback impossible if post-activation verification failed.
            val finalReport = EngineVerifier(context, activeEngineDir).verify()
            if (finalReport.overallStatus != EngineOverallStatus.VERIFIED) {
                activeEngineDir.deleteRecursively()
                if (backupDir.exists() && !backupDir.renameTo(activeEngineDir)) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Activated engine failed verification and rollback could not restore the previous engine. Backup preserved at ${backupDir.absolutePath}. " +
                                finalReport.diagnosticMessages.joinToString()
                        )
                    )
                }
                return@withContext Result.failure(IllegalStateException("Activated engine failed final verification: ${finalReport.diagnosticMessages.joinToString()}"))
            }
            backupDir.deleteRecursively()
            AppLogger.info(TAG, "Engine package ${manifest.packageVersion} installed; status=${finalReport.overallStatus}")
            Result.success(finalReport)
        } catch (e: Exception) {
            AppLogger.error(TAG, "Engine installation failed; previous working engine preserved: ${e.message}")
            if (!activeEngineDir.exists() && backupDir.exists()) {
                backupDir.renameTo(activeEngineDir)
            }
            Result.failure(e)
        } finally {
            stagingDir.deleteRecursively()
            // If rollback itself failed, preserve the backup for manual recovery.
            if (backupDir.exists() && activeEngineDir.exists()) backupDir.deleteRecursively()
        }
    }

    companion object {
        private const val TAG = "EngineInstaller"
        const val MANIFEST_NAME = "engine-manifest.json"
    }
}
