package com.droidforge.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.droidforge.ai.ui.MainTab
import com.droidforge.ai.ui.MainViewModel
import com.droidforge.ai.ui.screens.AiAssistantScreen
import com.droidforge.ai.ui.screens.AiModelCenterScreen
import com.droidforge.ai.ui.screens.BuildCenterScreen
import com.droidforge.ai.ui.screens.IdeWorkspaceScreen
import com.droidforge.ai.ui.screens.ProjectsDashboardScreen
import com.droidforge.ai.ui.screens.SettingsScreen
import com.droidforge.ai.ui.theme.DroidForgeTheme

class MainActivity : ComponentActivity() {

    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            DroidForgeTheme {
                DroidForgeRoot(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun DroidForgeRoot(viewModel: MainViewModel) {
    val uiState by viewModel.uiState.collectAsState()
    val downloads by viewModel.modelDownloads.collectAsState()
    val runtimeState by viewModel.runtimeState.collectAsState()
    val apkInstallStatus by viewModel.apkInstallStatus.collectAsState()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingImportProjectName by remember { mutableStateOf("ImportedAndroidApp") }

    val importZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.importProjectZip(pendingImportProjectName, uri)
    }

    val exportZipLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) viewModel.exportActiveProjectZip(uri)
    }

    val enginePackageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.installEnginePackage(uri)
    }

    LaunchedEffect(uiState.statusBanner) {
        uiState.statusBanner?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            if (!uiState.showModelCenter) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    MainTab.entries.forEach { tab ->
                        val icon = when (tab) {
                            MainTab.IDE -> Icons.Default.Code
                            MainTab.AI -> Icons.Default.SmartToy
                            MainTab.PROJECTS -> Icons.Default.Folder
                            MainTab.BUILD -> Icons.Default.Build
                            MainTab.SETTINGS -> Icons.Default.Settings
                        }
                        NavigationBarItem(
                            selected = uiState.selectedTab == tab,
                            onClick = { viewModel.selectTab(tab) },
                            icon = { Icon(icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
            if (uiState.showModelCenter) {
                AiModelCenterScreen(
                    models = viewModel.getModelCatalog(),
                    downloads = downloads,
                    runtimeState = runtimeState,
                    availableStorageBytes = uiState.hardware?.availableStorageBytes ?: 0L,
                    onBack = { viewModel.openModelCenter(false) },
                    onDownload = { viewModel.downloadModel(it) },
                    onPause = { viewModel.pauseModelDownload(it) },
                    onCancel = { viewModel.cancelModelDownload(it) },
                    onDelete = { viewModel.deleteModel(it) },
                    onLoad = { viewModel.loadModel(it) },
                    onUnload = { viewModel.unloadModel() }
                )
            } else {
                when (uiState.selectedTab) {
                    MainTab.PROJECTS -> ProjectsDashboardScreen(
                        uiState = uiState,
                        models = viewModel.getModelCatalog(),
                        modelDownloads = downloads,
                        runtimeState = runtimeState,
                        onCreateProject = { name, pkg, tpl -> viewModel.createProject(name, pkg, tpl) },
                        onOpenProject = { viewModel.openProject(it) },
                        onDuplicateProject = { viewModel.duplicateProject(it) },
                        onDeleteProject = { viewModel.deleteProject(it) },
                        onRequestImportZip = { name ->
                            pendingImportProjectName = name
                            importZipLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        },
                        onOpenModelCenter = { viewModel.openModelCenter(true) },
                        onOpenBuildCenter = { viewModel.selectTab(MainTab.BUILD) }
                    )

                    MainTab.IDE -> IdeWorkspaceScreen(
                        uiState = uiState,
                        onGoProjects = { viewModel.selectTab(MainTab.PROJECTS) },
                        onOpenFile = { viewModel.openFile(it) },
                        onCloseTab = { viewModel.closeTab(it) },
                        onUpdateContent = { viewModel.updateActiveFileContent(it) },
                        onSaveFile = { viewModel.saveFile() },
                        onToggleAutosave = { viewModel.toggleAutosave(it) },
                        onCreateNode = { path, isDir -> viewModel.createFileOrFolder(path, isDir) },
                        onRenameOrMove = { from, to -> viewModel.renameOrMoveFile(from, to) },
                        onDuplicateFile = { viewModel.duplicateFile(it) },
                        onDeleteNode = { viewModel.deleteFileOrFolder(it) },
                        onReplaceInFile = { s, r -> viewModel.replaceInActiveFile(s, r) },
                        onUpdateProjectSettings = { p, m, t, vn, vc -> viewModel.updateProjectSettings(p, m, t, vn, vc) },
                        onExportZip = {
                            val name = uiState.activeProject?.name ?: "project"
                            exportZipLauncher.launch("$name.zip")
                        },
                        onBuildApk = {
                            viewModel.selectTab(MainTab.BUILD)
                            viewModel.buildActiveProjectApk()
                        }
                    )

                    MainTab.AI -> AiAssistantScreen(
                        uiState = uiState,
                        runtimeState = runtimeState,
                        onSelectMode = { viewModel.setAiMode(it) },
                        onSendPrompt = { viewModel.sendAiPrompt(it) },
                        onStopGeneration = { viewModel.stopGeneration() },
                        onApplyEdits = { viewModel.applyAiProposedEdits(it) },
                        onClearChat = { viewModel.clearChatHistory() },
                        onToggleProjectContext = { viewModel.toggleProjectContext(it) },
                        onUpdateInferenceConfig = { viewModel.updateInferenceConfig(it) },
                        onUpdateSystemPrompt = { viewModel.updateSystemPrompt(it) },
                        onOpenModelCenter = { viewModel.openModelCenter(true) }
                    )

                    MainTab.BUILD -> BuildCenterScreen(
                        uiState = uiState,
                        apkInstallStatus = apkInstallStatus,
                        onVerifyEngine = { viewModel.verifyBuildEngine() },
                        onInstallEnginePackage = {
                            enginePackageLauncher.launch(arrayOf("application/zip", "application/octet-stream"))
                        },
                        onSelectVariant = { viewModel.setBuildVariant(it) },
                        onToggleCleanBuild = { viewModel.setCleanBuild(it) },
                        onBuildApk = { viewModel.buildActiveProjectApk() },
                        onCancelBuild = { viewModel.cancelBuild() },
                        onInstallApk = { viewModel.installBuiltApk(it) },
                        onOpenUnknownSources = { viewModel.openUnknownSourcesSettings() }
                    )

                    MainTab.SETTINGS -> SettingsScreen(
                        uiState = uiState,
                        logs = diagnosticLogs,
                        onOpenModelCenter = { viewModel.openModelCenter(true) },
                        onToggleAutosave = { viewModel.toggleAutosave(it) },
                        onRefreshDiagnostics = { viewModel.refreshAll() },
                        onOpenUnknownSources = { viewModel.openUnknownSourcesSettings() }
                    )
                }
            }
        }
    }
}
