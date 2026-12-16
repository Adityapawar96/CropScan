package com.example.cropscan.ui.screens.auth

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

data class ForgotPasswordUiState(
    val email: String = "",
    val isSending: Boolean = false,
    val emailSent: Boolean = false
)

sealed interface ForgotPasswordEvent {
    data class ShowMessage(val message: String) : ForgotPasswordEvent
}

class ForgotPasswordViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ForgotPasswordUiState(email = authRepository.currentUser?.email.orEmpty())
    )
    val uiState: StateFlow<ForgotPasswordUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<ForgotPasswordEvent>()
    val events: SharedFlow<ForgotPasswordEvent> = _events.asSharedFlow()

    fun onEmailChange(value: String) {
        _uiState.update { it.copy(email = value, emailSent = false) }
    }

    fun sendResetLink() {
        val email = _uiState.value.email.trim()
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            viewModelScope.launch {
                _events.emit(ForgotPasswordEvent.ShowMessage("Enter a valid email address."))
            }
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSending = true) }
            when (val outcome = authRepository.sendPasswordResetEmail(email)) {
                is AuthOutcome.Success -> {
                    _uiState.update { it.copy(isSending = false, emailSent = true) }
                    _events.emit(ForgotPasswordEvent.ShowMessage("Reset link sent to your email."))
                }
                is AuthOutcome.Error -> {
                    _uiState.update { it.copy(isSending = false, emailSent = false) }
                    _events.emit(ForgotPasswordEvent.ShowMessage(outcome.message))
                }
            }
        }
    }
}
