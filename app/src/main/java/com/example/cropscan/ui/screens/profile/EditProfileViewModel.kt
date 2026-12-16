package com.example.cropscan.ui.screens.profile

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class EditProfileUiState(
    val name: String = "",
    val currentPhotoUrl: String = "",
    val selectedImageUri: Uri? = null,
    val isSaving: Boolean = false
)

sealed interface EditProfileEvent {
    data object NavigateBack : EditProfileEvent
    data class ShowMessage(val message: String) : EditProfileEvent
}

class EditProfileViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(EditProfileUiState())
    val uiState: StateFlow<EditProfileUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<EditProfileEvent>()
    val events: SharedFlow<EditProfileEvent> = _events.asSharedFlow()

    init {
        val user = authRepository.currentUser
        _uiState.update {
            it.copy(
                name = user?.displayName.orEmpty(),
                currentPhotoUrl = user?.photoUrl?.toString().orEmpty()
            )
        }
        viewModelScope.launch {
            val profile = authRepository.loadUserProfile()
            if (profile != null) {
                _uiState.update { current ->
                    current.copy(
                        name = profile.name.ifBlank { current.name },
                        currentPhotoUrl = profile.profilePicUrl.ifBlank { current.currentPhotoUrl }
                    )
                }
            }
        }
    }

    fun onNameChange(value: String) {
        _uiState.update { it.copy(name = value) }
    }

    fun onImageSelected(uri: Uri?) {
        if (uri != null) {
            _uiState.update { it.copy(selectedImageUri = uri) }
        }
    }

    fun saveProfile() {
        val trimmedName = _uiState.value.name.trim()
        if (trimmedName.isEmpty()) {
            viewModelScope.launch {
                _events.emit(EditProfileEvent.ShowMessage("This field is required."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true) }
            when (
                val result = authRepository.updateProfile(
                    name = trimmedName,
                    photoUri = _uiState.value.selectedImageUri
                )
            ) {
                is AuthRepository.UpdateProfileResult.Success -> {
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(EditProfileEvent.NavigateBack)
                }
                is AuthRepository.UpdateProfileResult.Error -> {
                    _uiState.update { it.copy(isSaving = false) }
                    _events.emit(EditProfileEvent.ShowMessage(result.message))
                }
            }
        }
    }
}
