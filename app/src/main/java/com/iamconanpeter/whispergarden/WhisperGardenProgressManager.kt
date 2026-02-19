package com.iamconanpeter.whispergarden

import android.content.SharedPreferences
import java.time.LocalDate

class WhisperGardenProgressManager(private val prefs: SharedPreferences) {
    data class ProgressSnapshot(
        val bestStars: Int,
        val streakDays: Int,
        val improved: Boolean
    )

    fun recordLevelClear(levelId: String, stars: Int, todayEpochDay: Long = LocalDate.now().toEpochDay()): ProgressSnapshot {
        val bestKey = "best_stars_$levelId"
        val previousBest = prefs.getInt(bestKey, 0)
        val bestNow = maxOf(previousBest, stars)

        val previousStreak = prefs.getInt(KEY_STREAK_DAYS, 0)
        val previousDay = prefs.getLong(KEY_LAST_CLEAR_DAY, Long.MIN_VALUE)

        val streakNow = when {
            previousDay == todayEpochDay -> previousStreak
            previousDay == todayEpochDay - 1L -> previousStreak + 1
            else -> 1
        }

        prefs.edit()
            .putInt(bestKey, bestNow)
            .putInt(KEY_STREAK_DAYS, streakNow)
            .putLong(KEY_LAST_CLEAR_DAY, todayEpochDay)
            .apply()

        return ProgressSnapshot(
            bestStars = bestNow,
            streakDays = streakNow,
            improved = bestNow > previousBest
        )
    }

    fun bestStars(levelId: String): Int = prefs.getInt("best_stars_$levelId", 0)

    fun streakDays(): Int = prefs.getInt(KEY_STREAK_DAYS, 0)

    companion object {
        private const val KEY_STREAK_DAYS = "streak_days"
        private const val KEY_LAST_CLEAR_DAY = "last_clear_day"
    }
}
