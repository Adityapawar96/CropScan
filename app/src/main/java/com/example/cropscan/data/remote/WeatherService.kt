package com.example.cropscan.data.remote

import android.content.Context
import android.location.Address
import android.location.Geocoder
import android.os.Build
import com.example.cropscan.data.model.ForecastDay
import com.example.cropscan.data.model.WeatherData
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.roundToInt

/**
 * Fetches current weather and 7-day forecast from Open-Meteo and resolves area name via Geocoder.
 */
class WeatherService(
    private val context: Context
) {
    @Volatile
    var cachedWeather: WeatherData? = null
        private set

    suspend fun fetchWeather(lat: Double, lon: Double): Result<WeatherData> = withContext(Dispatchers.IO) {
        runCatching {
            val areaName = resolveAreaName(lat, lon)
            val weatherUrlStr = String.format(
                Locale.US,
                "https://api.open-meteo.com/v1/forecast?latitude=%f&longitude=%f&current_weather=true&daily=temperature_2m_max,temperature_2m_min,weathercode&timezone=auto",
                lat,
                lon
            )

            val conn = (URL(weatherUrlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
            }

            val response = try {
                BufferedReader(InputStreamReader(conn.inputStream)).use { reader ->
                    reader.readText()
                }
            } finally {
                conn.disconnect()
            }

            val weatherJson = JSONObject(response)
            val current = weatherJson.getJSONObject("current_weather")
            val currentTemp = "${current.getDouble("temperature")}°C"

            val daily = weatherJson.getJSONObject("daily")
            val times = daily.getJSONArray("time")
            val maxTemps = daily.getJSONArray("temperature_2m_max")
            val minTemps = daily.getJSONArray("temperature_2m_min")
            val weatherCodes = daily.getJSONArray("weathercode")

            val count = minOf(7, times.length())
            val forecast = (0 until count).map { i ->
                ForecastDay(
                    date = times.getString(i).substring(5), // MM-DD
                    maxTemp = "${maxTemps.getDouble(i).roundToInt()}°",
                    minTemp = "${minTemps.getDouble(i).roundToInt()}°",
                    weatherCode = weatherCodes.getInt(i)
                )
            }

            WeatherData(
                areaName = areaName,
                currentTemp = currentTemp,
                forecast = forecast
            ).also { cachedWeather = it }
        }
    }

    private suspend fun resolveAreaName(lat: Double, lon: Double): String {
        val geocoder = Geocoder(context, Locale.getDefault())
        val addresses: List<Address>? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { continuation ->
                    geocoder.getFromLocation(lat, lon, 1, object : Geocoder.GeocodeListener {
                        override fun onGeocode(results: MutableList<Address>) {
                            if (continuation.isActive) continuation.resume(results)
                        }

                        override fun onError(errorMessage: String?) {
                            if (continuation.isActive) continuation.resume(null)
                        }
                    })
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lon, 1)
            }
        }.getOrNull()

        val first = addresses?.firstOrNull() ?: return DEFAULT_LOCATION_NAME
        return first.locality
            ?: first.subAdminArea
            ?: first.adminArea
            ?: DEFAULT_LOCATION_NAME
    }

    companion object {
        private const val DEFAULT_LOCATION_NAME = "Your Location"
    }
}
