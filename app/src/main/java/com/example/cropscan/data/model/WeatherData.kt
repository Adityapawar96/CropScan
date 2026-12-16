package com.example.cropscan.data.model

data class ForecastDay(
    val date: String,
    val maxTemp: String,
    val minTemp: String,
    val weatherCode: Int
)

data class WeatherData(
    val areaName: String,
    val currentTemp: String,
    val forecast: List<ForecastDay>
)
