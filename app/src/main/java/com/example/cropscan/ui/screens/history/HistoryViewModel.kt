package com.example.cropscan.ui.screens.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.repository.ScanRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class HistoryUiState(
    val records: List<ScanRecord> = emptyList(),
    val isLoading: Boolean = true,
    val isRefreshing: Boolean = false,
    val undoCount: Int = 0
)

sealed interface HistoryEvent {
    data class ShowUndoDelete(val recordId: Long) : HistoryEvent
    data class ShowMessage(val message: String) : HistoryEvent
}

class HistoryViewModel(
    private val scanRepository: ScanRepository
) : ViewModel() {

    private val isRefreshing = MutableStateFlow(false)
    private val pendingDeleteIds = MutableStateFlow<Set<Long>>(emptySet())
    private val undoCount = MutableStateFlow(0)
    private val commitScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val uiState: StateFlow<HistoryUiState> = combine(
        scanRepository.observeAllScans(),
        isRefreshing,
        pendingDeleteIds,
        undoCount
    ) { records, refreshing, pendingIds, restoredTick ->
        HistoryUiState(
            records = if (pendingIds.isEmpty()) records else records.filterNot { it.id in pendingIds },
            isLoading = false,
            isRefreshing = refreshing,
            undoCount = restoredTick
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HistoryUiState(isLoading = true)
    )

    private val _events = MutableSharedFlow<HistoryEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<HistoryEvent> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            scanRepository.syncUnsyncedScans()
        }
    }

    fun deleteScan(record: ScanRecord) {
        if (record.id in pendingDeleteIds.value) return
        pendingDeleteIds.update { it + record.id }
        _events.tryEmit(HistoryEvent.ShowUndoDelete(record.id))
    }

    fun undoDelete(recordId: Long) {
        if (recordId in pendingDeleteIds.value) {
            pendingDeleteIds.update { it - recordId }
            undoCount.update { it + 1 }
        }
    }

    fun commitDelete(recordId: Long) {
        if (recordId !in pendingDeleteIds.value) return
        pendingDeleteIds.update { it - recordId }
        commitScope.launch {
            scanRepository.deleteById(recordId)
        }
    }

    fun flushPendingDeletes() {
        val ids = pendingDeleteIds.value
        if (ids.isEmpty()) return
        pendingDeleteIds.value = emptySet()
        commitScope.launch {
            ids.forEach { scanRepository.deleteById(it) }
        }
    }

    override fun onCleared() {
        flushPendingDeletes()
        super.onCleared()
    }

    fun clearAll() {
        pendingDeleteIds.value = emptySet()
        viewModelScope.launch {
            scanRepository.deleteAll()
            _events.tryEmit(HistoryEvent.ShowMessage("History cleared"))
        }
    }

    fun deleteMultiple(ids: Set<Long>) {
        if (ids.isEmpty()) return
        pendingDeleteIds.update { it - ids }
        viewModelScope.launch {
            ids.forEach { scanRepository.deleteById(it) }
            _events.tryEmit(HistoryEvent.ShowMessage("${ids.size} deleted"))
        }
    }

    fun refresh() {
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                kotlinx.coroutines.withTimeoutOrNull(6_000L) {
                    scanRepository.syncUnsyncedScans()
                }
                delay(350L)
            } finally {
                isRefreshing.value = false
            }
        }
    }
}
