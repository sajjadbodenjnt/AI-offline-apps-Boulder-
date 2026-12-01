package com.droidforge.ai.core.common

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import java.io.File

data class DeviceHardwareProfile(
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val lowMemory: Boolean,
    val availableStorageBytes: Long,
    val totalStorageBytes: Long,
    val primaryAbi: String,
    val supportedAbis: List<String>,
    val cpuCores: Int,
    val recommendedContextLength: Int,
    val recommendedThreads: Int
) {
    val totalRamGb: Double get() = totalRamBytes / (1024.0 * 1024.0 * 1024.0)
    val availableRamGb: Double get() = availableRamBytes / (1024.0 * 1024.0 * 1024.0)
    val isArm64: Boolean get() = primaryAbi == "arm64-v8a" || supportedAbis.contains("arm64-v8a")
}

object DeviceCapabilities {

    fun inspect(context: Context, storageRoot: File = context.filesDir): DeviceHardwareProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)

        if (!storageRoot.exists()) storageRoot.mkdirs()
        val statFs = StatFs(storageRoot.absolutePath)
        val availStorage = statFs.availableBytes
        val totalStorage = statFs.totalBytes

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        val recommendedThreads = (cores / 2).coerceIn(2, 6)

        val totalRamGb = memInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val recommendedCtx = when {
            totalRamGb >= 10.0 -> 4096
            totalRamGb >= 7.0 -> 2048
            totalRamGb >= 5.0 -> 1536
            else -> 1024
        }

        val abis = Build.SUPPORTED_ABIS.toList()
        return DeviceHardwareProfile(
            totalRamBytes = memInfo.totalMem,
            availableRamBytes = memInfo.availMem,
            lowMemory = memInfo.lowMemory,
            availableStorageBytes = availStorage,
            totalStorageBytes = totalStorage,
            primaryAbi = abis.firstOrNull() ?: "unknown",
            supportedAbis = abis,
            cpuCores = cores,
            recommendedContextLength = recommendedCtx,
            recommendedThreads = recommendedThreads
        )
    }

    fun hasEnoughStorage(directory: File, requiredBytes: Long, safetyMarginBytes: Long = 256L * 1024L * 1024L): Boolean {
        if (!directory.exists()) directory.mkdirs()
        val statFs = StatFs(directory.absolutePath)
        return statFs.availableBytes >= (requiredBytes + safetyMarginBytes)
    }
}
