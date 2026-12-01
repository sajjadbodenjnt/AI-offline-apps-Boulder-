package com.droidforge.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FindReplace
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidforge.ai.core.project.DiagnosticSeverity
import com.droidforge.ai.core.project.ProjectFileNode
import com.droidforge.ai.ui.MainUiState
import com.droidforge.ai.ui.editor.CodeLanguage
import com.droidforge.ai.ui.editor.SyntaxHighlightTransformation

@Composable
fun IdeWorkspaceScreen(
    uiState: MainUiState,
    onGoProjects: () -> Unit,
    onOpenFile: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onUpdateContent: (String) -> Unit,
    onSaveFile: () -> Unit,
    onToggleAutosave: (Boolean) -> Unit,
    onCreateNode: (String, Boolean) -> Unit,
    onRenameOrMove: (String, String) -> Unit,
    onDuplicateFile: (String) -> Unit,
    onDeleteNode: (String) -> Unit,
    onReplaceInFile: (String, String) -> Unit,
    onUpdateProjectSettings: (String, Int, Int, String, Int) -> Unit,
    onExportZip: () -> Unit,
    onBuildApk: () -> Unit
) {
    val activeProject = uiState.activeProject
    if (activeProject == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.primary)
                Spacer(modifier = Modifier.height(12.dp))
                Text("No Active Project", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "Open or create an Android project in the Projects tab to start coding.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(16.dp))
                Button(onClick = onGoProjects) { Text("Browse Projects") }
            }
        }
        return
    }

    var showExplorer by remember { mutableStateOf(false) }
    var showDiagnostics by remember { mutableStateOf(false) }
    var showSearchReplace by remember { mutableStateOf(false) }
    var showProjectSettings by remember { mutableStateOf(false) }
    var showNewNodeDialog by remember { mutableStateOf<Boolean?>(null) } // true=dir, false=file
    var renameTarget by remember { mutableStateOf<String?>(null) }

    val activeFile = uiState.openFiles.firstOrNull { it.relativePath == uiState.activeFilePath }
    val language = remember(activeFile?.relativePath) {
        CodeLanguage.fromFileName(activeFile?.relativePath ?: "")
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // IDE Top Toolbar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { showExplorer = !showExplorer }) {
                    Icon(
                        if (showExplorer) Icons.Default.FolderOpen else Icons.Default.Folder,
                        contentDescription = "Toggle Project Files"
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeProject.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${language.label} • ${uiState.diagnostics.size} diagnostic(s)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = { showSearchReplace = !showSearchReplace }) {
                    Icon(Icons.Default.FindReplace, contentDescription = "Search & Replace")
                }
                IconButton(onClick = onSaveFile, enabled = activeFile != null) {
                    Icon(Icons.Default.Save, contentDescription = "Save File")
                }
                IconButton(onClick = { showProjectSettings = true }) {
                    Icon(Icons.Default.Tune, contentDescription = "Project Settings")
                }
                IconButton(onClick = onExportZip) {
                    Icon(Icons.Default.Archive, contentDescription = "Export ZIP")
                }
                Button(
                    onClick = onBuildApk,
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp)
                ) {
                    Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("BUILD APK", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        // Optional Search & Replace Bar
        if (showSearchReplace && activeFile != null) {
            SearchReplaceBar(
                onReplaceAll = { search, replace -> onReplaceInFile(search, replace) },
                onClose = { showSearchReplace = false }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        // Open File Tabs
        if (uiState.openFiles.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                uiState.openFiles.forEach { file ->
                    val selected = file.relativePath == uiState.activeFilePath
                    val shortName = file.relativePath.substringAfterLast('/')
                    Surface(
                        color = if (selected) MaterialTheme.colorScheme.surfaceVariant else Color.Transparent,
                        shape = RoundedCornerShape(6.dp),
                        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                        modifier = Modifier.clickable { onOpenFile(file.relativePath) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (file.isDirty) "* $shortName" else shortName,
                                style = MaterialTheme.typography.labelMedium,
                                fontFamily = FontFamily.Monospace
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "Close tab",
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable { onCloseTab(file.relativePath) }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }

        // Explorer + Code Editor Split Area
        Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (showExplorer) {
                Surface(
                    modifier = Modifier
                        .width(240.dp)
                        .fillMaxHeight(),
                    color = MaterialTheme.colorScheme.surface
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Files", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                            Row {
                                IconButton(onClick = { showNewNodeDialog = false }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Add, contentDescription = "New File", modifier = Modifier.size(16.dp))
                                }
                                IconButton(onClick = { showNewNodeDialog = true }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.CreateNewFolder, contentDescription = "New Folder", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        LazyColumn(modifier = Modifier.weight(1f)) {
                            items(uiState.fileTree, key = { it.relativePath }) { node ->
                                FileTreeRow(
                                    node = node,
                                    isSelected = node.relativePath == uiState.activeFilePath,
                                    onClick = { if (!node.isDirectory) onOpenFile(node.relativePath) },
                                    onRename = { renameTarget = node.relativePath },
                                    onDuplicate = { onDuplicateFile(node.relativePath) },
                                    onDelete = { onDeleteNode(node.relativePath) }
                                )
                            }
                        }
                    }
                }
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.outline)
                )
            }

            // Syntax-Highlighted Code Editor
            if (activeFile != null) {
                val verticalScroll = rememberScrollState()
                val visualTransform = remember(language) { SyntaxHighlightTransformation(language) }
                val lines = remember(activeFile.content) { activeFile.content.count { it == '\n' } + 1 }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFF0B1120))
                        .verticalScroll(verticalScroll)
                        .padding(10.dp)
                ) {
                    // Line Numbers Gutter
                    Column(modifier = Modifier.padding(end = 10.dp)) {
                        for (i in 1..lines) {
                            Text(
                                text = i.toString(),
                                style = TextStyle(
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 13.sp,
                                    lineHeight = 20.sp,
                                    color = Color(0xFF475569)
                                )
                            )
                        }
                    }

                    BasicTextField(
                        value = activeFile.content,
                        onValueChange = onUpdateContent,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        textStyle = TextStyle(
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = Color(0xFFE2E8F0)
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        visualTransformation = visualTransform
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .background(Color(0xFF0B1120)),
                    contentAlignment = Alignment.Center
                ) {
                    OutlinedButton(onClick = { showExplorer = true }) {
                        Text("Open File Explorer")
                    }
                }
            }
        }

        // Bottom Diagnostics Strip
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            modifier = Modifier
                .fillMaxWidth()
                .clickable { showDiagnostics = !showDiagnostics }
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val errCount = uiState.diagnostics.count { it.severity == DiagnosticSeverity.ERROR }
                val warnCount = uiState.diagnostics.count { it.severity == DiagnosticSeverity.WARNING }
                Icon(
                    if (errCount > 0) Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = if (errCount > 0) MaterialTheme.colorScheme.error else if (warnCount > 0) Color(0xFFF59E0B) else Color(0xFF10B981),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Diagnostics: $errCount error(s), $warnCount warning(s) • Autosave ${if (uiState.autosaveEnabled) "ON" else "OFF"}",
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (showDiagnostics) "Hide" else "Show",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        if (showDiagnostics && uiState.diagnostics.isNotEmpty()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(MaterialTheme.colorScheme.background)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(uiState.diagnostics) { diag ->
                    Text(
                        text = "[${diag.severity}] ${diag.filePath}:${diag.line} — ${diag.message}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = if (diag.severity == DiagnosticSeverity.ERROR) MaterialTheme.colorScheme.error else Color(0xFFFBBF24)
                    )
                }
            }
        }
    }

    showNewNodeDialog?.let { isDir ->
        PathPromptDialog(
            title = if (isDir) "New Folder" else "New File",
            initialValue = if (isDir) "app/src/main/res/layout" else "app/src/main/kotlin/NewClass.kt",
            onDismiss = { showNewNodeDialog = null },
            onConfirm = { path ->
                showNewNodeDialog = null
                onCreateNode(path, isDir)
            }
        )
    }

    renameTarget?.let { oldPath ->
        PathPromptDialog(
            title = "Rename / Move",
            initialValue = oldPath,
            onDismiss = { renameTarget = null },
            onConfirm = { newPath ->
                renameTarget = null
                onRenameOrMove(oldPath, newPath)
            }
        )
    }

    if (showProjectSettings) {
        ProjectSettingsDialog(
            packageName = activeProject.packageName,
            minSdk = activeProject.minSdk,
            targetSdk = activeProject.targetSdk,
            versionName = activeProject.versionName,
            versionCode = activeProject.versionCode,
            autosave = uiState.autosaveEnabled,
            onToggleAutosave = onToggleAutosave,
            onDismiss = { showProjectSettings = false },
            onSave = { pkg, min, target, vName, vCode ->
                showProjectSettings = false
                onUpdateProjectSettings(pkg, min, target, vName, vCode)
            }
        )
    }
}

@Composable
private fun FileTreeRow(
    node: ProjectFileNode,
    isSelected: Boolean,
    onClick: () -> Unit,
    onRename: () -> Unit,
    onDuplicate: () -> Unit,
    onDelete: () -> Unit
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f) else Color.Transparent)
            .clickable { onClick() }
            .padding(start = (8 + node.depth * 12).dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            if (node.isDirectory) Icons.Default.Folder else Icons.Default.InsertDriveFile,
            contentDescription = null,
            tint = if (node.isDirectory) Color(0xFFFBBF24) else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = node.name,
            style = MaterialTheme.typography.bodySmall,
            fontFamily = FontFamily.Monospace,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Box {
            IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Default.MoreVert, contentDescription = "File options", modifier = Modifier.size(14.dp))
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text("Rename / Move") },
                    leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                    onClick = { menuOpen = false; onRename() }
                )
                if (!node.isDirectory) {
                    DropdownMenuItem(
                        text = { Text("Duplicate") },
                        leadingIcon = { Icon(Icons.Default.FileCopy, contentDescription = null) },
                        onClick = { menuOpen = false; onDuplicate() }
                    )
                }
                DropdownMenuItem(
                    text = { Text("Delete") },
                    leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }
    }
}

@Composable
private fun SearchReplaceBar(
    onReplaceAll: (String, String) -> Unit,
    onClose: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var replace by remember { mutableStateOf("") }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(8.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Find") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        OutlinedTextField(
            value = replace,
            onValueChange = { replace = it },
            placeholder = { Text("Replace") },
            singleLine = true,
            modifier = Modifier.weight(1f)
        )
        Button(onClick = { onReplaceAll(search, replace) }, enabled = search.isNotEmpty()) {
            Text("Replace")
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = "Close search")
        }
    }
}

@Composable
private fun PathPromptDialog(
    title: String,
    initialValue: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var path by remember { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = path,
                onValueChange = { path = it },
                label = { Text("Relative path") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { onConfirm(path.trim()) }, enabled = path.isNotBlank()) { Text("Apply") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun ProjectSettingsDialog(
    packageName: String,
    minSdk: Int,
    targetSdk: Int,
    versionName: String,
    versionCode: Int,
    autosave: Boolean,
    onToggleAutosave: (Boolean) -> Unit,
    onDismiss: () -> Unit,
    onSave: (String, Int, Int, String, Int) -> Unit
) {
    var pkg by remember { mutableStateOf(packageName) }
    var min by remember { mutableStateOf(minSdk.toString()) }
    var target by remember { mutableStateOf(targetSdk.toString()) }
    var vName by remember { mutableStateOf(versionName) }
    var vCode by remember { mutableStateOf(versionCode.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Project Settings") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = pkg, onValueChange = { pkg = it }, label = { Text("Package Name") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = min, onValueChange = { min = it }, label = { Text("minSdk") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = target, onValueChange = { target = it }, label = { Text("targetSdk") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = vName, onValueChange = { vName = it }, label = { Text("versionName") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = vCode, onValueChange = { vCode = it }, label = { Text("versionCode") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = autosave, onCheckedChange = onToggleAutosave)
                    Text("Enable editor autosave (1.5s)")
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    pkg.trim(),
                    min.toIntOrNull()?.coerceIn(21, 35) ?: minSdk,
                    target.toIntOrNull()?.coerceIn(26, 35) ?: targetSdk,
                    vName.trim().ifBlank { versionName },
                    vCode.toIntOrNull()?.coerceAtLeast(1) ?: versionCode
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
