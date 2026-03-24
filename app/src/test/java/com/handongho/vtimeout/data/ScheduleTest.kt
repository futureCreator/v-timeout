package com.handongho.vtimeout.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class DateConvertersTest {
    private val converters = DateConverters()

    @Test
    fun `localDate round-trips through epoch day`() {
        val date = LocalDate.of(2026, 7, 15)
        val epoch = converters.fromLocalDate(date)
        assertEquals(date, converters.toLocalDate(epoch))
    }

    @Test
    fun `localDateTime round-trips through epoch second`() {
        val dt = LocalDateTime.of(2026, 3, 24, 14, 30, 0)
        val epoch = converters.fromLocalDateTime(dt)
        assertEquals(dt, converters.toLocalDateTime(epoch))
    }

    @Test
    fun `scheduleType round-trips through string`() {
        val type = ScheduleType.ANNIVERSARY
        val str = converters.fromScheduleType(type)
        assertEquals("ANNIVERSARY", str)
        assertEquals(type, converters.toScheduleType(str))
    }

    @Test
    fun `repeatMode round-trips through string`() {
        val mode = RepeatMode.EVERY_100_DAYS
        val str = converters.fromRepeatMode(mode)
        assertEquals("EVERY_100_DAYS", str)
        assertEquals(mode, converters.toRepeatMode(str))
    }
}
