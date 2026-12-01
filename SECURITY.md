# Security Architecture

- **Path Traversal Prevention (`SafePathResolver`)**: Every project file read/write, ZIP extraction target, and AI `<droidforge_file>` edit is canonically resolved against the active project root (`canonicalPath.startsWith(canonicalRoot + File.separator)`).
- **Hardened ZIP Extraction (`SafeZipManager`)**: Enforces maximum entry count (10,000), max uncompressed total (512 MiB for projects, 2 GiB for engine packages), max single entry size, compression ratio limits (100x), and rejects symlink-style or `..` entries.
- **Integrity Verification (`ChecksumVerifier`)**: GGUF models download to `.part`, verify exact SHA-256 before atomic rename, and keep existing verified models untouched on failure. Engine packages verify per-file SHA-256 entries from `engine-manifest.json`.
- **Safe APK Installation (`ApkInstaller`)**: Uses Android `PackageInstaller.Session` with explicit `REQUEST_INSTALL_PACKAGES` check and `FileProvider` scoped URI (`exported="false"`, `grantUriPermissions="true"`).
- **Secrets Hygiene**: No API keys, OAuth secrets, or network telemetry endpoints are embedded in the app.
