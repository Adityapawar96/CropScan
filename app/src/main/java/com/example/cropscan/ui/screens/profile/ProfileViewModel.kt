package com.example.cropscan.ui.screens.profile

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.repository.AuthRepository
import com.example.cropscan.data.repository.ScanRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val name: String = "Farmer",
    val email: String = "",
    val photoUrl: String = "",
    val totalScans: Int = 0,
    val isLoading: Boolean = true,
    val isSendingResetEmail: Boolean = false,
    val showResetPasswordDialog: Boolean = false
)

sealed interface ProfileEvent {
    data object NavigateToLogin : ProfileEvent
    data class ShowMessage(val message: String) : ProfileEvent
}

class ProfileViewModel(
    private val authRepository: AuthRepository,
    scanRepository: ScanRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(ProfileUiState())
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ProfileEvent>()
    val events: SharedFlow<ProfileEvent> = _events.asSharedFlow()

    init {
        scanRepository.observeStats()
            .onEach { stats -> _uiState.update { it.copy(totalScans = stats.totalScans) } }
            .launchIn(viewModelScope)
        loadProfile()
    }

    fun loadProfile() {
        val user = authRepository.currentUser
        if (user == null) {
            viewModelScope.launch { _events.emit(ProfileEvent.NavigateToLogin) }
            return
        }

        _uiState.update {
            it.copy(
                name = user.displayName?.takeIf { n -> n.isNotBlank() } ?: "Farmer",
                email = user.email.orEmpty(),
                photoUrl = user.photoUrl?.toString().orEmpty(),
                isLoading = true
            )
        }

        viewModelScope.launch {
            val profile = authRepository.loadUserProfile()
            _uiState.update { current ->
                current.copy(
                    name = profile?.name?.takeIf { it.isNotBlank() } ?: current.name,
                    email = profile?.email?.takeIf { it.isNotBlank() } ?: current.email,
                    photoUrl = profile?.profilePicUrl?.takeIf { it.isNotBlank() } ?: current.photoUrl,
                    isLoading = false
                )
            }
        }
    }

    fun requestPasswordReset() {
        val email = _uiState.value.email
        if (email.isBlank()) {
            emitMessage("Failed to send email: Email unavailable")
            return
        }
        _uiState.update { it.copy(showResetPasswordDialog = true) }
    }

    fun dismissResetPasswordDialog() {
        _uiState.update { it.copy(showResetPasswordDialog = false) }
    }

    fun sendPasswordResetEmail() {
        val email = _uiState.value.email
        _uiState.update { it.copy(showResetPasswordDialog = false) }
        if (email.isBlank()) {
            emitMessage("Failed to send email: Email unavailable")
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSendingResetEmail = true) }
            when (val outcome = authRepository.sendPasswordResetEmail(email)) {
                is com.example.cropscan.data.remote.AuthOutcome.Success ->
                    emitMessage("Reset link sent to $email. Check your inbox!")
                is com.example.cropscan.data.remote.AuthOutcome.Error ->
                    emitMessage("Failed to send email: ${outcome.message}")
            }
            _uiState.update { it.copy(isSendingResetEmail = false) }
        }
    }

    fun logout() {
        authRepository.logout()
        viewModelScope.launch {
            _events.emit(ProfileEvent.NavigateToLogin)
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch { _events.emit(ProfileEvent.ShowMessage(message)) }
    }
}
