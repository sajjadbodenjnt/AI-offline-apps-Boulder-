package com.droidforge.ai.core.common

import java.io.File
import java.io.IOException

object SafePathResolver {

    class PathEscapeException(message: String) : SecurityException(message)

    fun resolveInside(baseDir: File, relativePath: String): File {
        if (relativePath.contains('\u0000')) {
            throw PathEscapeException("Null byte detected in path")
        }
        val trimmed = relativePath.trim().replace('\\', '/')
        if (trimmed.isEmpty() || trimmed == ".") {
            throw PathEscapeException("Empty or root path is not a valid child target")
        }
        if (trimmed.startsWith("/")) {
            throw PathEscapeException("Absolute paths are forbidden inside sandbox: $relativePath")
        }
        val segments = trimmed.split('/')
        if (segments.any { it == ".." }) {
            throw PathEscapeException("Parent directory traversal ('..') is forbidden: $relativePath")
        }

        val canonicalBase = try {
            baseDir.canonicalFile
        } catch (e: IOException) {
            throw PathEscapeException("Unable to canonicalize base directory: ${e.message}")
        }

        val candidate = File(canonicalBase, trimmed)
        val canonicalCandidate = try {
            candidate.canonicalFile
        } catch (e: IOException) {
            throw PathEscapeException("Unable to canonicalize target path: ${e.message}")
        }

        val basePrefix = canonicalBase.path.let {
            if (it.endsWith(File.separator)) it else it + File.separator
        }

        if (!canonicalCandidate.path.startsWith(basePrefix)) {
            throw PathEscapeException(
                "Resolved path '${canonicalCandidate.path}' escapes sandbox '${canonicalBase.path}'"
            )
        }
        return canonicalCandidate
    }

    fun validateSingleName(name: String): String {
        val clean = name.trim()
        if (clean.isEmpty() || clean == "." || clean == "..") {
            throw PathEscapeException("Invalid file or folder name: '$name'")
        }
        if (clean.contains('/') || clean.contains('\\') || clean.contains('\u0000')) {
            throw PathEscapeException("File name must not contain path separators or null bytes: '$name'")
        }
        return clean
    }

    fun isValidAndroidPackageName(packageName: String): Boolean {
        val regex = Regex("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")
        return regex.matches(packageName) && packageName.length <= 128
    }
}
