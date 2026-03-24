package com.handongho.vtimeout.util

import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RepeatCalculator {

    fun advanceToNextOccurrence(schedule: Schedule, today: LocalDate): LocalDate {
        val origin = schedule.originDate ?: return schedule.targetDate

        return when (schedule.repeatMode) {
            RepeatMode.EVERY_100_DAYS -> {
                var next = origin
                while (next <= today) next = next.plusDays(100)
                next
            }
            RepeatMode.MONTHLY -> {
                var monthsToAdd = 0L
                var next = origin
                while (next <= today) {
                    monthsToAdd++
                    next = origin.plusMonths(monthsToAdd)
                }
                next
            }
            RepeatMode.YEARLY -> {
                if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                    var year = origin.year
                    var next: LocalDate
                    do {
                        year++
                        next = LunarCalendarUtil.lunarToSolar(year, schedule.lunarMonth, schedule.lunarDay)
                            ?: origin.plusYears((year - origin.year).toLong())
                    } while (next <= today)
                    next
                } else {
                    var yearsToAdd = 0L
                    var next = origin
                    while (next <= today) {
                        yearsToAdd++
                        next = origin.plusYears(yearsToAdd)
                    }
                    next
                }
            }
            RepeatMode.NONE -> schedule.targetDate
        }
    }

    fun calculateMilestone(schedule: Schedule): String? {
        val origin = schedule.originDate ?: return null

        return when (schedule.repeatMode) {
            RepeatMode.EVERY_100_DAYS -> {
                val days = ChronoUnit.DAYS.between(origin, schedule.targetDate)
                "${days}일째"
            }
            RepeatMode.MONTHLY -> {
                val months = ChronoUnit.MONTHS.between(origin, schedule.targetDate)
                "${months}개월째"
            }
            RepeatMode.YEARLY -> {
                val years = ChronoUnit.YEARS.between(origin, schedule.targetDate)
                "${years}주년"
            }
            RepeatMode.NONE -> null
        }
    }
}
