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
}
