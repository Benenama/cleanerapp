package com.cleanerapp.ui.duplicates

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.cleanerapp.domain.DuplicateFileDetector
import com.cleanerapp.domain.DuplicateGroup
import com.cleanerapp.domain.FileSystemScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

sealed interface DuplicatesUiState {
    data object Idle : DuplicatesUiState
    data object Scanning : DuplicatesUiState
    data class Done(val groups: List<DuplicateGroup>) : DuplicatesUiState
    data class Error(val message: String) : DuplicatesUiState
}

@HiltViewModel
class DuplicatesViewModel @Inject constructor(
    private val scanner: FileSystemScanner,
    private val detector: DuplicateFileDetector
) : ViewModel() {

    private val _uiState = MutableStateFlow<DuplicatesUiState>(DuplicatesUiState.Idle)
    val uiState: StateFlow<DuplicatesUiState> = _uiState.asStateFlow()

    // Chemins cochés par l'utilisateur pour suppression
    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths.asStateFlow()

    fun startScan() {
        viewModelScope.launch {
            _uiState.value = DuplicatesUiState.Scanning
            try {
                val files = scanner.scanAll()
                val groups = detector.findDuplicates(files)
                _uiState.value = DuplicatesUiState.Done(groups)
            } catch (e: Exception) {
                _uiState.value = DuplicatesUiState.Error(e.message ?: "Erreur inconnue")
            }
        }
    }

    fun toggleSelection(path: String) {
        _selectedPaths.value = _selectedPaths.value.let {
            if (path in it) it - path else it + path
        }
    }

    fun selectAllDuplicatesExceptKept() {
        val state = _uiState.value
        if (state is DuplicatesUiState.Done) {
            _selectedPaths.value = state.groups
                .flatMap { it.duplicates }
                .map { it.path }
                .toSet()
        }
    }

    /**
     * Supprime les fichiers sélectionnés. Ne supprime jamais un fichier
     * [DuplicateGroup.keepCandidate] même s'il a été coché par erreur côté UI,
     * en filtrant explicitement sur la liste des doublons connus.
     */
    fun deleteSelected() {
        val state = _uiState.value
        if (state !is DuplicatesUiState.Done) return

        val deletablePaths = state.groups.flatMap { it.duplicates }.map { it.path }.toSet()
        val toDelete = _selectedPaths.value.intersect(deletablePaths)

        toDelete.forEach { path -> runCatching { File(path).delete() } }

        val remainingGroups = state.groups
            .map { group -> group.copy(files = group.files.filter { it.path !in toDelete }) }
            .filter { it.files.size > 1 }

        _uiState.value = DuplicatesUiState.Done(remainingGroups)
        _selectedPaths.value = emptySet()
    }
}
