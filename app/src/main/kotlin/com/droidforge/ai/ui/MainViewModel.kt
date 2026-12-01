package com.droidforge.ai.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.droidforge.ai.DroidForgeApp
import com.droidforge.ai.core.ai.AiAppGenerator
import com.droidforge.ai.core.ai.AiAssistantMode
import com.droidforge.ai.core.ai.ChatTurn
import com.droidforge.ai.core.ai.InferenceConfig
import com.droidforge.ai.core.ai.ModelRuntimeState
import com.droidforge.ai.core.ai.PromptTemplates
import com.droidforge.ai.core.ai.ProposedFileEdit
import com.droidforge.ai.core.common.AppLogger
import com.droidforge.ai.core.common.DeviceCapabilities
import com.droidforge.ai.core.common.DeviceHardwareProfile
import com.droidforge.ai.core.common.DiagnosticLogEntry
import com.droidforge.ai.core.engine.ApkArtifactInfo
import com.droidforge.ai.core.engine.ApkInstallStatus
import com.droidforge.ai.core.engine.BuildHistoryEntry
import com.droidforge.ai.core.engine.BuildProgress
import com.droidforge.ai.core.engine.BuildRequest
import com.droidforge.ai.core.engine.BuildStage
import com.droidforge.ai.core.engine.BuildVariant
import com.droidforge.ai.core.engine.EngineHealthReport
import com.droidforge.ai.core.engine.EngineVerifier
import com.droidforge.ai.core.model.ModelDownloadProgress
import com.droidforge.ai.core.model.ModelSpec
import com.droidforge.ai.core.project.ProjectDiagnostic
import com.droidforge.ai.core.project.ProjectFileNode
import com.droidforge.ai.core.project.ProjectMetadata
import com.droidforge.ai.core.project.ProjectTemplate
import com.droidforge.ai.service.BuildForegroundService
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

enum class MainTab(val label: String) {
    IDE("IDE"),
    AI("AI Assistant"),
    PROJECTS("Projects"),
    BUILD("Build"),
    SETTINGS("Settings")
}

data class OpenEditorFile(
    val relativePath: String,
    val content: String,
    val isDirty: Boolean = false
)

data class AiChatMessageUi(
    val id: String,
    val role: String,
    val content: String,
    val proposedEdits: List<ProposedFileEdit> = emptyList(),
    val appliedSummary: String? = null
)

data class MainUiState(
    val selectedTab: MainTab = MainTab.PROJECTS,
    val showModelCenter: Boolean = false,
    val hardware: DeviceHardwareProfile? = null,
    val projects: List<ProjectMetadata> = emptyList(),
    val activeProject: ProjectMetadata? = null,
    val fileTree: List<ProjectFileNode> = emptyList(),
    val openFiles: List<OpenEditorFile> = emptyList(),
    val activeFilePath: String? = null,
    val autosaveEnabled: Boolean = true,
    val diagnostics: List<ProjectDiagnostic> = emptyList(),
    val aiMode: AiAssistantMode = AiAssistantMode.APP_ARCHITECT,
    val inferenceConfig: InferenceConfig = InferenceConfig(),
    val customSystemPrompt: String = "",
    val includeProjectContext: Boolean = true,
    val chatMessages: List<AiChatMessageUi> = emptyList(),
    val isGenerating: Boolean = false,
    val engineReport: EngineHealthReport? = null,
    val isInstallingEngine: Boolean = false,
    val engineInstallMessage: String? = null,
    val buildRequest: BuildRequest = BuildRequest(),
    val buildProgress: BuildProgress = BuildProgress(),
    val buildHistory: List<BuildHistoryEntry> = emptyList(),
    val lastBuiltApk: ApkArtifactInfo? = null,
    val statusBanner: String? = null
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DroidForgeApp
    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    val modelDownloads: StateFlow<Map<String, ModelDownloadProgress>> = app.modelRepository.downloadStates
    val runtimeState: StateFlow<ModelRuntimeState> = app.llamaEngine.state
    val apkInstallStatus: StateFlow<ApkInstallStatus> = app.apkInstaller.status
    val diagnosticLogs: StateFlow<List<DiagnosticLogEntry>> = AppLogger.logs

    private var autosaveJob: Job? = null
    private var generationJob: Job? = null
    private var buildJob: Job? = null

    init { refreshAll() }

    fun refreshAll() {
        viewModelScope.launch {
            val hw = DeviceCapabilities.inspect(app)
            val projects = app.projectManager.listProjects()
            val engine = EngineVerifier(app, app.engineInstaller.activeEngineDir).verify()
            val history = app.buildEngine.getBuildHistory()

            _uiState.update { state ->
                state.copy(
                    hardware = hw,
                    projects = projects,
                    engineReport = engine,
                    buildHistory = history,
                    inferenceConfig = state.inferenceConfig.copy(
                        contextLength = hw.recommendedContextLength,
                        threads = hw.recommendedThreads
                    )
                )
            }
            app.modelRepository.downloadManager.refreshDiskState(app.modelRepository.getModels())
        }
    }

    fun selectTab(tab: MainTab) = _uiState.update { it.copy(selectedTab = tab, showModelCenter = false) }
    fun openModelCenter(open: Boolean) = _uiState.update { it.copy(showModelCenter = open) }
    fun clearBanner() = _uiState.update { it.copy(statusBanner = null) }

    fun createProject(name: String, packageName: String, template: ProjectTemplate) {
        viewModelScope.launch {
            app.projectManager.createProject(name, packageName, template).onSuccess { meta ->
                openProject(meta)
                _uiState.update { it.copy(selectedTab = MainTab.IDE, statusBanner = "Created ${meta.name}") }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = "Error: ${err.message}") }
            }
        }
    }

    fun openProject(meta: ProjectMetadata) {
        viewModelScope.launch {
            val updated = app.projectManager.touchLastOpened(meta)
            val projects = app.projectManager.listProjects()
            val tree = app.projectManager.listFiles(updated)
            val diagnostics = app.projectManager.runStaticChecks(updated)

            val defaultFile = tree.firstOrNull { !it.isDirectory && (it.name == "MainActivity.kt" || it.name == "MainActivity.java") }
                ?: tree.firstOrNull { !it.isDirectory }
            val openFiles = if (defaultFile != null) {
                listOf(OpenEditorFile(defaultFile.relativePath, app.projectManager.readFile(updated, defaultFile.relativePath)))
            } else emptyList()

            _uiState.update {
                it.copy(
                    projects = projects,
                    activeProject = updated,
                    fileTree = tree,
                    openFiles = openFiles,
                    activeFilePath = defaultFile?.relativePath,
                    diagnostics = diagnostics,
                    selectedTab = MainTab.IDE
                )
            }
        }
    }

    fun updateProjectSettings(packageName: String, minSdk: Int, targetSdk: Int, versionName: String, versionCode: Int) {
        val active = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            val updated = active.copy(packageName = packageName, minSdk = minSdk, targetSdk = targetSdk, versionName = versionName, versionCode = versionCode)
            app.projectManager.updateMetadata(updated)
            val diag = app.projectManager.runStaticChecks(updated)
            _uiState.update { it.copy(activeProject = updated, diagnostics = diag, statusBanner = "Saved project settings") }
        }
    }

    fun duplicateProject(meta: ProjectMetadata) {
        viewModelScope.launch {
            app.projectManager.duplicateProject(meta, "${meta.name} Copy").onSuccess {
                _uiState.update { it.copy(projects = app.projectManager.listProjects(), statusBanner = "Project duplicated") }
            }
        }
    }

    fun deleteProject(meta: ProjectMetadata) {
        viewModelScope.launch {
            app.projectManager.deleteProject(meta)
            val list = app.projectManager.listProjects()
            _uiState.update {
                val cleared = it.activeProject?.id == meta.id
                it.copy(
                    projects = list,
                    activeProject = if (cleared) null else it.activeProject,
                    fileTree = if (cleared) emptyList() else it.fileTree,
                    openFiles = if (cleared) emptyList() else it.openFiles,
                    activeFilePath = if (cleared) null else it.activeFilePath,
                    statusBanner = "Deleted ${meta.name}"
                )
            }
        }
    }

    fun importProjectZip(projectName: String, uri: Uri) {
        viewModelScope.launch {
            try {
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    app.projectManager.importFromZip(projectName, stream).onSuccess { meta ->
                        openProject(meta)
                        _uiState.update { it.copy(statusBanner = "Imported ${meta.name}") }
                    }.onFailure { err ->
                        _uiState.update { it.copy(statusBanner = "ZIP import blocked: ${err.message}") }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "ZIP read failed: ${e.message}") }
            }
        }
    }

    fun exportActiveProjectZip(uri: Uri) {
        val active = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            try {
                app.contentResolver.openOutputStream(uri)?.use { out ->
                    app.projectManager.exportToZip(active, out).onSuccess { count ->
                        _uiState.update { it.copy(statusBanner = "Exported $count files to ZIP") }
                    }.onFailure { err ->
                        _uiState.update { it.copy(statusBanner = "Export failed: ${err.message}") }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Export error: ${e.message}") }
            }
        }
    }

    fun openFile(relativePath: String) {
        val active = _uiState.value.activeProject ?: return
        if (_uiState.value.openFiles.any { it.relativePath == relativePath }) {
            _uiState.update { it.copy(activeFilePath = relativePath) }
            return
        }
        viewModelScope.launch {
            try {
                val text = app.projectManager.readFile(active, relativePath)
                _uiState.update { it.copy(openFiles = it.openFiles + OpenEditorFile(relativePath, text), activeFilePath = relativePath) }
            } catch (e: Exception) {
                _uiState.update { it.copy(statusBanner = "Cannot open file: ${e.message}") }
            }
        }
    }

    fun closeTab(relativePath: String) {
        _uiState.update { state ->
            val remaining = state.openFiles.filterNot { it.relativePath == relativePath }
            val nextActive = if (state.activeFilePath == relativePath) remaining.lastOrNull()?.relativePath else state.activeFilePath
            state.copy(openFiles = remaining, activeFilePath = nextActive)
        }
    }

    fun updateActiveFileContent(newText: String) {
        val path = _uiState.value.activeFilePath ?: return
        _uiState.update { state ->
            state.copy(openFiles = state.openFiles.map { if (it.relativePath == path) it.copy(content = newText, isDirty = true) else it })
        }
        if (_uiState.value.autosaveEnabled) {
            autosaveJob?.cancel()
            autosaveJob = viewModelScope.launch {
                delay(1500L)
                saveFile(path)
            }
        }
    }

    fun saveFile(relativePath: String? = _uiState.value.activeFilePath) {
        val active = _uiState.value.activeProject ?: return
        val path = relativePath ?: return
        val editorFile = _uiState.value.openFiles.firstOrNull { it.relativePath == path } ?: return
        viewModelScope.launch {
            app.projectManager.saveFile(active, path, editorFile.content).onSuccess {
                val diag = app.projectManager.runStaticChecks(active)
                _uiState.update { state ->
                    state.copy(
                        openFiles = state.openFiles.map { if (it.relativePath == path) it.copy(isDirty = false) else it },
                        diagnostics = diag
                    )
                }
            }
        }
    }

    fun replaceInActiveFile(search: String, replacement: String) {
        if (search.isEmpty()) return
        val activePath = _uiState.value.activeFilePath ?: return
        val current = _uiState.value.openFiles.firstOrNull { it.relativePath == activePath } ?: return
        updateActiveFileContent(current.content.replace(search, replacement))
    }

    fun createFileOrFolder(relativePath: String, isDirectory: Boolean) {
        val active = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            app.projectManager.createFileOrFolder(active, relativePath, isDirectory).onSuccess {
                _uiState.update { it.copy(fileTree = app.projectManager.listFiles(active)) }
                if (!isDirectory) openFile(relativePath)
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.message) }
            }
        }
    }

    fun renameOrMoveFile(fromPath: String, toPath: String) {
        val active = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            app.projectManager.renameOrMove(active, fromPath, toPath).onSuccess {
                val tree = app.projectManager.listFiles(active)
                _uiState.update { state ->
                    state.copy(
                        fileTree = tree,
                        openFiles = state.openFiles.map { if (it.relativePath == fromPath) it.copy(relativePath = toPath) else it },
                        activeFilePath = if (state.activeFilePath == fromPath) toPath else state.activeFilePath
                    )
                }
            }.onFailure { err ->
                _uiState.update { it.copy(statusBanner = err.message) }
            }
        }
    }

    fun duplicateFile(relativePath: String) {
        val active = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            app.projectManager.duplicateFile(active, relativePath).onSuccess { newPath ->
                _uiState.update { it.copy(fileTree = app.projectManager.listFiles(active)) }
                openFile(newPath)
            }
        }
    }

    fun deleteFileOrFolder(relativePath: String) {
        val active = _uiState.value.activeProject ?: return
        viewModelScope.launch {
            app.projectManager.deleteFileOrFolder(active, relativePath).onSuccess {
                closeTab(relativePath)
                _uiState.update { it.copy(fileTree = app.projectManager.listFiles(active)) }
            }
        }
    }

    fun toggleAutosave(enabled: Boolean) = _uiState.update { it.copy(autosaveEnabled = enabled) }
    fun getModelCatalog(): List<ModelSpec> = app.modelRepository.getModels()
    fun downloadModel(spec: ModelSpec) = app.modelRepository.startOneTapDownload(spec)
    fun pauseModelDownload(spec: ModelSpec) = app.modelRepository.pauseDownload(spec)
    fun cancelModelDownload(spec: ModelSpec) = app.modelRepository.cancelDownload(spec)
    fun deleteModel(spec: ModelSpec) {
        viewModelScope.launch {
            if (app.llamaEngine.state.value.loadedModelId == spec.id) app.llamaEngine.unload()
            app.modelRepository.deleteModel(spec)
        }
    }

    fun loadModel(spec: ModelSpec) {
        val file = app.modelRepository.getInstalledModelFile(spec) ?: run {
            _uiState.update { it.copy(statusBanner = "Download and verify ${spec.displayName} first") }
            return
        }
        viewModelScope.launch {
            val cfg = _uiState.value.inferenceConfig
            app.llamaEngine.loadModel(spec, file, cfg.contextLength, cfg.threads).onFailure { err ->
                _uiState.update { it.copy(statusBanner = "Model load failed: ${err.message}") }
            }
        }
    }

    fun unloadModel() { viewModelScope.launch { app.llamaEngine.unload() } }
    fun setAiMode(mode: AiAssistantMode) = _uiState.update { it.copy(aiMode = mode) }
    fun updateInferenceConfig(config: InferenceConfig) = _uiState.update { it.copy(inferenceConfig = config) }
    fun updateSystemPrompt(prompt: String) = _uiState.update { it.copy(customSystemPrompt = prompt) }
    fun toggleProjectContext(enabled: Boolean) = _uiState.update { it.copy(includeProjectContext = enabled) }
    fun clearChatHistory() = _uiState.update { it.copy(chatMessages = emptyList()) }

    fun sendAiPrompt(userText: String) {
        if (userText.isBlank() || _uiState.value.isGenerating) return
        val state = _uiState.value
        val userMsgId = "u_${System.currentTimeMillis()}"
        val assistantMsgId = "a_${System.currentTimeMillis() + 1}"

        val projectSummary = if (state.includeProjectContext && state.activeProject != null) {
            AiAppGenerator.buildProjectContextSummary(app.projectManager.getProjectDir(state.activeProject))
        } else null

        val prompt = PromptTemplates.buildQwenChatMlPrompt(
            mode = state.aiMode,
            history = state.chatMessages.map { ChatTurn(it.role, it.content) },
            userMessage = userText,
            projectContextSummary = projectSummary,
            customSystemPrompt = state.customSystemPrompt
        )

        _uiState.update {
            it.copy(
                chatMessages = it.chatMessages + AiChatMessageUi(userMsgId, "user", userText) + AiChatMessageUi(assistantMsgId, "assistant", ""),
                isGenerating = true
            )
        }

        generationJob = viewModelScope.launch {
            val acc = StringBuilder()
            try {
                app.llamaEngine.generateStream(prompt, state.inferenceConfig).collect { piece ->
                    acc.append(piece)
                    val snapshot = acc.toString()
                    _uiState.update { cur ->
                        cur.copy(chatMessages = cur.chatMessages.map { m -> if (m.id == assistantMsgId) m.copy(content = snapshot) else m })
                    }
                }
                val finalOut = acc.toString()
                val projectDir = _uiState.value.activeProject?.let { app.projectManager.getProjectDir(it) }
                val edits = AiAppGenerator.parseProposedEdits(finalOut, projectDir)
                _uiState.update { cur ->
                    cur.copy(isGenerating = false, chatMessages = cur.chatMessages.map { m -> if (m.id == assistantMsgId) m.copy(proposedEdits = edits) else m })
                }
            } catch (e: Exception) {
                _uiState.update { cur ->
                    cur.copy(
                        isGenerating = false,
                        chatMessages = cur.chatMessages.map { m ->
                            if (m.id == assistantMsgId) m.copy(content = if (acc.isEmpty()) "Error: ${e.message}" else acc.toString() + "\n\n[Stopped: ${e.message}]") else m
                        }
                    )
                }
            }
        }
    }

    fun stopGeneration() {
        app.llamaEngine.stopGeneration()
        generationJob?.cancel()
        _uiState.update { it.copy(isGenerating = false) }
    }

    fun applyAiProposedEdits(messageId: String) {
        val active = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(statusBanner = "Open or create a project first to apply AI file edits") }
            return
        }
        val msg = _uiState.value.chatMessages.firstOrNull { it.id == messageId } ?: return
        viewModelScope.launch {
            val result = AiAppGenerator.applyEditsSafely(app.projectManager.getProjectDir(active), msg.proposedEdits)
            val tree = app.projectManager.listFiles(active)
            val diag = app.projectManager.runStaticChecks(active)
            val summary = "Applied ${result.writtenFiles.size} file(s)" +
                (if (result.rejectedPaths.isNotEmpty()) "; rejected ${result.rejectedPaths.size} unsafe path(s)" else "") +
                ". Run BUILD APK to compile."
            _uiState.update { cur ->
                cur.copy(
                    fileTree = tree,
                    diagnostics = diag,
                    chatMessages = cur.chatMessages.map { if (it.id == messageId) it.copy(appliedSummary = summary) else it },
                    statusBanner = summary
                )
            }
        }
    }

    fun verifyBuildEngine() {
        viewModelScope.launch {
            _uiState.update { it.copy(engineReport = EngineVerifier(app, app.engineInstaller.activeEngineDir).verify()) }
        }
    }

    fun installEnginePackage(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isInstallingEngine = true, engineInstallMessage = "Opening engine package...") }
            try {
                app.contentResolver.openInputStream(uri)?.use { stream ->
                    app.engineInstaller.installFromZipStream(stream) { msg ->
                        _uiState.update { it.copy(engineInstallMessage = msg) }
                    }.onSuccess { report ->
                        _uiState.update { it.copy(isInstallingEngine = false, engineInstallMessage = null, engineReport = report, statusBanner = "Engine status: ${report.overallStatus.name}") }
                    }.onFailure { err ->
                        _uiState.update { it.copy(isInstallingEngine = false, engineInstallMessage = null, statusBanner = "Engine install failed: ${err.message}") }
                    }
                }
            } catch (e: Exception) {
                _uiState.update { it.copy(isInstallingEngine = false, engineInstallMessage = null, statusBanner = "Unable to read package: ${e.message}") }
            }
        }
    }

    fun setBuildVariant(variant: BuildVariant) = _uiState.update { it.copy(buildRequest = it.buildRequest.copy(variant = variant)) }
    fun setCleanBuild(clean: Boolean) = _uiState.update { it.copy(buildRequest = it.buildRequest.copy(cleanBuild = clean)) }

    fun buildActiveProjectApk() {
        val active = _uiState.value.activeProject ?: run {
            _uiState.update { it.copy(statusBanner = "Select a project first") }
            return
        }
        if (buildJob?.isActive == true) return
        BuildForegroundService.start(app, active.name)
        buildJob = viewModelScope.launch {
            try {
                app.buildEngine.buildApk(active, _uiState.value.buildRequest).collect { progress ->
                    _uiState.update { state ->
                        state.copy(
                            buildProgress = progress,
                            lastBuiltApk = progress.artifact ?: state.lastBuiltApk,
                            buildHistory = if (progress.stage == BuildStage.SUCCEEDED || progress.stage == BuildStage.FAILED) app.buildEngine.getBuildHistory() else state.buildHistory
                        )
                    }
                }
            } finally {
                BuildForegroundService.stop(app)
            }
        }
    }

    fun cancelBuild() {
        app.buildEngine.cancelActiveBuild()
        buildJob?.cancel()
        BuildForegroundService.stop(app)
        _uiState.update { it.copy(buildProgress = it.buildProgress.copy(stage = BuildStage.CANCELLED, currentTask = "Build cancelled")) }
    }

    fun installBuiltApk(artifact: ApkArtifactInfo) = app.apkInstaller.installApk(File(artifact.apkPath))
    fun openUnknownSourcesSettings() = app.startActivity(app.apkInstaller.createUnknownSourcesSettingsIntent())
}
