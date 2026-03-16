package com.example.prak9

import android.content.Context
import androidx.work.*


class ReportWorker(
    context: Context,
    params: WorkerParameters
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            // Получаем результаты
            val cities = listOf("Москва", "Лондон", "Нью-Йорк")
            val temperatures = mutableListOf<Int>()
            val conditions = mutableListOf<String>()

            cities.forEach { city ->
                val temp = inputData.getInt("${city}_temperature", 0)
                val condition = inputData.getString("${city}_condition") ?: "неизвестно"
                temperatures.add(temp)
                conditions.add(condition)
            }

            // Вычисляем среднюю температуру
            val avgTemp = temperatures.average().toInt()

            // Формируем итоговый отчет
            val summary = buildString {
                cities.forEachIndexed { index, city ->
                    append("$city: ${temperatures[index]}°C, ${conditions[index]}\n")
                }
            }

            Result.success(
                workDataOf(
                    "avg_temperature" to avgTemp,
                    "summary" to summary
                )
            )
        } catch (e: Exception) {
            Result.failure()
        }
    }
}