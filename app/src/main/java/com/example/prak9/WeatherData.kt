package com.example.prak9

data class WeatherData(
    val city: String,
    val temperature: Int,
    val condition: String,
    val isLoading: Boolean = true,
    val isCompleted: Boolean = false
)

data class WeatherReport(
    val cities: List<WeatherData>,
    val averageTemperature: Int,
    val summary: String
)