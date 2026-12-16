package com.example.cropscan.ui.screens.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.repository.AuthRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class SplashDestination {
    Home,
    Login
}

data class SplashUiState(
    val isReady: Boolean = false,
    val destination: SplashDestination? = null
)

class SplashViewModel(
    private val authRepository: AuthRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(SplashUiState())
    val uiState: StateFlow<SplashUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            delay(SPLASH_DELAY_MS)
            val destination = if (authRepository.currentUser != null) {
                SplashDestination.Home
            } else {
                SplashDestination.Login
            }
            _uiState.value = SplashUiState(
                isReady = true,
                destination = destination
            )
        }
    }

    companion object {
        private const val SPLASH_DELAY_MS = 1_800L
    }
}
