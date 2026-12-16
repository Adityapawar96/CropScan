package com.example.cropscan.ui.screens.encyclopedia

import androidx.lifecycle.ViewModel
import com.example.cropscan.data.model.DiseaseInfo
import com.example.cropscan.data.repository.EncyclopediaRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class EncyclopediaUiState(
    val plantFilter: String? = null,
    val searchQuery: String = "",
    val diseases: List<DiseaseInfo> = emptyList(),
    val expandedIds: Set<String> = emptySet()
)

class EncyclopediaViewModel(
    private val encyclopediaRepository: EncyclopediaRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        EncyclopediaUiState(diseases = encyclopediaRepository.getDiseases())
    )
    val uiState: StateFlow<EncyclopediaUiState> = _uiState.asStateFlow()

    fun setPlantFilter(plantName: String?) {
        _uiState.update { current ->
            val normalized = plantName?.takeIf { it.isNotBlank() }
            current.copy(
                plantFilter = normalized,
                diseases = filterDiseases(normalized, current.searchQuery)
            )
        }
    }

    fun onSearchQueryChange(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                diseases = filterDiseases(current.plantFilter, query)
            )
        }
    }

    fun toggleExpanded(diseaseId: String) {
        _uiState.update { current ->
            val updated = current.expandedIds.toMutableSet()
            if (!updated.add(diseaseId)) {
                updated.remove(diseaseId)
            }
            current.copy(expandedIds = updated)
        }
    }

    private fun filterDiseases(plantFilter: String?, query: String): List<DiseaseInfo> {
        val base = encyclopediaRepository.getDiseases(plantFilter)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return base
        return base.filter {
            it.name.contains(trimmed, ignoreCase = true) ||
                it.description.contains(trimmed, ignoreCase = true) ||
                it.treatment.contains(trimmed, ignoreCase = true)
        }
    }
}
