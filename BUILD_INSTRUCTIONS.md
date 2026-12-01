# Build Instructions

## Prerequisites
- JDK 17 (`JAVA_HOME` pointing to OpenJDK 17)
- Android SDK Platform 34, Build-Tools `34.0.0`, NDK `26.3.11579264`, CMake `3.22.1`
- `git` (to clone pinned `llama.cpp` tag `b4260`)

## Steps
1. Clone `llama.cpp` into `:core:ai`:
   ```bash
   git clone --depth 1 --branch b4260 https://github.com/ggerganov/llama.cpp.git DroidForgeAI/core/ai/src/main/cpp/llama.cpp
   ```
2. Set `sdk.dir=/path/to/android-sdk` in `DroidForgeAI/local.properties`.
3. Run unit tests:
   ```bash
   ./DroidForgeAI/gradlew -p DroidForgeAI testDebugUnitTest --no-daemon --max-workers=2
   ```
4. Build Debug APK:
   ```bash
   ./DroidForgeAI/gradlew -p DroidForgeAI :app:assembleDebug --no-daemon --max-workers=2
   ```
5. Output APK path:
   `DroidForgeAI/app/build/outputs/apk/debug/app-debug.apk`
