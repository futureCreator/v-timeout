package com.handongho.vtimeout.util

import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.ScheduleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RepeatCalculatorTest {

    private fun anniversary(
        originDate: LocalDate,
        targetDate: LocalDate,
        repeatMode: RepeatMode,
        isLunar: Boolean = false,
        lunarMonth: Int? = null,
        lunarDay: Int? = null
    ) = Schedule(
        name = "test",
        targetDate = targetDate,
        type = ScheduleType.ANNIVERSARY,
        repeatMode = repeatMode,
        originDate = originDate,
        isLunar = isLunar,
        lunarMonth = lunarMonth,
        lunarDay = lunarDay
    )

    // --- advanceToNextOccurrence ---

    @Test
    fun `100-day repeat advances correctly`() {
        val origin = LocalDate.of(2026, 1, 1)
        val schedule = anniversary(origin, origin, RepeatMode.EVERY_100_DAYS)
        val today = LocalDate.of(2026, 4, 15) // day 104
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // origin + 200 days = 2026-07-20
        assertEquals(LocalDate.of(2026, 7, 20), next)
    }

    @Test
    fun `100-day repeat when today is exactly on milestone`() {
        val origin = LocalDate.of(2026, 1, 1)
        val schedule = anniversary(origin, origin, RepeatMode.EVERY_100_DAYS)
        val today = LocalDate.of(2026, 4, 11) // exactly day 100
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // day 100 has passed (<=today), so next is day 200
        assertEquals(LocalDate.of(2026, 7, 20), next)
    }

    @Test
    fun `monthly repeat no drift from origin`() {
        val origin = LocalDate.of(2026, 1, 31)
        val schedule = anniversary(origin, origin, RepeatMode.MONTHLY)
        val today = LocalDate.of(2026, 3, 15)
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // Feb 28 has passed (<=today), next is origin + 2 months = Mar 31
        assertEquals(LocalDate.of(2026, 3, 31), next)
    }

    @Test
    fun `monthly repeat origin-based avoids chain drift`() {
        // Jan 31 -> Feb 28 -> should go to Mar 31, not Mar 28
        val origin = LocalDate.of(2026, 1, 31)
        val schedule = anniversary(origin, origin, RepeatMode.MONTHLY)
        val today = LocalDate.of(2026, 4, 1) // after Mar 31, before Apr 30
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // origin + 2 = Mar 31 is past (<=today), origin + 3 = Apr 30 (caps from 31)
        assertEquals(LocalDate.of(2026, 4, 30), next)
    }

    @Test
    fun `yearly repeat advances correctly`() {
        val origin = LocalDate.of(2024, 6, 15)
        val schedule = anniversary(origin, origin, RepeatMode.YEARLY)
        val today = LocalDate.of(2026, 7, 1)
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        assertEquals(LocalDate.of(2027, 6, 15), next)
    }

    @Test
    fun `no repeat returns targetDate`() {
        val schedule = anniversary(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 6, 1),
            RepeatMode.NONE
        )
        val result = RepeatCalculator.advanceToNextOccurrence(schedule, LocalDate.of(2026, 3, 1))
        assertEquals(LocalDate.of(2026, 6, 1), result)
    }

    @Test
    fun `null originDate returns targetDate`() {
        val schedule = Schedule(
            name = "test",
            targetDate = LocalDate.of(2026, 6, 1),
            type = ScheduleType.GENERAL,
            repeatMode = RepeatMode.NONE
        )
        val result = RepeatCalculator.advanceToNextOccurrence(schedule, LocalDate.of(2026, 3, 1))
        assertEquals(LocalDate.of(2026, 6, 1), result)
    }

    // --- calculateMilestone ---

    @Test
    fun `100-day milestone text`() {
        val origin = LocalDate.of(2026, 1, 1)
        val target = LocalDate.of(2026, 4, 11) // day 100
        val schedule = anniversary(origin, target, RepeatMode.EVERY_100_DAYS)
        assertEquals("100일째", RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `monthly milestone text`() {
        val origin = LocalDate.of(2026, 1, 15)
        val target = LocalDate.of(2026, 6, 15) // 5 months
        val schedule = anniversary(origin, target, RepeatMode.MONTHLY)
        assertEquals("5개월째", RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `yearly milestone text`() {
        val origin = LocalDate.of(2023, 6, 15)
        val target = LocalDate.of(2026, 6, 15) // 3 years
        val schedule = anniversary(origin, target, RepeatMode.YEARLY)
        assertEquals("3주년", RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `no repeat returns null milestone`() {
        val schedule = anniversary(
            LocalDate.of(2026, 1, 1),
            LocalDate.of(2026, 6, 1),
            RepeatMode.NONE
        )
        assertNull(RepeatCalculator.calculateMilestone(schedule))
    }

    @Test
    fun `null originDate returns null milestone`() {
        val schedule = Schedule(
            name = "test",
            targetDate = LocalDate.of(2026, 6, 1),
            type = ScheduleType.GENERAL,
            repeatMode = RepeatMode.NONE
        )
        assertNull(RepeatCalculator.calculateMilestone(schedule))
    }

    // --- yearly lunar repeat ---

    @Test
    fun `yearly lunar repeat advances using lunar-to-solar conversion`() {
        // 음력 1월 1일 (설날) 기념일
        val origin = LocalDate.of(2025, 1, 29) // 2025년 음력 1.1 = 양력 1.29
        val schedule = anniversary(
            originDate = origin,
            targetDate = origin,
            repeatMode = RepeatMode.YEARLY,
            isLunar = true,
            lunarMonth = 1,
            lunarDay = 1
        )
        val today = LocalDate.of(2026, 3, 1) // 2026년 설날(2.17) 이후
        val next = RepeatCalculator.advanceToNextOccurrence(schedule, today)
        // 2027년 음력 1.1의 양력 날짜여야 함
        assert(next.year == 2027)
    }
}
