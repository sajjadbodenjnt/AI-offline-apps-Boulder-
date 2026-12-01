package com.droidforge.ai.core.model

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import com.droidforge.ai.core.common.DeviceCapabilities
import java.io.File

class ModelDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val modelId = inputData.getString(KEY_MODEL_ID) ?: return Result.failure()
        val spec = ModelCatalog.findById(modelId) ?: return Result.failure()

        ensureChannel()
        setForeground(createForegroundInfo(spec.displayName, 0))

        val modelsDir = File(applicationContext.filesDir, "models").apply { mkdirs() }
        val manager = ResumableDownloadManager(
            modelsDir = modelsDir,
            storageCheck = { needed -> DeviceCapabilities.hasEnoughStorage(modelsDir, needed) }
        )

        val result = manager.downloadAndVerify(spec)
        return if (result.isSuccess) Result.success() else Result.retry()
    }

    private fun ensureChannel() {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "AI Model Downloads", NotificationManager.IMPORTANCE_LOW)
            )
        }
    }

    private fun createForegroundInfo(modelName: String, progressPercent: Int): ForegroundInfo {
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setContentTitle("Downloading $modelName")
            .setContentText("Offline AI GGUF model ($progressPercent%)")
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setOngoing(true)
            .setProgress(100, progressPercent, progressPercent == 0)
            .build()

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            ForegroundInfo(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        const val KEY_MODEL_ID = "model_id"
        private const val CHANNEL_ID = "droidforge_model_downloads"
        private const val NOTIFICATION_ID = 4102
    }
}
