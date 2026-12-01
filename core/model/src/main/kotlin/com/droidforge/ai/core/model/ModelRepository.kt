package com.droidforge.ai.core.model

import android.content.Context
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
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

    fun startOneTapDownload(spec: ModelSpec) {
        if (activeJobs[spec.id]?.isActive == true) return
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setInputData(workDataOf(ModelDownloadWorker.KEY_MODEL_ID to spec.id))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            "model_dl_${spec.id}",
            ExistingWorkPolicy.KEEP,
            request
        )
        activeJobs[spec.id] = scope.launch {
            downloadManager.downloadAndVerify(spec)
        }
    }

    fun pauseDownload(spec: ModelSpec) {
        activeJobs.remove(spec.id)?.cancel()
        WorkManager.getInstance(context).cancelUniqueWork("model_dl_${spec.id}")
        downloadManager.refreshDiskState(listOf(spec))
    }

    fun cancelDownload(spec: ModelSpec) {
        activeJobs.remove(spec.id)?.cancel()
        WorkManager.getInstance(context).cancelUniqueWork("model_dl_${spec.id}")
        downloadManager.cancelAndDeletePartial(spec)
    }

    fun deleteModel(spec: ModelSpec): Boolean {
        activeJobs.remove(spec.id)?.cancel()
        WorkManager.getInstance(context).cancelUniqueWork("model_dl_${spec.id}")
        return downloadManager.deleteInstalledModel(spec)
    }
}
