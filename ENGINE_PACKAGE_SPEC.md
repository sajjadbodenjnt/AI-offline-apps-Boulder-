# Offline Build Engine Package Specification (`engine-manifest.json`)

To compile Android APKs completely offline on an `arm64-v8a` Android device without violating Bionic linker compatibility or W^X SELinux rules, an Engine Package `.zip` must satisfy:

1. **Manifest (`engine-manifest.json`)**:
   - `packageVersion`, `targetAbi` (`arm64-v8a`), `jdkVersion`, `gradleVersion`, `sdkPlatform`, `buildToolsVersion`, `minAppVersionCode`, and `filesSha256` map covering every binary/JAR entry.
2. **Android Bionic Binaries (Not Desktop glibc)**:
   - Any native binary (`aapt2`, `zipalign`, etc.) MUST use `/system/bin/linker64` (`PT_INTERP`) and `EM_AARCH64` (`ElfHeaderInspector` rejects desktop `aarch64-linux-gnu` glibc binaries linking `/lib/ld-linux-aarch64.so.1`).
   - On Android 10+ (`targetSdk >= 29`), SELinux blocks `execve()` from app `filesDir`; native tools intended for execution must be packaged as `jniLibs` (`extractNativeLibs="true"`) or invoked via in-process JVM libraries (`ecj`, `d8`, `apksigner`).
3. **Directory Layout**:
   - `sdk/platforms/android-34/android.jar`
   - `sdk/build-tools/<ver>/aapt2`
   - `offline-m2/` (local Maven repository artifacts)
   - `gradle/` (offline Gradle distribution when Gradle wrapper mode is active)
