package com.example.cropscan.ui.screens.scan

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScanUiState(
    val hasCameraPermission: Boolean = false,
    val isCameraReady: Boolean = false,
    val isCapturing: Boolean = false,
    val previewImageUri: Uri? = null
)

sealed interface ScanEvent {
    data class NavigateToResult(val imageUri: String) : ScanEvent
    data class ShowMessage(val message: String) : ScanEvent
}

class ScanViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ScanUiState())
    val uiState: StateFlow<ScanUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ScanEvent>()
    val events: SharedFlow<ScanEvent> = _events.asSharedFlow()

    fun setCameraPermission(granted: Boolean) {
        _uiState.update { it.copy(hasCameraPermission = granted) }
    }

    fun setCameraReady(ready: Boolean) {
        _uiState.update { it.copy(isCameraReady = ready) }
    }

    fun setCapturing(capturing: Boolean) {
        _uiState.update { it.copy(isCapturing = capturing) }
    }

    fun clearPreview() {
        _uiState.update { it.copy(previewImageUri = null, isCapturing = false) }
    }

    fun onImageSelected(uri: Uri) {
        _uiState.update { it.copy(previewImageUri = uri, isCapturing = false) }
        viewModelScope.launch {
            _events.emit(ScanEvent.NavigateToResult(uri.toString()))
        }
    }

    fun onError(message: String) {
        _uiState.update { it.copy(isCapturing = false) }
        viewModelScope.launch {
            _events.emit(ScanEvent.ShowMessage(message))
        }
    }
}
