package com.example.cropscan.data.repository

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.cropscan.data.model.WeatherData
import com.example.cropscan.data.remote.WeatherService
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Resolves device GPS location (when permitted) and fetches weather via [WeatherService].
 */
class WeatherRepository(
    private val context: Context,
    private val weatherService: WeatherService
) {
    val cachedWeather: WeatherData?
        get() = weatherService.cachedWeather

    fun hasLocationPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun fetchCurrentLocationWeather(forceRefresh: Boolean = false): WeatherResult {
        if (!forceRefresh) {
            weatherService.cachedWeather?.let { return WeatherResult.Success(it) }
        }

        if (!hasLocationPermission()) {
            return WeatherResult.PermissionDenied
        }

        return try {
            val client = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val currentLocation = try {
                withTimeoutOrNull(LOCATION_TIMEOUT_MS) {
                    client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.token).await()
                }
            } finally {
                cts.cancel()
            }

            val location = currentLocation
                ?: withTimeoutOrNull(1_500L) { client.lastLocation.await() }
                ?: return WeatherResult.Unavailable("Location unavailable")

            weatherService.fetchWeather(location.latitude, location.longitude).fold(
                onSuccess = { WeatherResult.Success(it) },
                onFailure = { WeatherResult.Unavailable("Weather unavailable") }
            )
        } catch (e: Exception) {
            WeatherResult.Unavailable("Location failed: ${e.message ?: "Unknown error"}")
        }
    }

    sealed interface WeatherResult {
        data class Success(val data: WeatherData) : WeatherResult
        data object PermissionDenied : WeatherResult
        data class Unavailable(val reason: String) : WeatherResult
    }

    companion object {
        private const val LOCATION_TIMEOUT_MS = 4_000L
    }
}
