package com.example.prak9

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.viewModelScope
import androidx.work.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.*

class WeatherViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val workManager = WorkManager.getInstance(context)

    private val _weatherData = MutableStateFlow<List<WeatherData>>(
        listOf(
            WeatherData("Москва", 0, "", true, false),
            WeatherData("Лондон", 0, "", true, false),
            WeatherData("Нью-Йорк", 0, "", true, false)
        )
    )
    val weatherData: StateFlow<List<WeatherData>> = _weatherData

    private val _statusMessage = MutableStateFlow("Готов начать")
    val statusMessage: StateFlow<String> = _statusMessage

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _report = MutableLiveData<WeatherReport?>()
    val report: LiveData<WeatherReport?> = _report

    private val cities = listOf("Москва", "Лондон", "Нью-Йорк")

    fun startWeatherCollection() {
        viewModelScope.launch {
            _isLoading.value = true
            _statusMessage.value = "Загружаем погоду для ${cities.size} городов…"
            _report.value = null

            // Сбрасываем данные
            _weatherData.value = _weatherData.value.map {
                it.copy(isLoading = true, isCompleted = false)
            }

            // Создаем Worker для каждого города
            val workRequests = cities.map { city ->
                OneTimeWorkRequestBuilder<CityWeatherWorker>()
                    .setInputData(workDataOf("city" to city))
                    .addTag(city)
                    .build()
            }

            // Запускаем параллельно
            workManager.enqueue(workRequests)

            // Наблюдаем за прогрессом
            observeWorkProgress(workRequests)
        }
    }

    private fun observeWorkProgress(workRequests: List<OneTimeWorkRequest>) {
        workRequests.forEach { request ->
            workManager.getWorkInfoByIdLiveData(request.id).observeForever { workInfo ->
                if (workInfo != null) {
                    when (workInfo.state) {
                        WorkInfo.State.SUCCEEDED -> {
                            val city = workInfo.outputData.getString("city") ?: return@observeForever
                            val temp = workInfo.outputData.getInt("temperature", 0)
                            val condition = workInfo.outputData.getString("condition") ?: ""

                            updateCityData(city, temp, condition, true)
                            updateStatusMessage()

                            // Проверяем, все ли города загружены
                            checkAllCitiesCompleted()
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    private fun updateCityData(city: String, temp: Int, condition: String, completed: Boolean) {
        _weatherData.value = _weatherData.value.map {
            if (it.city == city) {
                it.copy(
                    temperature = temp,
                    condition = condition,
                    isLoading = false,
                    isCompleted = completed
                )
            } else {
                it
            }
        }
    }

    private fun updateStatusMessage() {
        val completedCount = _weatherData.value.count { it.isCompleted }
        val totalCount = cities.size

        when {
            completedCount == 0 -> {
                _statusMessage.value = "Загружаем погоду для $totalCount городов…"
            }
            completedCount < totalCount -> {
                val completedCities = _weatherData.value
                    .filter { it.isCompleted }
                    .joinToString { it.city }
                val pendingCount = totalCount - completedCount

                _statusMessage.value = "Готово: $completedCities, ещё $pendingCount в процессе…"
            }
        }
    }

    private fun checkAllCitiesCompleted() {
        val completedCount = _weatherData.value.count { it.isCompleted }
        val totalCount = cities.size

        if (completedCount == totalCount) {
            // Все города загружены, запускаем формирование отчета
            launchReportWorker()
        }
    }

    private fun launchReportWorker() {
        _statusMessage.value = "Все данные получены, формируем отчёт…"

        // Собираем данные для отчета
        val inputData = workDataOf(
            "Москва_temperature" to (_weatherData.value.find { it.city == "Москва" }?.temperature ?: 0),
            "Москва_condition" to (_weatherData.value.find { it.city == "Москва" }?.condition ?: ""),
            "Лондон_temperature" to (_weatherData.value.find { it.city == "Лондон" }?.temperature ?: 0),
            "Лондон_condition" to (_weatherData.value.find { it.city == "Лондон" }?.condition ?: ""),
            "Нью-Йорк_temperature" to (_weatherData.value.find { it.city == "Нью-Йорк" }?.temperature ?: 0),
            "Нью-Йорк_condition" to (_weatherData.value.find { it.city == "Нью-Йорк" }?.condition ?: "")
        )

        val reportWork = OneTimeWorkRequestBuilder<ReportWorker>()
            .setInputData(inputData)
            .build()

        workManager.enqueue(reportWork)

        // Наблюдаем за завершением отчета
        workManager.getWorkInfoByIdLiveData(reportWork.id).observeForever { workInfo ->
            if (workInfo?.state == WorkInfo.State.SUCCEEDED) {
                val avgTemp = workInfo.outputData.getInt("avg_temperature", 0)
                val summary = workInfo.outputData.getString("summary") ?: ""

                _statusMessage.value = "Отчёт готов! Средняя температура $avgTemp°C"
                _isLoading.value = false

                // Сохраняем отчет
                val weatherReport = WeatherReport(
                    cities = _weatherData.value,
                    averageTemperature = avgTemp,
                    summary = summary
                )
                _report.postValue(weatherReport)
            }
        }
    }

    fun cancelLoading() {
        workManager.cancelAllWork()
        _isLoading.value = false
        _statusMessage.value = "Загрузка отменена"
    }
}