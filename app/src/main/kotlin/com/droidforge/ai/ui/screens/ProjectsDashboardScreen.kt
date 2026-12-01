package com.droidforge.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.droidforge.ai.R
import com.droidforge.ai.core.ai.ModelRuntimeState
import com.droidforge.ai.core.ai.ModelRuntimeStatus
import com.droidforge.ai.core.engine.EngineOverallStatus
import com.droidforge.ai.core.model.DownloadPhase
import com.droidforge.ai.core.model.ModelDownloadProgress
import com.droidforge.ai.core.model.ModelSpec
import com.droidforge.ai.core.project.ProjectMetadata
import com.droidforge.ai.core.project.ProjectTemplate
import com.droidforge.ai.ui.MainUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsDashboardScreen(
    uiState: MainUiState,
    models: List<ModelSpec>,
    modelDownloads: Map<String, ModelDownloadProgress>,
    runtimeState: ModelRuntimeState,
    onCreateProject: (String, String, ProjectTemplate) -> Unit,
    onOpenProject: (ProjectMetadata) -> Unit,
    onDuplicateProject: (ProjectMetadata) -> Unit,
    onDeleteProject: (ProjectMetadata) -> Unit,
    onRequestImportZip: (String) -> Unit,
    onOpenModelCenter: () -> Unit,
    onOpenBuildCenter: () -> Unit
) {
    var showNewDialog by remember { mutableStateOf(false) }
    var showImportDialog by remember { mutableStateOf(false) }
    var projectToDelete by remember { mutableStateOf<ProjectMetadata?>(null) }

    val installedModelCount = models.count { modelDownloads[it.id]?.phase == DownloadPhase.INSTALLED }
    val activeDownload = modelDownloads.values.firstOrNull {
        it.phase == DownloadPhase.DOWNLOADING || it.phase == DownloadPhase.VERIFYING_SHA256
    }

    val freeStorageGb = (uiState.hardware?.availableStorageBytes ?: 0L) / (1024.0 * 1024.0 * 1024.0)
    val totalStorageGb = (uiState.hardware?.totalStorageBytes ?: 0L) / (1024.0 * 1024.0 * 1024.0)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_droidforge_logo),
                            contentDescription = "DroidForgeAI logo",
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DroidForgeAI",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Offline AI Android Studio & APK Forge",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showNewDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("New Project")
                        }
                        FilledTonalButton(
                            onClick = {
                                val target = uiState.activeProject ?: uiState.projects.firstOrNull()
                                if (target != null) onOpenProject(target) else showNewDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open Project")
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedButton(
                        onClick = { showImportDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Import Existing Project ZIP")
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatusCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenModelCenter() },
                    icon = Icons.Default.SmartToy,
                    title = "Offline AI",
                    primaryValue = when (runtimeState.status) {
                        ModelRuntimeStatus.READY -> runtimeState.loadedModelName ?: "Loaded"
                        ModelRuntimeStatus.GENERATING -> "Generating..."
                        ModelRuntimeStatus.LOADING -> "Loading GGUF..."
                        ModelRuntimeStatus.ERROR -> "Load Error"
                        ModelRuntimeStatus.UNLOADED -> if (installedModelCount > 0) "Ready to Load" else "No Model"
                    },
                    secondaryValue = when {
                        activeDownload != null -> "Downloading ${activeDownload.progressPercent}%"
                        installedModelCount > 0 -> "$installedModelCount GGUF installed"
                        else -> "Tap for Model Center"
                    },
                    accent = if (runtimeState.status == ModelRuntimeStatus.READY) Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                )

                val engineStatus = uiState.engineReport?.overallStatus ?: EngineOverallStatus.NOT_INSTALLED
                StatusCard(
                    modifier = Modifier
                        .weight(1f)
                        .clickable { onOpenBuildCenter() },
                    icon = Icons.Default.Build,
                    title = "Build Engine",
                    primaryValue = when (engineStatus) {
                        EngineOverallStatus.VERIFIED -> "Verified"
                        EngineOverallStatus.SELINUX_EXEC_BLOCKED -> "SELinux Blocked"
                        EngineOverallStatus.PARTIAL_OR_BROKEN -> "Partial / Broken"
                        EngineOverallStatus.INSTALLING -> "Installing..."
                        EngineOverallStatus.NOT_INSTALLED -> "Not Installed"
                    },
                    secondaryValue = uiState.engineReport?.installedSdkVersion ?: "Tap to inspect/install",
                    accent = when (engineStatus) {
                        EngineOverallStatus.VERIFIED -> Color(0xFF10B981)
                        EngineOverallStatus.SELINUX_EXEC_BLOCKED, EngineOverallStatus.PARTIAL_OR_BROKEN -> Color(0xFFF59E0B)
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatusCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Storage,
                    title = "Device Storage",
                    primaryValue = String.format(Locale.US, "%.1f GB Free", freeStorageGb),
                    secondaryValue = String.format(Locale.US, "of %.1f GB total", totalStorageGb),
                    accent = MaterialTheme.colorScheme.primary
                )
                StatusCard(
                    modifier = Modifier.weight(1f),
                    icon = Icons.Default.Memory,
                    title = "Memory & ABI",
                    primaryValue = String.format(Locale.US, "%.1f GB RAM", uiState.hardware?.totalRamGb ?: 0.0),
                    secondaryValue = "${uiState.hardware?.primaryAbi ?: "unknown"} • ctx ${uiState.hardware?.recommendedContextLength ?: 2048}",
                    accent = MaterialTheme.colorScheme.secondary
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Recent Projects (${uiState.projects.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onOpenModelCenter) {
                    Text("AI Model Center")
                }
            }
        }

        if (uiState.projects.isEmpty()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No Android projects yet", style = MaterialTheme.typography.titleSmall)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Create a Compose, Dark Mode Calculator, or Classic Java project, or import an Android ZIP archive.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Button(onClick = { showNewDialog = true }) {
                            Text("Create First Project")
                        }
                    }
                }
            }
        } else {
            items(uiState.projects, key = { it.id }) { project ->
                ProjectListCard(
                    project = project,
                    isActive = uiState.activeProject?.id == project.id,
                    onOpen = { onOpenProject(project) },
                    onDuplicate = { onDuplicateProject(project) },
                    onDelete = { projectToDelete = project }
                )
            }
        }

        if (uiState.buildHistory.isNotEmpty()) {
            item {
                Text(
                    text = "Recent Build History",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(uiState.buildHistory.take(5), key = { it.id }) { entry ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(
                                    if (entry.succeeded) Color(0xFF10B981) else MaterialTheme.colorScheme.error,
                                    RoundedCornerShape(5.dp)
                                )
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${entry.projectName} (${entry.variant})",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (entry.succeeded) {
                                    "${entry.apkFileName ?: "APK"} • ${entry.durationMs}ms"
                                } else {
                                    entry.errorSummary ?: "Build failed"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewDialog) {
        NewProjectDialog(
            onDismiss = { showNewDialog = false },
            onConfirm = { name, pkg, template ->
                showNewDialog = false
                onCreateProject(name, pkg, template)
            }
        )
    }

    if (showImportDialog) {
        ImportZipDialog(
            onDismiss = { showImportDialog = false },
            onConfirm = { name ->
                showImportDialog = false
                onRequestImportZip(name)
            }
        )
    }

    projectToDelete?.let { meta ->
        AlertDialog(
            onDismissRequest = { projectToDelete = null },
            title = { Text("Delete Project?") },
            text = { Text("Delete '${meta.name}' (${meta.packageName}) from local storage? This cannot be undone.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProject(meta)
                    projectToDelete = null
                }) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { projectToDelete = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun StatusCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    primaryValue: String,
    secondaryValue: String,
    accent: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = primaryValue,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = secondaryValue,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ProjectListCard(
    project: ProjectMetadata,
    isActive: Boolean,
    onOpen: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.US) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onOpen() },
        colors = CardDefaults.cardColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = project.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (isActive) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(4.dp)
                        ) {
                            Text(
                                text = "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = project.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${project.template.displayName} • minSdk ${project.minSdk} • Opened ${dateFmt.format(Date(project.lastOpenedAtMs))}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Project actions")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Open in IDE") },
                        leadingIcon = { Icon(Icons.Default.FolderOpen, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onOpen()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDuplicate()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewProjectDialog(
    onDismiss: () -> Unit,
    onConfirm: (String, String, ProjectTemplate) -> Unit
) {
    var name by remember { mutableStateOf("CalculatorPro") }
    var packageName by remember { mutableStateOf("com.example.calculatorpro") }
    var selectedTemplate by remember { mutableStateOf(ProjectTemplate.CALCULATOR_PRO) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Android Project") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        val clean = it.lowercase(Locale.US).replace(Regex("[^a-z0-9]"), "")
                        if (clean.isNotEmpty()) packageName = "com.example.$clean"
                    },
                    label = { Text("App Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = packageName,
                    onValueChange = { packageName = it },
                    label = { Text("Application ID / Package") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Template", style = MaterialTheme.typography.labelLarge)
                ProjectTemplate.entries.forEach { tpl ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedTemplate = tpl }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selectedTemplate == tpl,
                            onClick = { selectedTemplate = tpl }
                        )
                        Column {
                            Text(tpl.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(tpl.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name.trim(), packageName.trim(), selectedTemplate) },
                enabled = name.isNotBlank() && packageName.contains('.')
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ImportZipDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var projectName by remember { mutableStateOf("ImportedAndroidApp") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Import Project ZIP") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "DroidForgeAI validates every ZIP entry against path-traversal and zip-bomb limits before extracting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = projectName,
                    onValueChange = { projectName = it },
                    label = { Text("Target Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(projectName.trim()) },
                enabled = projectName.isNotBlank()
            ) { Text("Select ZIP") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
