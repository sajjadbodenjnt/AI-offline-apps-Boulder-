# DroidForgeAI — Offline AI Android App Builder

DroidForgeAI is a modular Android Studio project (`minSdk 26`, `compileSdk 34`, `targetSdk 34`) built with Kotlin, Jetpack Compose, Material 3, C++/JNI (`llama.cpp`), and an offline Android APK build & installation pipeline.

## Module Architecture

- `:app` — Material 3 IDE workspace, syntax-highlighted multi-tab editor, file explorer, AI chat assistant, AI Model Center UI, Build Output & PackageInstaller screen, and `BuildForegroundService`.
- `:core:common` — Safe canonical path confinement (`SafePathResolver`), hardened ZIP extraction (`SafeZipManager`), SHA-256 verification (`ChecksumVerifier`), device RAM/ABI/storage inspection (`DeviceCapabilities`), and file logging (`AppLogger`).
- `:core:model` — Verified GGUF catalog (`ModelCatalog`), resumable HTTP `Range` downloader with atomic `.part` -> `.gguf` rename (`ResumableDownloadManager`), and `WorkManager` download survival (`ModelDownloadWorker`).
- `:core:ai` — Native `llama.cpp` (`b4260`) JNI wrapper (`llama_jni.cpp`, `CMakeLists.txt`), streaming token generator (`LlamaEngine`), Qwen ChatML prompt formatting (`PromptTemplates`), and validated file edit parser (`AiAppGenerator`).
- `:core:project` — Android project creation templates (Jetpack Compose Starter, Dark Mode Calculator, Classic Android Java), ZIP import/export, file tree CRUD, and static pre-build diagnostics (`ProjectManager`).
- `:core:engine` — Offline Engine Package manifest & ELF/Bionic ABI inspector (`ElfHeaderInspector`, `EngineVerifier`, `EnginePackageInstaller`), offline build orchestrator (`OfflineBuildEngine` with embedded ECJ 3.38.0 + D8 + apksigner 8.5.2), and Android `PackageInstaller` + `FileProvider` flow (`ApkInstaller`).

## Honest Verification Scope

- Host compilation (`:app:assembleDebug`), JVM unit tests (`testDebugUnitTest`), and static/security checks run on an `x86_64` host container.
- Live GGUF inference (Qwen2.5-3B Q4_K_M), on-device Bionic compilation, `PackageInstaller` APK installation, and full post-reboot offline verification require a physical `arm64-v8a` Android device with >= 6 GB RAM and a Bionic-targeted Engine Package.
