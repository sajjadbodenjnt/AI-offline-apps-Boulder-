package com.droidforge.ai.core.ai

interface NativeTokenCallback {
    fun onToken(piece: String)
}

internal object LlamaNativeBridge {
    init {
        System.loadLibrary("llama_jni")
    }

    external fun nativeLoadModel(
        modelPath: String,
        contextLength: Int,
        threads: Int,
        batchSize: Int
    ): Long

    external fun nativeUnloadModel(handle: Long)
    external fun nativeStopGeneration()
    external fun nativeGetModelDescription(handle: Long): String
    external fun nativeGenerateStream(
        handle: Long,
        prompt: String,
        maxTokens: Int,
        temperature: Float,
        topP: Float,
        topK: Int,
        repeatPenalty: Float,
        callback: NativeTokenCallback
    ): Int
}
