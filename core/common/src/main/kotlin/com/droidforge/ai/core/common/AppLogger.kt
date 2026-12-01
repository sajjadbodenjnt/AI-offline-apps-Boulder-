package com.droidforge.ai.core.common

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel { DEBUG, INFO, WARN, ERROR }

data class DiagnosticLogEntry(
    val timestampMs: Long,
    val level: LogLevel,
    val tag: String,
    val message: String
) {
    fun formatLine(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)
        return "${sdf.format(Date(timestampMs))} [${level.name}] [$tag] $message"
    }
}

object AppLogger {
    private const val MAX_MEMORY_ENTRIES = 500
    private val lock = Any()
    private val buffer = ArrayDeque<DiagnosticLogEntry>(MAX_MEMORY_ENTRIES)
    private val _logs = MutableStateFlow<List<DiagnosticLogEntry>>(emptyList())
    val logs: StateFlow<List<DiagnosticLogEntry>> = _logs.asStateFlow()

    @Volatile
    private var logFile: File? = null

    fun init(logDirectory: File) {
        if (!logDirectory.exists()) logDirectory.mkdirs()
        logFile = File(logDirectory, "droidforge_diagnostics.log")
    }

    fun log(level: LogLevel, tag: String, message: String) {
        val entry = DiagnosticLogEntry(System.currentTimeMillis(), level, tag, message)
        synchronized(lock) {
            if (buffer.size >= MAX_MEMORY_ENTRIES) {
                buffer.removeFirst()
            }
            buffer.addLast(entry)
            _logs.value = buffer.toList()
            logFile?.let { file ->
                try {
                    if (file.length() > 2 * 1024 * 1024) {
                        val backup = File(file.parentFile, "droidforge_diagnostics.prev.log")
                        backup.delete()
                        file.renameTo(backup)
                    }
                    file.appendText(entry.formatLine() + "\n")
                } catch (_: Exception) {
                }
            }
        }
    }

    fun info(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    fun warn(tag: String, message: String) = log(LogLevel.WARN, tag, message)
    fun error(tag: String, message: String) = log(LogLevel.ERROR, tag, message)
    fun debug(tag: String, message: String) = log(LogLevel.DEBUG, tag, message)
}
