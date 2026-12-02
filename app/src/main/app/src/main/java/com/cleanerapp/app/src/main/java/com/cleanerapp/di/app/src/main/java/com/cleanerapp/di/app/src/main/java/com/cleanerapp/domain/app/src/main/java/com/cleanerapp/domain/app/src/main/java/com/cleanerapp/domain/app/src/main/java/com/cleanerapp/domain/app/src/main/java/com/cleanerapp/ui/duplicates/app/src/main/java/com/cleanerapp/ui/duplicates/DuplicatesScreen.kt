package com.cleanerapp.ui.duplicates

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.cleanerapp.domain.DuplicateGroup

@Composable
fun DuplicatesScreen(viewModel: DuplicatesViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val selectedPaths by viewModel.selectedPaths.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (uiState is DuplicatesUiState.Idle) viewModel.startScan()
    }

    Scaffold(
        bottomBar = {
            if (uiState is DuplicatesUiState.Done && selectedPaths.isNotEmpty()) {
                BottomAppBar {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${selectedPaths.size} fichier(s) sélectionné(s)")
                        Button(onClick = { viewModel.deleteSelected() }) {
                            Text("Supprimer")
                        }
                    }
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding).fillMaxSize()) {
            when (val state = uiState) {
                is DuplicatesUiState.Idle, is DuplicatesUiState.Scanning -> {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text("Analyse des fichiers en cours…")
                    }
                }

                is DuplicatesUiState.Error -> {
                    Text(
                        "Erreur : ${state.message}",
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    )
                }

                is DuplicatesUiState.Done -> {
                    if (state.groups.isEmpty()) {
                        Text(
                            "Aucun doublon trouvé 🎉",
                            modifier = Modifier.align(Alignment.Center)
                        )
                    } else {
                        Column(Modifier.fillMaxSize()) {
                            val totalWasted = state.groups.sumOf { it.wastedBytes }
                            Text(
                                text = "Espace récupérable : ${formatBytes(totalWasted)}",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(16.dp)
                            )
                            TextButton(
                                onClick = { viewModel.selectAllDuplicatesExceptKept() },
                                modifier = Modifier.padding(horizontal = 16.dp)
                            ) {
                                Text("Tout sélectionner (garde le plus ancien de chaque groupe)")
                            }
                            LazyColumn(modifier = Modifier.weight(1f)) {
                                items(state.groups) { group ->
                                    DuplicateGroupCard(
                                        group = group,
                                        selectedPaths = selectedPaths,
                                        onToggle = viewModel::toggleSelection
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroup,
    selectedPaths: Set<String>,
    onToggle: (String) -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
        Column(Modifier.padding(12.dp)) {
            Text(
                text = "${group.files.size} copies · ${formatBytes(group.wastedBytes)} gaspillés",
                style = MaterialTheme.typography.labelLarge
            )
            Spacer(Modifier.height(4.dp))
            group.files.forEach { file ->
                val isKeep = file.path == group.keepCandidate.path
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
                ) {
                    Checkbox(
                        checked = selectedPaths.contains(file.path),
                        enabled = !isKeep,
                        onCheckedChange = { onToggle(file.path) }
                    )
                    Column(Modifier.weight(1f)) {
                        Text(file.name, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = if (isKeep) "Conservé (original)" else file.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isKeep) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    val units = listOf("o", "Ko", "Mo", "Go")
    var value = bytes.toDouble()
    var unitIndex = 0
    while (value >= 1024 && unitIndex < units.lastIndex) {
        value /= 1024
        unitIndex++
    }
    return "%.1f %s".format(value, units[unitIndex])
}
