package com.droidforge.ai.core.engine

import android.content.Context
import com.android.apksig.ApkSigner
import com.android.apksig.ApkVerifier
import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.ChecksumVerifier
import com.droidforge.ai.core.common.DeviceCapabilities
import com.droidforge.ai.core.project.DiagnosticSeverity
import com.droidforge.ai.core.project.ProjectManager
import com.droidforge.ai.core.project.ProjectMetadata
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.PrivateKey
import java.security.cert.X509Certificate
import java.util.UUID
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

class OfflineBuildEngine(
    private val context: Context?,
    private val engineRoot: File,
    private val outputsRoot: File,
    private val projectManager: ProjectManager
) {
    private val json = Json { prettyPrint = true; ignoreUnknownKeys = true }
    private val historyFile = File(outputsRoot, "build_history.json").apply { parentFile?.mkdirs() }

    @Volatile
    private var activeProcess: Process? = null

    fun buildApk(project: ProjectMetadata, request: BuildRequest): Flow<BuildProgress> = flow {
        val startedMs = System.currentTimeMillis()
        val logs = mutableListOf<String>()

        fun emitStep(stage: BuildStage, task: String, pct: Int, line: String? = null): BuildProgress {
            if (line != null) logs.add(line)
            return BuildProgress(stage, task, pct, logs.toList())
        }

        try {
            emit(emitStep(BuildStage.VALIDATING_PROJECT, "Validating project files & package configuration...", 5, "Validating ${project.name} (${project.packageName})..."))

            val projectDir = projectManager.getProjectDir(project)
            val diagnostics = projectManager.runStaticChecks(project)
            val errors = diagnostics.filter { it.severity == DiagnosticSeverity.ERROR }
            if (errors.isNotEmpty()) {
                val msg = errors.joinToString("\n") { "${it.filePath}: ${it.message}" }
                recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = msg)
                emit(BuildProgress(BuildStage.FAILED, "Validation failed", 0, logs + msg, errorSummary = msg))
                return@flow
            }

            if (context != null && !DeviceCapabilities.hasEnoughStorage(outputsRoot, 512L * 1024L * 1024L)) {
                val msg = "Insufficient storage: at least 512 MB free space required for offline build."
                recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = msg)
                emit(BuildProgress(BuildStage.FAILED, "Storage check failed", 0, logs + msg, errorSummary = msg))
                return@flow
            }

            emit(emitStep(BuildStage.CHECKING_ENGINE, "Verifying local offline build engine...", 12, "Running EngineVerifier..."))
            val health = EngineVerifier(context, engineRoot).verify()
            if (health.overallStatus != EngineOverallStatus.VERIFIED) {
                val msg = "Offline Build Engine is ${health.overallStatus.name}. ${health.diagnosticMessages.joinToString(" | ")}"
                recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = msg)
                emit(BuildProgress(BuildStage.FAILED, "Build Engine not ready", 12, logs + msg, errorSummary = msg))
                return@flow
            }

            val initScript = File(projectDir, ".droidforge-offline-init.gradle.kts")
            val m2Uri = File(engineRoot, "m2").toURI().toString()
            // Register the bundled Maven repository at settings time. Adding it to
            // allprojects.repositories breaks projects that use
            // repositoriesMode=FAIL_ON_PROJECT_REPOS and does not make plugins
            // declared in the plugins {} DSL resolvable. The settingsEvaluated hook
            // runs before root project plugin requests are resolved.
            initScript.writeText(
                """
                gradle.settingsEvaluated { settings ->
                    settings.pluginManagement.repositories.maven {
                        name = "DroidForgeOfflinePlugins"
                        url = uri("$m2Uri")
                    }
                    settings.dependencyResolutionManagement.repositories.maven {
                        name = "DroidForgeOfflineDependencies"
                        url = uri("$m2Uri")
                    }
                }
                """.trimIndent() + "\n"
            )
            File(projectDir, "local.properties").writeText("sdk.dir=${File(engineRoot, "sdk").absolutePath}\n")

            val nativeAapt2 = context?.applicationInfo?.nativeLibraryDir
                ?.let { File(it, "libaapt2.so") }
                ?.takeIf { it.exists() }
                ?: File(engineRoot, "sdk/build-tools/${health.installedBuildToolsVersion}/aapt2")

            val gradleBin = File(engineRoot, "gradle/bin/gradle")
            val gradleCmd = mutableListOf(
                gradleBin.absolutePath,
                "--no-daemon",
                "--init-script", initScript.absolutePath,
                "-Pandroid.aapt2FromMavenOverride=${nativeAapt2.absolutePath}"
            )
            if (request.offlineOnly) gradleCmd.add("--offline")
            if (request.cleanBuild) gradleCmd.add("clean")
            gradleCmd.add(":app:${request.variant.gradleTaskSuffix.replaceFirstChar { it.lowercase() }}")

            emit(emitStep(BuildStage.COMPILING_RESOURCES, "Launching Gradle offline build...", 20, "$ ${gradleCmd.joinToString(" ")}"))

            val pb = ProcessBuilder(gradleCmd).directory(projectDir).redirectErrorStream(true)
            val jdkHome = File(engineRoot, "jdk")
            pb.environment().apply {
                put("JAVA_HOME", jdkHome.absolutePath)
                put("ANDROID_HOME", File(engineRoot, "sdk").absolutePath)
                put("ANDROID_SDK_ROOT", File(engineRoot, "sdk").absolutePath)
                put("GRADLE_USER_HOME", File(engineRoot, "gradle_home").absolutePath)
                put("LD_LIBRARY_PATH", "${File(jdkHome, "lib").absolutePath}:${File(jdkHome, "lib/server").absolutePath}")
            }

            val proc = pb.start()
            activeProcess = proc
            var currentStage = BuildStage.COMPILING_RESOURCES
            var currentPct = 25

            proc.inputStream.bufferedReader().useLines { lines ->
                for (line in lines) {
                    currentCoroutineContext().ensureActive()
                    logs.add(line)
                    when {
                        line.contains("Resources") -> { currentStage = BuildStage.COMPILING_RESOURCES; currentPct = maxOf(currentPct, 40) }
                        line.contains("compileDebugKotlin") || line.contains("compileReleaseKotlin") || line.contains("compileDebugJava") -> {
                            currentStage = BuildStage.COMPILING_SOURCES; currentPct = maxOf(currentPct, 60)
                        }
                        line.contains("dexBuilder") || line.contains("mergeDex") -> {
                            currentStage = BuildStage.DEXING_BYTECODE; currentPct = maxOf(currentPct, 78)
                        }
                        line.contains("packageDebug") || line.contains("packageRelease") -> {
                            currentStage = BuildStage.PACKAGING_AND_SIGNING; currentPct = maxOf(currentPct, 90)
                        }
                    }
                    emit(BuildProgress(currentStage, line.take(80), currentPct, logs.toList()))
                }
            }

            val exitCode = proc.waitFor()
            activeProcess = null

            if (exitCode != 0) {
                val err = "Gradle exited with code $exitCode"
                recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = err)
                emit(BuildProgress(BuildStage.FAILED, err, currentPct, logs.toList(), errorSummary = err))
                return@flow
            }

            emit(emitStep(BuildStage.VERIFYING_APK, "Locating and verifying output APK...", 95, "Locating generated APK..."))

            val apkSearchDir = File(projectDir, "app/build/outputs/apk/${request.variant.outputFolderName}")
            val builtApk = apkSearchDir.walkTopDown().firstOrNull { it.isFile && it.extension == "apk" }
            if (builtApk == null || !builtApk.exists()) {
                val msg = "Gradle succeeded but no .apk artifact was found in ${apkSearchDir.absolutePath}"
                recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = msg)
                emit(BuildProgress(BuildStage.FAILED, "APK missing", 95, logs + msg, errorSummary = msg))
                return@flow
            }

            val verification = verifyApkIntegrity(builtApk)
            if (!verification.isValidZipOrManifest) {
                val msg = "Generated APK failed integrity check (missing AndroidManifest.xml or classes.dex)"
                recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = msg)
                emit(BuildProgress(BuildStage.FAILED, msg, 95, logs + msg, errorSummary = msg))
                return@flow
            }

            val projectOutputDir = File(outputsRoot, project.directoryName).apply { mkdirs() }
            val outFile = File(projectOutputDir, "${project.name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}-${request.variant.outputFolderName}.apk")
            builtApk.copyTo(outFile, overwrite = true)

            val sha256 = ChecksumVerifier.sha256(outFile)
            val artifact = ApkArtifactInfo(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                projectName = project.name,
                packageName = project.packageName,
                variant = request.variant.name,
                apkPath = outFile.absolutePath,
                fileName = outFile.name,
                sizeBytes = outFile.length(),
                sha256 = sha256,
                isSigned = verification.isSigned,
                builtAtMs = System.currentTimeMillis()
            )

            recordHistory(project, request, true, System.currentTimeMillis() - startedMs, artifact.fileName, artifact.sha256)
            AppLogger.info(TAG, "APK built: ${outFile.name} (${outFile.length()} bytes)")
            emit(
                BuildProgress(
                    stage = BuildStage.SUCCEEDED,
                    currentTask = "APK ready: ${outFile.name}",
                    progressPercent = 100,
                    logs = logs + "APK verified (signed=${verification.isSigned}, SHA-256=$sha256)",
                    artifact = artifact
                )
            )
        } catch (e: Exception) {
            activeProcess?.destroyForcibly()
            activeProcess = null
            val msg = e.message ?: "Build failed"
            recordHistory(project, request, false, System.currentTimeMillis() - startedMs, errorSummary = msg)
            emit(BuildProgress(BuildStage.FAILED, msg, 0, logs + msg, errorSummary = msg))
        }
    }.flowOn(Dispatchers.IO)

    fun cancelActiveBuild() {
        activeProcess?.let { proc ->
            proc.destroy()
            if (!proc.waitFor(2, TimeUnit.SECONDS)) proc.destroyForcibly()
        }
        activeProcess = null
    }

    data class ApkIntegrityResult(val isValidZipOrManifest: Boolean, val isSigned: Boolean)

    fun verifyApkIntegrity(apkFile: File): ApkIntegrityResult {
        if (!apkFile.exists() || !apkFile.isFile) return ApkIntegrityResult(false, false)
        val hasManifestAndDex = try {
            ZipFile(apkFile).use { zip ->
                zip.getEntry("AndroidManifest.xml") != null &&
                    (zip.getEntry("classes.dex") != null || zip.entries().asSequence().any { it.name.endsWith(".dex") })
            }
        } catch (_: Exception) { false }
        val signed = try {
            ApkVerifier.Builder(apkFile).build().verify().isVerified
        } catch (_: Exception) { false }
        return ApkIntegrityResult(hasManifestAndDex, signed)
    }

    fun signApkWithKey(unsignedApk: File, signedApk: File, privateKey: PrivateKey, certificate: X509Certificate) {
        val signerConfig = ApkSigner.SignerConfig.Builder("droidforge-debug", privateKey, listOf(certificate)).build()
        ApkSigner.Builder(listOf(signerConfig))
            .setInputApk(unsignedApk)
            .setOutputApk(signedApk)
            .setV1SigningEnabled(true)
            .setV2SigningEnabled(true)
            .setV3SigningEnabled(true)
            .build()
            .sign()
    }

    fun getBuildHistory(): List<BuildHistoryEntry> {
        if (!historyFile.exists()) return emptyList()
        return try {
            json.decodeFromString<List<BuildHistoryEntry>>(historyFile.readText()).sortedByDescending { it.timestampMs }
        } catch (_: Exception) { emptyList() }
    }

    private fun recordHistory(
        project: ProjectMetadata,
        request: BuildRequest,
        succeeded: Boolean,
        durationMs: Long,
        apkFileName: String? = null,
        apkSha256: String? = null,
        errorSummary: String? = null
    ) {
        val current = getBuildHistory().toMutableList()
        current.add(
            0,
            BuildHistoryEntry(
                id = UUID.randomUUID().toString(),
                projectId = project.id,
                projectName = project.name,
                variant = request.variant.name,
                succeeded = succeeded,
                durationMs = durationMs,
                timestampMs = System.currentTimeMillis(),
                apkFileName = apkFileName,
                apkSha256 = apkSha256,
                errorSummary = errorSummary
            )
        )
        historyFile.writeText(json.encodeToString(current.take(50)))
    }

    companion object {
        private const val TAG = "OfflineBuildEngine"
    }
}
