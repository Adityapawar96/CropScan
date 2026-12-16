package com.example.cropscan.ui.screens.auth

import android.net.Uri
import android.util.Patterns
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

data class RegisterUiState(
    val name: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val selectedImageUri: Uri? = null,
    val passwordVisible: Boolean = false,
    val confirmPasswordVisible: Boolean = false,
    val isLoading: Boolean = false
)

sealed interface RegisterEvent {
    data object NavigateToHome : RegisterEvent
    data class ShowMessage(val message: String) : RegisterEvent
}

class RegisterViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<RegisterEvent>()
    val events: SharedFlow<RegisterEvent> = _events.asSharedFlow()

    fun onNameChange(value: String) = _uiState.update { it.copy(name = value) }
    fun onEmailChange(value: String) = _uiState.update { it.copy(email = value) }
    fun onPasswordChange(value: String) = _uiState.update { it.copy(password = value) }
    fun onConfirmPasswordChange(value: String) = _uiState.update { it.copy(confirmPassword = value) }
    fun onImageSelected(uri: Uri?) = _uiState.update { it.copy(selectedImageUri = uri) }

    fun togglePasswordVisibility() =
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }

    fun toggleConfirmPasswordVisibility() =
        _uiState.update { it.copy(confirmPasswordVisible = !it.confirmPasswordVisible) }

    fun register() {
        val state = _uiState.value
        val name = state.name.trim()
        val email = state.email.trim()
        val password = state.password.trim()
        val confirmPassword = state.confirmPassword.trim()

        if (name.isEmpty()) {
            emitMessage("This field is required.")
            return
        }
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emitMessage("Enter a valid email address.")
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            emitMessage("Password must be at least 8 characters.")
            return
        }
        if (password != confirmPassword) {
            emitMessage("Passwords do not match.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val result = authRepository.register(name, email, password, state.selectedImageUri)) {
                is AuthRepository.RegistrationResult.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(RegisterEvent.NavigateToHome)
                }
                is AuthRepository.RegistrationResult.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(RegisterEvent.ShowMessage(result.message))
                }
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch { _events.emit(RegisterEvent.ShowMessage(message)) }
    }

    companion object {
        private const val MIN_PASSWORD_LENGTH = 8
    }
}
