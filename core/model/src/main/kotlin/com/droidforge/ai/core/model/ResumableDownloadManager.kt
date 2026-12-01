package com.droidforge.ai.core.model

import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.ChecksumVerifier
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.coroutineContext

enum class DownloadPhase {
    IDLE,
    CHECKING_STORAGE,
    DOWNLOADING,
    PAUSED,
    VERIFYING_SHA256,
    INSTALLED,
    FAILED
}

data class ModelDownloadProgress(
    val modelId: String,
    val phase: DownloadPhase = DownloadPhase.IDLE,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val bytesPerSecond: Long = 0L,
    val etaSeconds: Long = -1L,
    val sha256Verified: Boolean = false,
    val errorMessage: String? = null
) {
    val progressFraction: Float
        get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f

    val progressPercent: Int
        get() = (progressFraction * 100f).toInt().coerceIn(0, 100)
}

class ResumableDownloadManager(
    private val modelsDir: File,
    private val httpClient: OkHttpClient = defaultClient(),
    private val storageCheck: (requiredBytes: Long) -> Boolean = { true }
) {
    private val _progress = MutableStateFlow<Map<String, ModelDownloadProgress>>(emptyMap())
    val progress: StateFlow<Map<String, ModelDownloadProgress>> = _progress.asStateFlow()

    init {
        if (!modelsDir.exists()) modelsDir.mkdirs()
    }

    fun getFinalFile(spec: ModelSpec): File = File(modelsDir, spec.fileName)
    fun getPartFile(spec: ModelSpec): File = File(modelsDir, "${spec.fileName}.part")

    fun refreshDiskState(catalog: List<ModelSpec>) {
        val current = _progress.value.toMutableMap()
        for (spec in catalog) {
            val finalFile = getFinalFile(spec)
            val partFile = getPartFile(spec)
            val existing = current[spec.id]
            if (existing?.phase == DownloadPhase.DOWNLOADING || existing?.phase == DownloadPhase.VERIFYING_SHA256) {
                continue
            }
            current[spec.id] = when {
                finalFile.exists() && finalFile.length() == spec.expectedBytes -> ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.INSTALLED,
                    downloadedBytes = finalFile.length(),
                    totalBytes = spec.expectedBytes,
                    sha256Verified = true
                )
                partFile.exists() && partFile.length() > 0L -> ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.PAUSED,
                    downloadedBytes = partFile.length(),
                    totalBytes = spec.expectedBytes
                )
                else -> ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.IDLE,
                    downloadedBytes = 0L,
                    totalBytes = spec.expectedBytes
                )
            }
        }
        _progress.value = current
    }

    suspend fun downloadAndVerify(spec: ModelSpec): Result<File> = withContext(Dispatchers.IO) {
        val finalFile = getFinalFile(spec)
        val partFile = getPartFile(spec)

        try {
            updateState(
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.CHECKING_STORAGE,
                    downloadedBytes = partFile.takeIf { it.exists() }?.length() ?: 0L,
                    totalBytes = spec.expectedBytes
                )
            )

            if (finalFile.exists() && finalFile.length() == spec.expectedBytes) {
                val check = ChecksumVerifier.verifySha256(finalFile, spec.sha256)
                if (check.matches) {
                    updateState(
                        ModelDownloadProgress(
                            modelId = spec.id,
                            phase = DownloadPhase.INSTALLED,
                            downloadedBytes = spec.expectedBytes,
                            totalBytes = spec.expectedBytes,
                            sha256Verified = true
                        )
                    )
                    return@withContext Result.success(finalFile)
                }
            }

            var existingOffset = if (partFile.exists()) partFile.length() else 0L
            if (existingOffset > spec.expectedBytes) {
                partFile.delete()
                existingOffset = 0L
            }

            val remainingBytes = (spec.expectedBytes - existingOffset).coerceAtLeast(0L)
            if (!storageCheck(remainingBytes)) {
                val msg = "Insufficient internal storage: need ${remainingBytes / (1024 * 1024)} MB plus 256 MB safety margin."
                updateState(
                    ModelDownloadProgress(
                        modelId = spec.id,
                        phase = DownloadPhase.FAILED,
                        downloadedBytes = existingOffset,
                        totalBytes = spec.expectedBytes,
                        errorMessage = msg
                    )
                )
                return@withContext Result.failure(IOException(msg))
            }

            if (existingOffset < spec.expectedBytes) {
                streamWithRangeResume(spec, partFile, existingOffset)
            }

            updateState(
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.VERIFYING_SHA256,
                    downloadedBytes = partFile.length(),
                    totalBytes = spec.expectedBytes
                )
            )
            AppLogger.info(TAG, "Verifying SHA-256 for ${spec.fileName}...")
            val verification = ChecksumVerifier.verifySha256(partFile, spec.sha256)
            if (!verification.matches) {
                partFile.delete()
                val err = "SHA-256 mismatch! Expected ${verification.expectedSha256.take(12)}..., got ${verification.actualSha256.take(12)}..."
                AppLogger.error(TAG, err)
                updateState(
                    ModelDownloadProgress(
                        modelId = spec.id,
                        phase = DownloadPhase.FAILED,
                        downloadedBytes = 0L,
                        totalBytes = spec.expectedBytes,
                        errorMessage = err
                    )
                )
                return@withContext Result.failure(SecurityException(err))
            }

            val backupFile = File(modelsDir, "${spec.fileName}.bak")
            if (finalFile.exists()) {
                backupFile.delete()
                if (!finalFile.renameTo(backupFile)) {
                    throw IOException("Failed to stage backup of existing model file")
                }
            }
            if (!partFile.renameTo(finalFile)) {
                if (backupFile.exists()) backupFile.renameTo(finalFile)
                throw IOException("Atomic rename from .part to ${finalFile.name} failed")
            }
            backupFile.delete()

            AppLogger.info(TAG, "Installed & verified ${spec.fileName} (${finalFile.length()} bytes)")
            updateState(
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.INSTALLED,
                    downloadedBytes = finalFile.length(),
                    totalBytes = spec.expectedBytes,
                    sha256Verified = true
                )
            )
            Result.success(finalFile)
        } catch (ce: CancellationException) {
            val pausedBytes = if (partFile.exists()) partFile.length() else 0L
            updateState(
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.PAUSED,
                    downloadedBytes = pausedBytes,
                    totalBytes = spec.expectedBytes
                )
            )
            throw ce
        } catch (e: Exception) {
            AppLogger.error(TAG, "Download failed for ${spec.id}: ${e.message}")
            val currentBytes = if (partFile.exists()) partFile.length() else 0L
            updateState(
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.FAILED,
                    downloadedBytes = currentBytes,
                    totalBytes = spec.expectedBytes,
                    errorMessage = e.message ?: "Unknown download error"
                )
            )
            Result.failure(e)
        }
    }

    private suspend fun streamWithRangeResume(spec: ModelSpec, partFile: File, initialOffset: Long) {
        var offset = initialOffset
        val requestBuilder = Request.Builder()
            .url(spec.downloadUrl)
            .header("User-Agent", "DroidForgeAI/1.0")
        if (offset > 0L) {
            requestBuilder.header("Range", "bytes=$offset-")
        }

        httpClient.newCall(requestBuilder.build()).execute().use { response ->
            val code = response.code
            if (code == 416) {
                partFile.delete()
                streamWithRangeResume(spec, partFile, 0L)
                return
            }

            if (code !in 200..299) {
                throw IOException("HTTP error $code: ${response.message}")
            }

            val appendMode = (code == 206 && offset > 0L)
            if (!appendMode) {
                offset = 0L
            }

            val body = response.body ?: throw IOException("Empty HTTP response body")
            val contentLength = body.contentLength()
            val expectedTotal = when {
                appendMode && contentLength > 0L -> offset + contentLength
                !appendMode && contentLength > 0L -> contentLength
                else -> spec.expectedBytes
            }

            val buffer = ByteArray(128 * 1024)
            var downloaded = offset
            var lastTickNs = System.nanoTime()
            var bytesSinceTick = 0L
            var emaSpeed = 0L

            body.byteStream().use { input ->
                FileOutputStream(partFile, appendMode).use { output ->
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceTick += read

                        val nowNs = System.nanoTime()
                        val elapsedNs = nowNs - lastTickNs
                        if (elapsedNs >= 250_000_000L) {
                            val instantBps = (bytesSinceTick * 1_000_000_000L) / elapsedNs
                            emaSpeed = if (emaSpeed == 0L) instantBps else ((emaSpeed * 7 + instantBps * 3) / 10)
                            val remaining = (expectedTotal - downloaded).coerceAtLeast(0L)
                            val eta = if (emaSpeed > 0L) remaining / emaSpeed else -1L

                            updateState(
                                ModelDownloadProgress(
                                    modelId = spec.id,
                                    phase = DownloadPhase.DOWNLOADING,
                                    downloadedBytes = downloaded,
                                    totalBytes = expectedTotal,
                                    bytesPerSecond = emaSpeed,
                                    etaSeconds = eta
                                )
                            )
                            lastTickNs = nowNs
                            bytesSinceTick = 0L
                        }
                    }
                    output.flush()
                    output.fd.sync()
                }
            }
        }
    }

    fun cancelAndDeletePartial(spec: ModelSpec) {
        getPartFile(spec).delete()
        val finalFile = getFinalFile(spec)
        updateState(
            if (finalFile.exists() && finalFile.length() == spec.expectedBytes) {
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.INSTALLED,
                    downloadedBytes = finalFile.length(),
                    totalBytes = spec.expectedBytes,
                    sha256Verified = true
                )
            } else {
                ModelDownloadProgress(
                    modelId = spec.id,
                    phase = DownloadPhase.IDLE,
                    downloadedBytes = 0L,
                    totalBytes = spec.expectedBytes
                )
            }
        )
    }

    fun deleteInstalledModel(spec: ModelSpec): Boolean {
        getPartFile(spec).delete()
        val deleted = getFinalFile(spec).delete()
        updateState(
            ModelDownloadProgress(
                modelId = spec.id,
                phase = DownloadPhase.IDLE,
                downloadedBytes = 0L,
                totalBytes = spec.expectedBytes
            )
        )
        return deleted
    }

    private fun updateState(state: ModelDownloadProgress) {
        val mutable = _progress.value.toMutableMap()
        mutable[state.modelId] = state
        _progress.value = mutable
    }

    companion object {
        private const val TAG = "ResumableDownloader"

        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }
}
