package com.droidforge.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidforge.ai.core.ai.AiAssistantMode
import com.droidforge.ai.core.ai.InferenceConfig
import com.droidforge.ai.core.ai.ModelRuntimeState
import com.droidforge.ai.core.ai.ModelRuntimeStatus
import com.droidforge.ai.core.model.DownloadPhase
import com.droidforge.ai.core.model.ModelDownloadProgress
import com.droidforge.ai.core.model.ModelSpec
import com.droidforge.ai.ui.AiChatMessageUi
import com.droidforge.ai.ui.MainUiState
import java.util.Locale

@Composable
fun AiAssistantScreen(
    uiState: MainUiState,
    runtimeState: ModelRuntimeState,
    onSelectMode: (AiAssistantMode) -> Unit,
    onSendPrompt: (String) -> Unit,
    onStopGeneration: () -> Unit,
    onApplyEdits: (String) -> Unit,
    onClearChat: () -> Unit,
    onToggleProjectContext: (Boolean) -> Unit,
    onUpdateInferenceConfig: (InferenceConfig) -> Unit,
    onUpdateSystemPrompt: (String) -> Unit,
    onOpenModelCenter: () -> Unit
) {
    var inputText by remember { mutableStateOf("") }
    var showInferenceDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        // Status & Controls Header
        Surface(color = MaterialTheme.colorScheme.surface) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = runtimeState.loadedModelName ?: "No GGUF Model Loaded",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when (runtimeState.status) {
                                ModelRuntimeStatus.READY -> "Offline llama.cpp ready • ctx ${runtimeState.contextLength} • ${runtimeState.threads} threads"
                                ModelRuntimeStatus.GENERATING -> "Streaming tokens locally on device..."
                                ModelRuntimeStatus.LOADING -> "Loading GGUF weights into RAM..."
                                ModelRuntimeStatus.ERROR -> runtimeState.errorMessage ?: "Native inference error"
                                ModelRuntimeStatus.UNLOADED -> "Open AI Model Center to download or load Qwen2.5"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(onClick = onOpenModelCenter) { Text("Models") }
                    IconButton(onClick = { showInferenceDialog = true }) {
                        Icon(Icons.Default.Tune, contentDescription = "Sampling & System Prompt")
                    }
                    IconButton(onClick = onClearChat) {
                        Icon(Icons.Default.Delete, contentDescription = "Clear conversation")
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AiAssistantMode.entries.forEach { mode ->
                        FilterChip(
                            selected = uiState.aiMode == mode,
                            onClick = { onSelectMode(mode) },
                            label = { Text(mode.title) }
                        )
                    }
                }
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        // Messages List
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (uiState.chatMessages.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Offline Android Coding Assistant",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Describe an Android app or ask for Kotlin/Compose changes. In App Architect or Code Gen mode, DroidForgeAI parses <droidforge_file path=\"...\"> blocks so you can review and apply them safely to your active project.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = {
                                    inputText = "Create a professional calculator Android app with dark mode, history tape, and modern Material 3 UI."
                                }
                            ) {
                                Text("Use Sample Calculator Prompt")
                            }
                        }
                    }
                }
            } else {
                items(uiState.chatMessages, key = { it.id }) { msg ->
                    ChatMessageCard(
                        message = msg,
                        hasActiveProject = uiState.activeProject != null,
                        onApplyEdits = { onApplyEdits(msg.id) }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        // Prompt Input Bar
        Surface(color = MaterialTheme.colorScheme.surface) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Ask Qwen2.5 offline...") },
                    maxLines = 4,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                if (uiState.isGenerating) {
                    Button(onClick = onStopGeneration) {
                        Icon(Icons.Default.Stop, contentDescription = "Stop")
                    }
                } else {
                    Button(
                        onClick = {
                            val prompt = inputText.trim()
                            if (prompt.isNotEmpty()) {
                                inputText = ""
                                onSendPrompt(prompt)
                            }
                        },
                        enabled = inputText.isNotBlank() && runtimeState.status == ModelRuntimeStatus.READY
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }

    if (showInferenceDialog) {
        InferenceSettingsDialog(
            config = uiState.inferenceConfig,
            customSystemPrompt = uiState.customSystemPrompt,
            includeProjectContext = uiState.includeProjectContext,
            onDismiss = { showInferenceDialog = false },
            onSave = { cfg, sysPrompt, includeCtx ->
                showInferenceDialog = false
                onUpdateInferenceConfig(cfg)
                onUpdateSystemPrompt(sysPrompt)
                onToggleProjectContext(includeCtx)
            }
        )
    }
}

@Composable
private fun ChatMessageCard(
    message: AiChatMessageUi,
    hasActiveProject: Boolean,
    onApplyEdits: () -> Unit
) {
    val isUser = message.role == "user"
    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f) else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                text = if (isUser) "YOU" else "DROIDFORGE AI",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.secondary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message.content.ifEmpty { "..." },
                style = MaterialTheme.typography.bodySmall,
                fontFamily = if (!isUser && message.content.contains("<droidforge_file")) FontFamily.Monospace else FontFamily.Default
            )

            if (message.proposedEdits.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                        Text(
                            text = "Proposed File Changes (${message.proposedEdits.size}):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        message.proposedEdits.forEach { edit ->
                            Text(
                                text = "• ${edit.relativePath} (${edit.content.length} chars)",
                                style = MaterialTheme.typography.bodySmall,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        if (message.appliedSummary != null) {
                            Text(
                                text = message.appliedSummary,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color(0xFF10B981)
                            )
                        } else {
                            Button(onClick = onApplyEdits, enabled = hasActiveProject) {
                                Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (hasActiveProject) "Apply Changes to Project" else "Open Project to Apply")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiModelCenterScreen(
    models: List<ModelSpec>,
    downloads: Map<String, ModelDownloadProgress>,
    runtimeState: ModelRuntimeState,
    availableStorageBytes: Long,
    onBack: () -> Unit,
    onDownload: (ModelSpec) -> Unit,
    onPause: (ModelSpec) -> Unit,
    onCancel: (ModelSpec) -> Unit,
    onDelete: (ModelSpec) -> Unit,
    onLoad: (ModelSpec) -> Unit,
    onUnload: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("AI Model Center", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = String.format(
                            Locale.US,
                            "Free internal storage: %.2f GiB • Resumable HTTP Range + SHA-256 verified",
                            availableStorageBytes / (1024.0 * 1024.0 * 1024.0)
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                TextButton(onClick = onBack) { Text("Back") }
            }
        }

        items(models, key = { it.id }) { spec ->
            val progress = downloads[spec.id] ?: ModelDownloadProgress(modelId = spec.id, totalBytes = spec.expectedBytes)
            val isLoaded = runtimeState.loadedModelId == spec.id &&
                (runtimeState.status == ModelRuntimeStatus.READY || runtimeState.status == ModelRuntimeStatus.GENERATING)

            ModelSpecCard(
                spec = spec,
                progress = progress,
                isLoaded = isLoaded,
                isLoading = runtimeState.loadedModelId == spec.id && runtimeState.status == ModelRuntimeStatus.LOADING,
                onDownload = { onDownload(spec) },
                onPause = { onPause(spec) },
                onCancel = { onCancel(spec) },
                onDelete = { onDelete(spec) },
                onLoad = { onLoad(spec) },
                onUnload = onUnload
            )
        }
    }
}

@Composable
private fun ModelSpecCard(
    spec: ModelSpec,
    progress: ModelDownloadProgress,
    isLoaded: Boolean,
    isLoading: Boolean,
    onDownload: () -> Unit,
    onPause: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit,
    onLoad: () -> Unit,
    onUnload: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, if (isLoaded) Color(0xFF10B981) else MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(spec.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "${spec.parameterCount} • ${spec.quantization} • ${formatGiB(spec.expectedBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                if (progress.phase == DownloadPhase.INSTALLED) {
                    Icon(Icons.Default.CheckCircle, contentDescription = "Verified", tint = Color(0xFF10B981))
                }
            }

            Text(spec.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f), shape = RoundedCornerShape(6.dp)) {
                Column(modifier = Modifier.fillMaxWidth().padding(10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Source: ${spec.sourceRepo}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                    Text("License: ${spec.licenseName}", style = MaterialTheme.typography.labelSmall)
                    Text("SHA-256: ${spec.sha256}", style = MaterialTheme.typography.labelSmall, fontFamily = FontFamily.Monospace)
                }
            }

            if (progress.phase == DownloadPhase.DOWNLOADING || progress.phase == DownloadPhase.PAUSED || progress.phase == DownloadPhase.VERIFYING_SHA256) {
                LinearProgressIndicator(
                    progress = { progress.progressFraction },
                    modifier = Modifier.fillMaxWidth()
                )
                val speedMbps = progress.bytesPerSecond / (1024.0 * 1024.0)
                val etaText = if (progress.etaSeconds >= 0) "${progress.etaSeconds}s ETA" else "--"
                Text(
                    text = "${progress.phase.name}: ${progress.progressPercent}% (${formatGiB(progress.downloadedBytes)} / ${formatGiB(progress.totalBytes)}) • ${String.format(Locale.US, "%.2f", speedMbps)} MB/s • $etaText",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = FontFamily.Monospace
                )
            }

            progress.errorMessage?.let { err ->
                Text(text = err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                when (progress.phase) {
                    DownloadPhase.IDLE, DownloadPhase.FAILED -> {
                        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
                            Icon(if (progress.phase == DownloadPhase.FAILED) Icons.Default.Refresh else Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (progress.phase == DownloadPhase.FAILED) "Retry Download" else "Download Model")
                        }
                    }
                    DownloadPhase.CHECKING_STORAGE, DownloadPhase.DOWNLOADING, DownloadPhase.VERIFYING_SHA256 -> {
                        OutlinedButton(onClick = onPause, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pause")
                        }
                        OutlinedButton(onClick = onCancel) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Cancel")
                        }
                    }
                    DownloadPhase.PAUSED -> {
                        Button(onClick = onDownload, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Resume (${progress.progressPercent}%)")
                        }
                        OutlinedButton(onClick = onCancel) { Text("Cancel") }
                    }
                    DownloadPhase.INSTALLED -> {
                        if (isLoaded) {
                            OutlinedButton(onClick = onUnload, modifier = Modifier.weight(1f)) {
                                Text("Unload Model")
                            }
                        } else {
                            Button(onClick = onLoad, enabled = !isLoading, modifier = Modifier.weight(1f)) {
                                Text(if (isLoading) "Loading..." else "Load Model")
                            }
                        }
                        OutlinedButton(onClick = onDelete) {
                            Icon(Icons.Default.Delete, contentDescription = "Delete model", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InferenceSettingsDialog(
    config: InferenceConfig,
    customSystemPrompt: String,
    includeProjectContext: Boolean,
    onDismiss: () -> Unit,
    onSave: (InferenceConfig, String, Boolean) -> Unit
) {
    var temp by remember { mutableStateOf(config.temperature) }
    var maxTokens by remember { mutableStateOf(config.maxTokens.toFloat()) }
    var ctxLen by remember { mutableStateOf(config.contextLength.toFloat()) }
    var threads by remember { mutableStateOf(config.threads.toFloat()) }
    var sysPrompt by remember { mutableStateOf(customSystemPrompt) }
    var includeCtx by remember { mutableStateOf(includeProjectContext) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Inference & Prompt Controls") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Temperature: ${String.format(Locale.US, "%.2f", temp)}", style = MaterialTheme.typography.labelMedium)
                Slider(value = temp, onValueChange = { temp = it }, valueRange = 0.0f..1.0f)

                Text("Max Tokens: ${maxTokens.toInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = maxTokens, onValueChange = { maxTokens = it }, valueRange = 128f..2048f)

                Text("Context Length: ${ctxLen.toInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = ctxLen, onValueChange = { ctxLen = it }, valueRange = 512f..4096f)

                Text("CPU Threads: ${threads.toInt()}", style = MaterialTheme.typography.labelMedium)
                Slider(value = threads, onValueChange = { threads = it }, valueRange = 1f..8f)

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = includeCtx, onCheckedChange = { includeCtx = it })
                    Text("Include active project context", style = MaterialTheme.typography.bodySmall)
                }

                OutlinedTextField(
                    value = sysPrompt,
                    onValueChange = { sysPrompt = it },
                    label = { Text("Custom System Instructions (Optional)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    config.copy(
                        temperature = temp,
                        maxTokens = maxTokens.toInt(),
                        contextLength = ctxLen.toInt(),
                        threads = threads.toInt()
                    ),
                    sysPrompt,
                    includeCtx
                )
            }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

private fun formatGiB(bytes: Long): String =
    String.format(Locale.US, "%.2f GiB", bytes / (1024.0 * 1024.0 * 1024.0))
