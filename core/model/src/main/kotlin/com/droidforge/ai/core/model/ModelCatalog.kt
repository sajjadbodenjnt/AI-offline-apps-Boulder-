package com.droidforge.ai.core.model

import kotlinx.serialization.Serializable

@Serializable
data class ModelSpec(
    val id: String,
    val displayName: String,
    val quantization: String,
    val parameterCount: String,
    val fileName: String,
    val downloadUrl: String,
    val sourceRepo: String,
    val expectedBytes: Long,
    val sha256: String,
    val licenseName: String,
    val licenseUrl: String,
    val isCommercialAllowed: Boolean,
    val recommendedMinRamGb: Int,
    val defaultContextLength: Int,
    val description: String
)

object ModelCatalog {
    val QWEN_2_5_3B_INSTRUCT_Q4_K_M = ModelSpec(
        id = "qwen2.5-3b-instruct-q4_k_m",
        displayName = "Qwen2.5-3B-Instruct",
        quantization = "Q4_K_M",
        parameterCount = "3.09B",
        fileName = "qwen2.5-3b-instruct-q4_k_m.gguf",
        downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/resolve/main/qwen2.5-3b-instruct-q4_k_m.gguf",
        sourceRepo = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF",
        expectedBytes = 2_104_932_768L,
        sha256 = "626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d",
        licenseName = "Qwen Research License Agreement (Non-Commercial)",
        licenseUrl = "https://huggingface.co/Qwen/Qwen2.5-3B-Instruct-GGUF/blob/main/LICENSE",
        isCommercialAllowed = false,
        recommendedMinRamGb = 6,
        defaultContextLength = 2048,
        description = "Balanced 3B instruction-tuned coding & reasoning model in Q4_K_M quantization (~1.96 GiB). Recommended for 8 GB RAM ARM64 phones."
    )

    val QWEN_2_5_CODER_1_5B_Q4_K_M = ModelSpec(
        id = "qwen2.5-coder-1.5b-instruct-q4_k_m",
        displayName = "Qwen2.5-Coder-1.5B-Instruct",
        quantization = "Q4_K_M",
        parameterCount = "1.54B",
        fileName = "qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
        downloadUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/resolve/main/qwen2.5-coder-1.5b-instruct-q4_k_m.gguf",
        sourceRepo = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF",
        expectedBytes = 1_117_320_768L,
        sha256 = "cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046",
        licenseName = "Apache License 2.0",
        licenseUrl = "https://huggingface.co/Qwen/Qwen2.5-Coder-1.5B-Instruct-GGUF/blob/main/LICENSE",
        isCommercialAllowed = true,
        recommendedMinRamGb = 4,
        defaultContextLength = 4096,
        description = "Apache-2.0 code-specialized 1.5B model in Q4_K_M quantization (~1.04 GiB). Ideal for commercial use or 4-6 GB RAM phones."
    )

    val ALL_MODELS: List<ModelSpec> = listOf(
        QWEN_2_5_3B_INSTRUCT_Q4_K_M,
        QWEN_2_5_CODER_1_5B_Q4_K_M
    )

    fun findById(id: String): ModelSpec? = ALL_MODELS.firstOrNull { it.id == id }
}
