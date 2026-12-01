package com.droidforge.ai.core.model

import android.content.Context
import com.droidforge.ai.core.common.DeviceCapabilities
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.File

class ModelRepository(
    private val context: Context
) {
    val modelsDir: File = File(context.filesDir, "models").apply { mkdirs() }

    val downloadManager = ResumableDownloadManager(
        modelsDir = modelsDir,
        storageCheck = { neededBytes ->
            DeviceCapabilities.hasEnoughStorage(modelsDir, neededBytes)
        }
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = mutableMapOf<String, Job>()

    val downloadStates: StateFlow<Map<String, ModelDownloadProgress>> = downloadManager.progress

    init {
        downloadManager.refreshDiskState(ModelCatalog.ALL_MODELS)
    }

    fun getModels(): List<ModelSpec> = ModelCatalog.ALL_MODELS

    fun getInstalledModelFile(spec: ModelSpec): File? {
        val f = downloadManager.getFinalFile(spec)
        return if (f.exists() && f.length() == spec.expectedBytes) f else null
    }

    /**
     * A single downloader owns the .part file. Do not enqueue a WorkManager
     * worker and launch a second coroutine against the same destination: that
     * races two HTTP streams and can corrupt/overwrite a multi-GB GGUF file.
     * The partial file is retained on cancellation and resumed on next start.
     */
    @Synchronized
    fun startOneTapDownload(spec: ModelSpec) {
        if (activeJobs[spec.id]?.isActive == true) return
        activeJobs[spec.id] = scope.launch {
            try {
                downloadManager.downloadAndVerify(spec)
            } finally {
                synchronized(this@ModelRepository) {
                    activeJobs.remove(spec.id)
                }
            }
        }
    }

    @Synchronized
    fun pauseDownload(spec: ModelSpec) {
        activeJobs.remove(spec.id)?.cancel()
        downloadManager.refreshDiskState(listOf(spec))
    }

    @Synchronized
    fun cancelDownload(spec: ModelSpec) {
        activeJobs.remove(spec.id)?.cancel()
        scope.launch { downloadManager.cancelAndDeletePartial(spec) }
    }

    @Synchronized
    fun deleteModel(spec: ModelSpec): Boolean {
        activeJobs.remove(spec.id)?.cancel()
        return downloadManager.deleteInstalledModel(spec)
    }
}
