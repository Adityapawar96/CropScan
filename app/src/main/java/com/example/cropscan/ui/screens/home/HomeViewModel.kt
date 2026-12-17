package com.example.cropscan.ui.screens.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.cropscan.data.local.ScanRecord
import com.example.cropscan.data.model.PlantInfo
import com.example.cropscan.data.model.ScanStats
import com.example.cropscan.data.model.WeatherData
import com.example.cropscan.data.repository.AuthRepository
import com.example.cropscan.data.repository.EncyclopediaRepository
import com.example.cropscan.data.repository.ScanRepository
import com.example.cropscan.data.repository.WeatherRepository
import com.example.cropscan.util.NetworkMonitor
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface WeatherUiState {
    data object Loading : WeatherUiState
    data class Success(val data: WeatherData) : WeatherUiState
    data object PermissionRequired : WeatherUiState
    data class Error(val message: String) : WeatherUiState
}

data class HomeUiState(
    val userName: String = "Farmer",
    val photoUrl: String = "",
    val isOnline: Boolean = true,
    val isRefreshing: Boolean = false,
    val stats: ScanStats = ScanStats(),
    val plants: List<PlantInfo> = emptyList(),
    val recentScans: List<ScanRecord> = emptyList(),
    val weather: WeatherUiState = WeatherUiState.Loading
)

class HomeViewModel(
    private val authRepository: AuthRepository,
    private val scanRepository: ScanRepository,
    private val weatherRepository: WeatherRepository,
    encyclopediaRepository: EncyclopediaRepository,
    private val networkMonitor: NetworkMonitor
) : ViewModel() {

    private val weatherState = MutableStateFlow<WeatherUiState>(
        weatherRepository.cachedWeather?.let { WeatherUiState.Success(it) }
            ?: WeatherUiState.Loading
    )

    private val userName = MutableStateFlow(resolveUserName())
    private val photoUrl = MutableStateFlow(resolvePhotoUrl())
    private val isRefreshing = MutableStateFlow(false)
    private val plants = encyclopediaRepository.getPlants()

    val uiState: StateFlow<HomeUiState> = combine(
        userName,
        photoUrl,
        networkMonitor.observeIsOnline(),
        isRefreshing,
        scanRepository.observeStats(),
        scanRepository.observeRecentScans(limit = 5),
        weatherState
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        HomeUiState(
            userName = values[0] as String,
            photoUrl = values[1] as String,
            isOnline = values[2] as Boolean,
            isRefreshing = values[3] as Boolean,
            stats = values[4] as ScanStats,
            plants = plants,
            recentScans = values[5] as List<ScanRecord>,
            weather = values[6] as WeatherUiState
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = HomeUiState(
            userName = userName.value,
            photoUrl = photoUrl.value,
            isOnline = networkMonitor.isOnline,
            plants = plants,
            weather = weatherState.value
        )
    )

    init {
        viewModelScope.launch {
            scanRepository.syncUnsyncedScans()
        }
        refreshUserGreeting()
        if (weatherRepository.cachedWeather == null) {
            loadWeather(forceRefresh = false)
        }
    }

    fun refreshUserGreeting() {
        userName.value = resolveUserName()
        photoUrl.value = resolvePhotoUrl()
        viewModelScope.launch {
            val profile = authRepository.loadUserProfile()
            if (profile != null) {
                if (profile.name.isNotBlank()) {
                    userName.value = profile.name
                }
                if (profile.profilePicUrl.isNotBlank()) {
                    photoUrl.value = profile.profilePicUrl
                }
            }
        }
    }

    fun refreshAll() {
        viewModelScope.launch {
            isRefreshing.value = true
            try {
                refreshUserGreeting()
                kotlinx.coroutines.withTimeoutOrNull(6_000L) {
                    scanRepository.syncUnsyncedScans()
                }
                loadWeatherInternal(forceRefresh = true)
                delay(350L)
            } finally {
                isRefreshing.value = false
            }
        }
    }

    fun loadWeather(forceRefresh: Boolean = false) {
        viewModelScope.launch {
            loadWeatherInternal(forceRefresh)
        }
    }

    private suspend fun loadWeatherInternal(forceRefresh: Boolean) {
        if (forceRefresh || weatherRepository.cachedWeather == null) {
            weatherState.value = WeatherUiState.Loading
        }
        weatherState.value = when (
            val result = weatherRepository.fetchCurrentLocationWeather(forceRefresh)
        ) {
            is WeatherRepository.WeatherResult.Success -> WeatherUiState.Success(result.data)
            is WeatherRepository.WeatherResult.PermissionDenied -> WeatherUiState.PermissionRequired
            is WeatherRepository.WeatherResult.Unavailable -> WeatherUiState.Error(result.reason)
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        if (granted) {
            loadWeather(forceRefresh = true)
        } else {
            weatherState.value = WeatherUiState.Error("Location permission denied")
        }
    }

    private fun resolveUserName(): String {
        val displayName = authRepository.currentUser?.displayName
        return if (!displayName.isNullOrBlank()) displayName else "Farmer"
    }

    private fun resolvePhotoUrl(): String {
        return authRepository.currentUser?.photoUrl?.toString().orEmpty()
    }
}
