package com.droidforge.ai.core.project

import kotlinx.serialization.Serializable

enum class ProjectTemplate(val displayName: String, val description: String) {
    COMPOSE_STARTER(
        displayName = "Jetpack Compose App",
        description = "Modern Material 3 Android app with Kotlin and Compose"
    ),
    CALCULATOR_PRO(
        displayName = "Dark Mode Calculator",
        description = "Full calculator app with history tape and Material 3 dark theme"
    ),
    JAVA_ANDROID_STARTER(
        displayName = "Classic Android (Java)",
        description = "Lightweight zero-Compose Android Java app compatible with direct ECJ/D8 builds"
    )
}

@Serializable
data class ProjectMetadata(
    val id: String,
    val name: String,
    val packageName: String,
    val template: ProjectTemplate = ProjectTemplate.COMPOSE_STARTER,
    val minSdk: Int = 26,
    val targetSdk: Int = 34,
    val compileSdk: Int = 34,
    val versionCode: Int = 1,
    val versionName: String = "1.0.0",
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastOpenedAtMs: Long = System.currentTimeMillis(),
    val directoryName: String
)

data class ProjectFileNode(
    val relativePath: String,
    val name: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val depth: Int
)

enum class DiagnosticSeverity { ERROR, WARNING, INFO }

data class ProjectDiagnostic(
    val severity: DiagnosticSeverity,
    val filePath: String,
    val line: Int = 1,
    val message: String
)
