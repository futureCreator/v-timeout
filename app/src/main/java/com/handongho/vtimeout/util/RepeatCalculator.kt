package com.handongho.vtimeout.util

import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object RepeatCalculator {

    fun advanceToNextOccurrence(schedule: Schedule, today: LocalDate): LocalDate {
        val origin = schedule.originDate ?: return schedule.targetDate

        // 음력 기념일: origin은 음력 날짜이므로, 양력 기준 계산이 필요한 모드에서 변환
        val solarOrigin = if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
            LunarCalendarUtil.lunarToSolar(origin.year, schedule.lunarMonth, schedule.lunarDay) ?: origin
        } else {
            origin
        }

        return when (schedule.repeatMode) {
            RepeatMode.EVERY_100_DAYS -> {
                var next = solarOrigin
                while (next <= today) next = next.plusDays(100)
                next
            }
            RepeatMode.MONTHLY -> {
                var monthsToAdd = 0L
                var next = solarOrigin
                while (next <= today) {
                    monthsToAdd++
                    next = solarOrigin.plusMonths(monthsToAdd)
                }
                next
            }
            RepeatMode.YEARLY -> {
                if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                    // 음력 매년: 매해 음력 월/일의 양력 변환
                    var year = origin.year
                    var next: LocalDate
                    do {
                        year++
                        next = LunarCalendarUtil.lunarToSolar(year, schedule.lunarMonth, schedule.lunarDay)
                            ?: solarOrigin.plusYears((year - origin.year).toLong())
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
                // 음력 기념일: origin은 음력 날짜이므로 양력 변환 후 100일 계산
                val solarOrigin = if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                    LunarCalendarUtil.lunarToSolar(origin.year, schedule.lunarMonth, schedule.lunarDay) ?: origin
                } else {
                    origin
                }
                val days = ChronoUnit.DAYS.between(solarOrigin, schedule.targetDate)
                "${days}일째"
            }
            RepeatMode.MONTHLY -> {
                val solarOrigin = if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                    LunarCalendarUtil.lunarToSolar(origin.year, schedule.lunarMonth, schedule.lunarDay) ?: origin
                } else {
                    origin
                }
                val months = ChronoUnit.MONTHS.between(solarOrigin, schedule.targetDate)
                "${months}개월째"
            }
            RepeatMode.YEARLY -> {
                if (schedule.isLunar && schedule.lunarMonth != null && schedule.lunarDay != null) {
                    // 음력 yearly: targetDate가 몇 년도 음력인지로 계산
                    val lunarTarget = LunarCalendarUtil.solarToLunar(schedule.targetDate)
                    val years = (lunarTarget?.year ?: schedule.targetDate.year) - origin.year
                    "${years}주년"
                } else {
                    val years = ChronoUnit.YEARS.between(origin, schedule.targetDate)
                    "${years}주년"
                }
            }
            RepeatMode.NONE -> null
        }
    }
}
