# Verified Offline AI Models & Licenses

All model URLs, byte sizes, SHA-256 digests, and license terms in `ModelCatalog.kt` are verified against official Hugging Face repositories:

| Model | File | Size (Bytes) | SHA-256 | License |
| --- | --- | --- | --- | --- |
| Qwen2.5-3B-Instruct (Q4_K_M) | `qwen2.5-3b-instruct-q4_k_m.gguf` | `2104932768` (~1.96 GiB) | `626b4a6678b86442240e33df819e00132d3ba7dddfe1cdc4fbb18e0a9615c62d` | Qwen Research License Agreement (Non-Commercial Only) |
| Qwen2.5-Coder-1.5B-Instruct (Q4_K_M) | `qwen2.5-coder-1.5b-instruct-q4_k_m.gguf` | `1117320768` (~1.04 GiB) | `cc324af070c2ecbfd324a30884d2f951a7ff756aba85cb811a6ec436933bb046` | Apache License 2.0 (Commercial Allowed) |

No multi-gigabyte model is bundled inside the APK or auto-downloaded at startup; users initiate downloads manually from AI Model Center.
