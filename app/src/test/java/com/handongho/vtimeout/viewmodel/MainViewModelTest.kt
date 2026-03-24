package com.handongho.vtimeout.viewmodel

import com.handongho.vtimeout.data.Schedule
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ScheduleSortTest {
    private val today = LocalDate.of(2026, 3, 24)

    private fun schedule(name: String, target: String) =
        Schedule(
            name = name,
            targetDate = LocalDate.parse(target),
            createdAt = LocalDateTime.now()
        )

    @Test
    fun `schedules sorted by days left ascending`() {
        val schedules = listOf(
            schedule("far", "2026-12-31"),
            schedule("close", "2026-04-01"),
            schedule("mid", "2026-06-15")
        )
        val items = schedules.map { s ->
            val daysLeft = (s.targetDate.toEpochDay() - today.toEpochDay()).coerceAtLeast(0)
            ScheduleUiItem(schedule = s, daysLeft = daysLeft)
        }
        val sorted = items.sortedWith(
            compareBy<ScheduleUiItem> { it.daysLeft }
                .thenBy { it.schedule.targetDate }
                .thenBy { it.schedule.createdAt }
        )
        assertEquals("close", sorted[0].schedule.name)
        assertEquals("mid", sorted[1].schedule.name)
        assertEquals("far", sorted[2].schedule.name)
    }
}
