package com.droidforge.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.InstallMobile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidforge.ai.core.engine.ApkArtifactInfo
import com.droidforge.ai.core.engine.ApkInstallState
import com.droidforge.ai.core.engine.ApkInstallStatus
import com.droidforge.ai.core.engine.BuildStage
import com.droidforge.ai.core.engine.BuildVariant
import com.droidforge.ai.core.engine.EngineOverallStatus
import com.droidforge.ai.ui.MainUiState
import java.util.Locale

@Composable
fun BuildCenterScreen(
    uiState: MainUiState,
    apkInstallStatus: ApkInstallStatus,
    onVerifyEngine: () -> Unit,
    onInstallEnginePackage: () -> Unit,
    onSelectVariant: (BuildVariant) -> Unit,
    onToggleCleanBuild: (Boolean) -> Unit,
    onBuildApk: () -> Unit,
    onCancelBuild: () -> Unit,
    onInstallApk: (ApkArtifactInfo) -> Unit,
    onOpenUnknownSources: () -> Unit
) {
    val engine = uiState.engineReport
    val progress = uiState.buildProgress
    val isBuilding = progress.stage != BuildStage.IDLE &&
        progress.stage != BuildStage.SUCCEEDED &&
        progress.stage != BuildStage.FAILED &&
        progress.stage != BuildStage.CANCELLED

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Offline Build Engine Verification Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Offline Build Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                text = "Status: ${engine?.overallStatus?.name ?: "CHECKING"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = when (engine?.overallStatus) {
                                    EngineOverallStatus.VERIFIED -> Color(0xFF10B981)
                                    EngineOverallStatus.SELINUX_EXEC_BLOCKED, EngineOverallStatus.PARTIAL_OR_BROKEN -> Color(0xFFF59E0B)
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        OutlinedButton(onClick = onVerifyEngine) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Verify")
                        }
                    }

                    if (engine != null) {
                        EngineCheckRow("Android SDK", engine.installedSdkVersion ?: "Missing", engine.installedSdkVersion != null)
                        EngineCheckRow("Embedded ECJ / JDK", engine.installedJdkVersion ?: "ECJ 3.38.0 in-process", true)
                        EngineCheckRow("D8 + apksigner", if (engine.d8Available && engine.apksignerAvailable) "Ready" else "Missing", engine.d8Available && engine.apksignerAvailable)
                        EngineCheckRow("AAPT2 + Bionic execve()", if (engine.aapt2Executable && engine.execveSupported) "Executable" else "Requires Bionic native binaries / SELinux check", engine.aapt2Executable && engine.execveSupported)
                        EngineCheckRow("Offline Dependency Cache", "${engine.offlineCacheArtifactCount} artifacts", engine.offlineCacheReady)

                        if (engine.diagnosticMessages.isNotEmpty()) {
                            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp)) {
                                Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                    engine.diagnosticMessages.forEach { msg ->
                                        Text("• $msg", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }

                    if (uiState.isInstallingEngine) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Text(uiState.engineInstallMessage ?: "Installing...", style = MaterialTheme.typography.labelSmall)
                    } else {
                        OutlinedButton(onClick = onInstallEnginePackage, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Import Offline Engine Package (.zip)")
                        }
                    }
                }
            }
        }

        // Build Controls Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "APK Build Pipeline — ${uiState.activeProject?.name ?: "No Project Selected"}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BuildVariant.entries.forEach { variant ->
                            FilterChip(
                                selected = uiState.buildRequest.variant == variant,
                                onClick = { onSelectVariant(variant) },
                                label = { Text(variant.name) }
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uiState.buildRequest.cleanBuild, onCheckedChange = onToggleCleanBuild)
                        Text("Clean build outputs before compiling", style = MaterialTheme.typography.bodySmall)
                    }

                    if (isBuilding) {
                        LinearProgressIndicator(
                            progress = { (progress.progressPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${progress.stage.name}: ${progress.currentTask} (${progress.progressPercent}%)",
                            style = MaterialTheme.typography.labelMedium
                        )
                        OutlinedButton(onClick = onCancelBuild, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Cancel Build")
                        }
                    } else {
                        Button(
                            onClick = onBuildApk,
                            enabled = uiState.activeProject != null,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("BUILD APK")
                        }
                    }

                    progress.errorSummary?.let { err ->
                        Surface(color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f), shape = RoundedCornerShape(6.dp)) {
                            Text(
                                text = err,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Build Output & INSTALL APK Card
        uiState.lastBuiltApk?.let { apk ->
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, Color(0xFF10B981))
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF10B981))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Build Output Ready", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        }
                        Text("File: ${apk.fileName}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        Text(
                            text = "Package: ${apk.packageName} • ${String.format(Locale.US, "%.1f", apk.sizeBytes / 1024.0)} KB • Signed: ${apk.isSigned}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "SHA-256: ${apk.sha256}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = FontFamily.Monospace
                        )

                        Button(onClick = { onInstallApk(apk) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.InstallMobile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("INSTALL APK")
                        }

                        if (apkInstallStatus.state != ApkInstallState.IDLE) {
                            Text(
                                text = "Installer: ${apkInstallStatus.state.name} — ${apkInstallStatus.message ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (apkInstallStatus.state == ApkInstallState.FAILED || apkInstallStatus.state == ApkInstallState.NEEDS_PERMISSION) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.secondary
                                }
                            )
                            if (apkInstallStatus.state == ApkInstallState.NEEDS_PERMISSION) {
                                OutlinedButton(onClick = onOpenUnknownSources, modifier = Modifier.fillMaxWidth()) {
                                    Icon(Icons.Default.Security, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Allow 'Install unknown apps'")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Compiler & Build Logs
        if (progress.logs.isNotEmpty()) {
            item {
                Text("Build Logs", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            }
            items(progress.logs) { line ->
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF0B1120), RoundedCornerShape(4.dp))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(line, style = MaterialTheme.typography.bodySmall, fontFamily = FontFamily.Monospace)
                }
            }
        }
    }
}

@Composable
private fun EngineCheckRow(label: String, value: String, ok: Boolean) {
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            if (ok) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
            contentDescription = null,
            tint = if (ok) Color(0xFF10B981) else Color(0xFFF59E0B),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
    }
}
