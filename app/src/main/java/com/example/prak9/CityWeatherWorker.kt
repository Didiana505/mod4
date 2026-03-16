package com.example.prak9

import android.content.Context
import android.util.Log
import androidx.work.*
import kotlinx.coroutines.delay
import java.util.*

class CityWeatherWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            val city = inputData.getString("city") ?: return Result.failure()

            // Имитация загрузки данных
            val delayTime = when (city) {
                "Москва" -> 3000L
                "Лондон" -> 4000L
                "Нью-Йорк" -> 5000L
                else -> 3000L
            }

            delay(delayTime)

            // Генерация данных
            val (temperature, condition) = when (city) {
                "Москва" -> Pair(21, "ясно")
                "Лондон" -> Pair(-2, "дождь")
                "Нью-Йорк" -> Pair(-7, "дождь")
                else -> Pair(0, "неизвестно")
            }

            // Сохраняем результат
            val outputData = workDataOf(
                "city" to city,
                "temperature" to temperature,
                "condition" to condition
            )

            Result.success(outputData)
        } catch (e: Exception) {
            Log.e("CityWeatherWorker", "Error loading weather", e)
            Result.retry()
        }
    }
}