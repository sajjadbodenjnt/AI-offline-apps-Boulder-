package com.droidforge.ai.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.droidforge.ai.core.common.DiagnosticLogEntry
import com.droidforge.ai.ui.MainUiState
import java.util.Locale

@Composable
fun SettingsScreen(
    uiState: MainUiState,
    logs: List<DiagnosticLogEntry>,
    onOpenModelCenter: () -> Unit,
    onToggleAutosave: (Boolean) -> Unit,
    onRefreshDiagnostics: () -> Unit,
    onOpenUnknownSources: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text("Settings & Hardware Diagnostics", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Device Hardware Profile", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    val hw = uiState.hardware
                    if (hw != null) {
                        Text("Primary ABI: ${hw.primaryAbi} (Supported: ${hw.supportedAbis.joinToString()})", style = MaterialTheme.typography.bodySmall)
                        Text(
                            text = String.format(
                                Locale.US,
                                "RAM: %.2f GiB available / %.2f GiB total (lowMemory=%s)",
                                hw.availableRamGb, hw.totalRamGb, hw.lowMemory
                            ),
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "CPU Cores: ${hw.cpuCores} • Recommended Threads: ${hw.recommendedThreads} • Context: ${hw.recommendedContextLength}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onOpenModelCenter, modifier = Modifier.weight(1f)) {
                            Text("AI Model Center")
                        }
                        OutlinedButton(onClick = onOpenUnknownSources, modifier = Modifier.weight(1f)) {
                            Text("Install Permission")
                        }
                    }
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Editor & Offline Engine", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = uiState.autosaveEnabled, onCheckedChange = onToggleAutosave)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Autosave edited files every 1.5 seconds", style = MaterialTheme.typography.bodySmall)
                    }
                    OutlinedButton(onClick = onRefreshDiagnostics) {
                        Text("Re-run Hardware & Engine Self-Check")
                    }
                }
            }
        }

        item {
            Text("Application Diagnostic Logs (${logs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
        }

        items(logs.takeLast(40).reversed()) { entry ->
            Text(
                text = "[${entry.level}] ${entry.tag}: ${entry.message}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
