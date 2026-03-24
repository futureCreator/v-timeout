package com.handongho.vtimeout.util

import com.github.usingsky.calendar.KoreanLunarCalendar
import java.time.LocalDate

data class LunarDate(val year: Int, val month: Int, val day: Int, val isLeapMonth: Boolean = false)

object LunarCalendarUtil {
    private fun calendar(): KoreanLunarCalendar = KoreanLunarCalendar.getInstance()

    fun lunarToSolar(year: Int, month: Int, day: Int, isLeapMonth: Boolean = false): LocalDate? {
        val cal = calendar()
        val valid = cal.setLunarDate(year, month, day, isLeapMonth)
        if (!valid) return null
        val iso = cal.solarIsoFormat // "YYYY-MM-DD"
        return try {
            LocalDate.parse(iso)
        } catch (_: Exception) {
            null
        }
    }

    fun solarToLunar(date: LocalDate): LunarDate? {
        val cal = calendar()
        val valid = cal.setSolarDate(date.year, date.monthValue, date.dayOfMonth)
        if (!valid) return null
        val iso = cal.lunarIsoFormat // "YYYY-MM-DD"
        return try {
            val parts = iso.split("-")
            LunarDate(
                year = parts[0].toInt(),
                month = parts[1].toInt(),
                day = parts[2].toInt(),
                isLeapMonth = cal.isIntercalation
            )
        } catch (_: Exception) {
            null
        }
    }
}
