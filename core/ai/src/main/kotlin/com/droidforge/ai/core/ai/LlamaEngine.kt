package com.droidforge.ai.core.ai

import android.content.Context
import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.DeviceCapabilities
import com.droidforge.ai.core.model.ModelSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

enum class ModelRuntimeStatus {
    UNLOADED,
    LOADING,
    READY,
    GENERATING,
    ERROR
}

data class InferenceConfig(
    val contextLength: Int = 2048,
    val maxTokens: Int = 1024,
    val temperature: Float = 0.25f,
    val topP: Float = 0.90f,
    val topK: Int = 40,
    val repeatPenalty: Float = 1.08f,
    val threads: Int = 4,
    val batchSize: Int = 256
)

data class ModelRuntimeState(
    val status: ModelRuntimeStatus = ModelRuntimeStatus.UNLOADED,
    val loadedModelId: String? = null,
    val loadedModelName: String? = null,
    val nativeDescription: String? = null,
    val contextLength: Int = 2048,
    val threads: Int = 4,
    val errorMessage: String? = null
)

class LlamaEngine(private val context: Context) : Closeable {

    private val mutex = Mutex()

    @Volatile
    private var nativeHandle: Long = 0L

    private val _state = MutableStateFlow(ModelRuntimeState())
    val state: StateFlow<ModelRuntimeState> = _state.asStateFlow()

    suspend fun loadModel(
        spec: ModelSpec,
        modelFile: File,
        requestedContextLength: Int? = null,
        requestedThreads: Int? = null
    ): Result<Unit> = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                if (!modelFile.exists() || !modelFile.isFile) {
                    val msg = "Model file does not exist: ${modelFile.absolutePath}"
                    _state.value = ModelRuntimeState(status = ModelRuntimeStatus.ERROR, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                if (nativeHandle != 0L) {
                    LlamaNativeBridge.nativeUnloadModel(nativeHandle)
                    nativeHandle = 0L
                }

                val hw = DeviceCapabilities.inspect(context)
                val safeCtx = (requestedContextLength ?: hw.recommendedContextLength).coerceIn(512, 4096)
                val safeThreads = (requestedThreads ?: hw.recommendedThreads).coerceIn(1, hw.cpuCores)

                if (hw.lowMemory || hw.availableRamBytes < 900L * 1024L * 1024L) {
                    AppLogger.warn(TAG, "Low available RAM (${hw.availableRamGb} GB); clamping ctx=$safeCtx")
                }

                _state.value = ModelRuntimeState(
                    status = ModelRuntimeStatus.LOADING,
                    loadedModelId = spec.id,
                    loadedModelName = spec.displayName,
                    contextLength = safeCtx,
                    threads = safeThreads
                )

                val handle = LlamaNativeBridge.nativeLoadModel(
                    modelPath = modelFile.absolutePath,
                    contextLength = safeCtx,
                    threads = safeThreads,
                    batchSize = 256
                )

                if (handle == 0L) {
                    val msg = "llama.cpp failed to initialize model (check ABI arm64-v8a / available RAM)"
                    AppLogger.error(TAG, msg)
                    _state.value = ModelRuntimeState(status = ModelRuntimeStatus.ERROR, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                nativeHandle = handle
                val desc = LlamaNativeBridge.nativeGetModelDescription(handle)
                AppLogger.info(TAG, "Loaded GGUF model '${spec.displayName}' ($desc), ctx=$safeCtx, threads=$safeThreads")
                _state.value = ModelRuntimeState(
                    status = ModelRuntimeStatus.READY,
                    loadedModelId = spec.id,
                    loadedModelName = spec.displayName,
                    nativeDescription = desc,
                    contextLength = safeCtx,
                    threads = safeThreads
                )
                Result.success(Unit)
            } catch (t: Throwable) {
                AppLogger.error(TAG, "Native load failure: ${t.message}")
                _state.value = ModelRuntimeState(
                    status = ModelRuntimeStatus.ERROR,
                    errorMessage = t.message ?: "Native library load failure"
                )
                Result.failure(t)
            }
        }
    }

    fun generateStream(prompt: String, config: InferenceConfig): Flow<String> = callbackFlow {
        val handle = nativeHandle
        if (handle == 0L) {
            close(IllegalStateException("No GGUF model loaded. Load Qwen2.5 from AI Model Center first."))
            return@callbackFlow
        }

        val previous = _state.value
        _state.value = previous.copy(status = ModelRuntimeStatus.GENERATING, errorMessage = null)

        val callback = object : NativeTokenCallback {
            override fun onToken(piece: String) {
                trySend(piece)
            }
        }

        val generatedCount = LlamaNativeBridge.nativeGenerateStream(
            handle = handle,
            prompt = prompt,
            maxTokens = config.maxTokens,
            temperature = config.temperature,
            topP = config.topP,
            topK = config.topK,
            repeatPenalty = config.repeatPenalty,
            callback = callback
        )

        _state.value = previous.copy(status = ModelRuntimeStatus.READY)
        if (generatedCount < 0) {
            close(IllegalStateException("llama.cpp generation error code: $generatedCount"))
        } else {
            close()
        }

        awaitClose {
            LlamaNativeBridge.nativeStopGeneration()
        }
    }.flowOn(Dispatchers.IO)

    fun stopGeneration() {
        LlamaNativeBridge.nativeStopGeneration()
    }

    suspend fun unload() = mutex.withLock {
        withContext(Dispatchers.IO) {
            if (nativeHandle != 0L) {
                LlamaNativeBridge.nativeUnloadModel(nativeHandle)
                nativeHandle = 0L
            }
            _state.value = ModelRuntimeState(status = ModelRuntimeStatus.UNLOADED)
        }
    }

    override fun close() {
        if (nativeHandle != 0L) {
            LlamaNativeBridge.nativeUnloadModel(nativeHandle)
            nativeHandle = 0L
        }
        _state.value = ModelRuntimeState(status = ModelRuntimeStatus.UNLOADED)
    }

    companion object {
        private const val TAG = "LlamaEngine"
    }
}
