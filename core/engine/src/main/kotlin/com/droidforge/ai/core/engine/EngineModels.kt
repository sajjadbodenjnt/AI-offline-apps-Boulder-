package com.droidforge.ai.core.engine

import kotlinx.serialization.Serializable

enum class EngineOverallStatus {
    NOT_INSTALLED,
    INSTALLING,
    VERIFIED,
    PARTIAL_OR_BROKEN,
    SELINUX_EXEC_BLOCKED
}

data class EngineHealthReport(
    val overallStatus: EngineOverallStatus,
    val installedSdkVersion: String?,
    val installedJdkVersion: String?,
    val installedGradleVersion: String?,
    val installedBuildToolsVersion: String?,
    val aapt2Executable: Boolean,
    val d8Available: Boolean,
    val apksignerAvailable: Boolean,
    val zipalignAvailable: Boolean,
    val offlineCacheReady: Boolean,
    val offlineCacheArtifactCount: Int,
    val execveSupported: Boolean,
    val bionicLinkerVerified: Boolean,
    val diagnosticMessages: List<String>
)

@Serializable
data class EnginePackageManifest(
    val packageVersion: String,
    val targetAbi: String,
    val jdkVersion: String,
    val gradleVersion: String,
    val sdkPlatform: String,
    val buildToolsVersion: String,
    val minAppVersionCode: Int = 1,
    val filesSha256: Map<String, String>
)

enum class BuildVariant(val gradleTaskSuffix: String, val outputFolderName: String) {
    DEBUG("AssembleDebug", "debug"),
    RELEASE("AssembleRelease", "release")
}

enum class BuildStage {
    IDLE,
    VALIDATING_PROJECT,
    CHECKING_ENGINE,
    COMPILING_RESOURCES,
    COMPILING_SOURCES,
    DEXING_BYTECODE,
    PACKAGING_AND_SIGNING,
    VERIFYING_APK,
    SUCCEEDED,
    FAILED,
    CANCELLED
}

data class BuildRequest(
    val variant: BuildVariant = BuildVariant.DEBUG,
    val cleanBuild: Boolean = false,
    val offlineOnly: Boolean = true
)

data class BuildProgress(
    val stage: BuildStage = BuildStage.IDLE,
    val currentTask: String = "",
    val progressPercent: Int = 0,
    val logs: List<String> = emptyList(),
    val errorSummary: String? = null,
    val artifact: ApkArtifactInfo? = null
)

@Serializable
data class ApkArtifactInfo(
    val id: String,
    val projectId: String,
    val projectName: String,
    val packageName: String,
    val variant: String,
    val apkPath: String,
    val fileName: String,
    val sizeBytes: Long,
    val sha256: String,
    val isSigned: Boolean,
    val builtAtMs: Long
)

@Serializable
data class BuildHistoryEntry(
    val id: String,
    val projectId: String,
    val projectName: String,
    val variant: String,
    val succeeded: Boolean,
    val durationMs: Long,
    val timestampMs: Long,
    val apkFileName: String? = null,
    val apkSha256: String? = null,
    val errorSummary: String? = null
)
