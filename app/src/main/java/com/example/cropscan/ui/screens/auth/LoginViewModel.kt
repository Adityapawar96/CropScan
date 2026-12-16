package com.example.cropscan.ui.screens.auth

import android.content.Intent
import android.util.Patterns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.remote.AuthOutcome
import com.example.cropscan.data.repository.AuthRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val isLoading: Boolean = false
)

sealed interface LoginEvent {
    data object NavigateToHome : LoginEvent
    data class ShowMessage(val message: String) : LoginEvent
}

class LoginViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<LoginEvent>()
    val events: SharedFlow<LoginEvent> = _events.asSharedFlow()

    init {
        if (authRepository.currentUser != null) {
            viewModelScope.launch { _events.emit(LoginEvent.NavigateToHome) }
        }
    }

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun getGoogleSignInIntent(): Intent = authRepository.getGoogleSignInIntent()

    fun setGoogleSignInLoading(loading: Boolean) {
        _uiState.update { it.copy(isLoading = loading) }
    }

    fun loginWithEmail() {
        val email = _uiState.value.email.trim()
        val password = _uiState.value.password.trim()

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emitMessage("Enter a valid email address.")
            return
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            emitMessage("Password must be at least 8 characters.")
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val outcome = authRepository.loginWithEmail(email, password)) {
                is AuthOutcome.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(LoginEvent.NavigateToHome)
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(LoginEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    fun handleGoogleSignInResult(data: Intent?) {
        if (data == null) {
            _uiState.update { it.copy(isLoading = false) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            when (val outcome = authRepository.handleGoogleSignInResult(data)) {
                is AuthOutcome.Success -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(LoginEvent.NavigateToHome)
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(isLoading = false) }
                    _events.emit(LoginEvent.ShowMessage(outcome.message))
                }
            }
        }
    }

    private fun emitMessage(message: String) {
        viewModelScope.launch { _events.emit(LoginEvent.ShowMessage(message)) }
    }

    companion object {
        private const val MIN_PASSWORD_LENGTH = 8
    }
}
