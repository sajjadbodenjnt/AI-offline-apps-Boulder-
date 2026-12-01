# DroidForgeAI

Offline AI-powered Android App Builder.

## Main Features
- Android IDE and project management
- Offline AI coding engine integration (Qwen2.5-3B target)
- Gradle-based Android APK build workflow
- Android SDK and NDK integration
- APK installation workflow
- llama.cpp native inference integration

## Modules
- app
- core:common
- core:model
- core:ai
- core:project
- core:engine

## Build
Open the project in Android Studio or configure the Android SDK in Termux.

Build command:
./gradlew assembleDebug

APK output:
app/build/outputs/apk/debug/app-debug.apk

## Important
The offline model and native engine must be packaged and tested separately.
A successful source upload does not mean the APK build or model inference has been verified.
