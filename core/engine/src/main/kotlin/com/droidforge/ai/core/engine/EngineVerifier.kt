package com.droidforge.ai.core.engine

import android.content.Context
import com.droidforge.ai.core.common.AppLogger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

class EngineVerifier(
    private val context: Context? = null,
    private val engineRoot: File
) {
    suspend fun verify(): EngineHealthReport = withContext(Dispatchers.IO) {
        val diagnostics = mutableListOf<String>()

        if (!engineRoot.exists()) {
            diagnostics.add("Engine directory not found at ${engineRoot.absolutePath}. Install a signed Engine Package.")
            return@withContext EngineHealthReport(
                overallStatus = EngineOverallStatus.NOT_INSTALLED,
                installedSdkVersion = null,
                installedJdkVersion = null,
                installedGradleVersion = null,
                installedBuildToolsVersion = null,
                aapt2Executable = false,
                d8Available = false,
                apksignerAvailable = true,
                zipalignAvailable = false,
                offlineCacheReady = false,
                offlineCacheArtifactCount = 0,
                execveSupported = false,
                bionicLinkerVerified = false,
                diagnosticMessages = diagnostics
            )
        }

        val platformsDir = File(engineRoot, "sdk/platforms")
        val platformDir = platformsDir.listFiles()?.firstOrNull { it.isDirectory && File(it, "android.jar").isFile }
        val sdkVersion = platformDir?.name
        val androidJarValid = platformDir?.let { isValidJar(File(it, "android.jar")) } ?: false
        if (!androidJarValid) diagnostics.add("Missing or invalid Android SDK platform android.jar under sdk/platforms/")

        val buildToolsBase = File(engineRoot, "sdk/build-tools")
        val btDir = buildToolsBase.listFiles()?.firstOrNull { it.isDirectory }
        val btVersion = btDir?.name

        val nativeLibDir = context?.applicationInfo?.nativeLibraryDir?.let { File(it) }
        val aapt2Candidate = listOfNotNull(
            nativeLibDir?.let { File(it, "libaapt2.so") },
            btDir?.let { File(it, "aapt2") }
        ).firstOrNull { it.exists() }

        val zipalignCandidate = listOfNotNull(
            nativeLibDir?.let { File(it, "libzipalign.so") },
            btDir?.let { File(it, "zipalign") }
        ).firstOrNull { it.exists() }

        val d8Jar = btDir?.let { File(it, "lib/d8.jar") }?.takeIf { it.exists() && isValidJar(it) }

        val javaBin = File(engineRoot, "jdk/bin/java")
        var jdkVersion: String? = null
        var execveSupported = false
        var bionicVerified = false
        var selinuxBlocked = false

        if (javaBin.exists()) {
            javaBin.setExecutable(true, true)
            val elf = ElfHeaderInspector.inspect(javaBin)
            if (elf.isGlibcDesktopBinary) {
                diagnostics.add("Incompatible JDK binary: interpreter '${elf.interpreter}' is desktop glibc/musl, not Android Bionic (/system/bin/linker64).")
            } else if (!elf.isValidElf64) {
                diagnostics.add("JDK java binary is not a valid ELF64 executable.")
            } else {
                bionicVerified = elf.isAndroidBionic
                val probe = runProbe(listOf(javaBin.absolutePath, "-version"), mapOf(
                    "JAVA_HOME" to File(engineRoot, "jdk").absolutePath,
                    "LD_LIBRARY_PATH" to "${File(engineRoot, "jdk/lib").absolutePath}:${File(engineRoot, "jdk/lib/server").absolutePath}"
                ))
                if (probe.exitCode == 0) {
                    execveSupported = true
                    jdkVersion = probe.output.lines().firstOrNull { it.contains("version") }?.trim() ?: "JDK 17 (verified)"
                } else {
                    if (probe.output.contains("Permission denied", ignoreCase = true) || probe.output.contains("error=13")) {
                        selinuxBlocked = true
                        diagnostics.add("SELinux W^X policy blocked executing ${javaBin.name} from app data directory (targetSdk >= 29).")
                    } else {
                        diagnostics.add("JDK execution probe failed (exit=${probe.exitCode}): ${probe.output.take(240)}")
                    }
                }
            }
        } else {
            diagnostics.add("Missing Android-Bionic JDK binary at jdk/bin/java")
        }

        var zipalignExec = false
        if (zipalignCandidate != null) {
            zipalignCandidate.setExecutable(true, true)
            val elf = ElfHeaderInspector.inspect(zipalignCandidate)
            if (elf.isGlibcDesktopBinary) {
                diagnostics.add("Incompatible zipalign binary (" + elf.interpreter + "); Android Bionic ARM64 binary required.")
            } else {
                val probe = runProbe(listOf(zipalignCandidate.absolutePath, "-h"))
                zipalignExec = probe.exitCode == 0
                if (!zipalignExec) {
                    if (probe.output.contains("Permission denied", ignoreCase = true) ||
                        probe.output.contains("error=13", ignoreCase = true)) {
                        selinuxBlocked = true
                    }
                    diagnostics.add("zipalign execution probe failed: " + probe.output.take(160))
                }
            }
        } else {
            diagnostics.add("Missing zipalign executable in nativeLibraryDir or sdk/build-tools")
        }

        var aapt2Exec = false
        if (aapt2Candidate != null) {
            aapt2Candidate.setExecutable(true, true)
            val elf = ElfHeaderInspector.inspect(aapt2Candidate)
            if (elf.isGlibcDesktopBinary) {
                diagnostics.add("Incompatible AAPT2 binary (${elf.interpreter}); Android Bionic ARM64 binary required.")
            } else {
                val probe = runProbe(listOf(aapt2Candidate.absolutePath, "version"))
                if (probe.exitCode == 0) {
                    aapt2Exec = true
                } else {
                    if (probe.output.contains("Permission denied", ignoreCase = true) || probe.output.contains("error=13")) {
                        selinuxBlocked = true
                    }
                    diagnostics.add("AAPT2 probe failed: ${probe.output.take(180)}")
                }
            }
        } else {
            diagnostics.add("Missing AAPT2 executable in nativeLibraryDir or sdk/build-tools")
        }

        val gradleBin = File(engineRoot, "gradle/bin/gradle")
        val gradleVersion = File(engineRoot, "gradle/lib")
            .listFiles()
            ?.firstOrNull { it.name.startsWith("gradle-launcher-") && it.name.endsWith(".jar") }
            ?.name
            ?.removePrefix("gradle-launcher-")
            ?.removeSuffix(".jar")

        var gradleExecutableVerified = false
        if (!gradleBin.isFile || gradleVersion == null) {
            diagnostics.add("Missing Gradle distribution under gradle/")
        } else if (jdkVersion != null) {
            gradleBin.setExecutable(true, true)
            val gradleProbe = runProbe(
                listOf(gradleBin.absolutePath, "--version"),
                mapOf(
                    "JAVA_HOME" to File(engineRoot, "jdk").absolutePath,
                    "ANDROID_HOME" to File(engineRoot, "sdk").absolutePath,
                    "ANDROID_SDK_ROOT" to File(engineRoot, "sdk").absolutePath,
                    "GRADLE_USER_HOME" to File(engineRoot, "gradle_home").absolutePath,
                    "LD_LIBRARY_PATH" to "${File(engineRoot, "jdk/lib").absolutePath}:${File(engineRoot, "jdk/lib/server").absolutePath}"
                )
            )
            gradleExecutableVerified = gradleProbe.exitCode == 0 &&
                gradleProbe.output.contains(gradleVersion)
            if (!gradleExecutableVerified) {
                if (gradleProbe.output.contains("Permission denied", ignoreCase = true) ||
                    gradleProbe.output.contains("error=13", ignoreCase = true)) {
                    selinuxBlocked = true
                    diagnostics.add("SELinux blocked executing the Gradle launcher from app storage.")
                } else {
                    diagnostics.add("Gradle launcher probe failed: ${gradleProbe.output.take(200)}")
                }
            }
        }

        val m2Dir = File(engineRoot, "m2")
        val m2Artifacts = if (m2Dir.exists()) {
            m2Dir.walkTopDown().count { it.isFile && (it.name.endsWith(".jar") || it.name.endsWith(".aar")) }
        } else 0
        if (m2Artifacts == 0) {
            diagnostics.add("Offline Maven repository (m2/) is empty; Gradle --offline builds require cached dependencies.")
        }

        // A non-empty Maven cache alone is not sufficient: Android Gradle Plugin
        // packaging also needs D8 and zipalign. Never advertise a partial toolchain
        // as VERIFIED, otherwise the Build screen can promise an offline build that
        // cannot complete.
        val buildToolsComplete = btDir != null &&
            d8Jar != null &&
            zipalignCandidate != null

        if (d8Jar == null) {
            diagnostics.add("Missing or invalid D8 tool: sdk/build-tools/<version>/lib/d8.jar")
        }
        if (zipalignCandidate == null) {
            diagnostics.add("Missing zipalign tool in nativeLibraryDir or sdk/build-tools")
        }

        val overall = when {
            selinuxBlocked -> EngineOverallStatus.SELINUX_EXEC_BLOCKED
            androidJarValid &&
                jdkVersion != null &&
                gradleVersion != null &&
                gradleExecutableVerified &&
                aapt2Exec &&
                zipalignExec &&
                buildToolsComplete &&
                m2Artifacts > 0 -> EngineOverallStatus.VERIFIED
            else -> EngineOverallStatus.PARTIAL_OR_BROKEN
        }

        if (overall == EngineOverallStatus.VERIFIED) {
            AppLogger.info(TAG, "Offline Build Engine verified: JDK=$jdkVersion, Gradle=$gradleVersion, SDK=$sdkVersion, M2=$m2Artifacts artifacts")
        } else {
            AppLogger.warn(TAG, "Offline Build Engine status=${overall.name}: ${diagnostics.joinToString("; ")}")
        }

        EngineHealthReport(
            overallStatus = overall,
            installedSdkVersion = sdkVersion,
            installedJdkVersion = jdkVersion,
            installedGradleVersion = gradleVersion,
            installedBuildToolsVersion = btVersion,
            aapt2Executable = aapt2Exec,
            d8Available = d8Jar != null,
            apksignerAvailable = true,
            zipalignAvailable = zipalignExec,
            offlineCacheReady = m2Artifacts > 0,
            offlineCacheArtifactCount = m2Artifacts,
            execveSupported = execveSupported,
            bionicLinkerVerified = bionicVerified,
            diagnosticMessages = diagnostics
        )
    }

    private fun isValidJar(file: File): Boolean = try { ZipFile(file).use { it.size() > 0 } } catch (_: Exception) { false }

    private data class ProbeResult(val exitCode: Int, val output: String)

    private fun runProbe(command: List<String>, extraEnv: Map<String, String> = emptyMap()): ProbeResult {
        return try {
            val pb = ProcessBuilder(command).redirectErrorStream(true)
            pb.environment().putAll(extraEnv)
            val proc = pb.start()
            val finished = proc.waitFor(8, TimeUnit.SECONDS)
            val out = proc.inputStream.bufferedReader().readText()
            if (!finished) {
                proc.destroyForcibly()
                ProbeResult(-1, "Timed out waiting for ${command.first()}")
            } else {
                ProbeResult(proc.exitValue(), out)
            }
        } catch (e: Exception) {
            ProbeResult(-1, "${e.javaClass.simpleName}: ${e.message}")
        }
    }

    companion object {
        private const val TAG = "EngineVerifier"
    }
}
