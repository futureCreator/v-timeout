package com.handongho.vtimeout.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.time.LocalDate

class LunarCalendarUtilTest {

    @Test
    fun `lunar to solar - 설날 2026`() {
        // 음력 2026년 1월 1일 = 양력 2026년 2월 17일
        val result = LunarCalendarUtil.lunarToSolar(2026, 1, 1)
        assertNotNull(result)
        assertEquals(LocalDate.of(2026, 2, 17), result)
    }

    @Test
    fun `lunar to solar - 추석 2026`() {
        // 음력 2026년 8월 15일
        val result = LunarCalendarUtil.lunarToSolar(2026, 8, 15)
        assertNotNull(result)
        // 양력 월이 9월 또는 10월 범위 내인지 확인
        assert(result!!.monthValue in 9..10)
    }

    @Test
    fun `solar to lunar round-trip`() {
        val solarDate = LocalDate.of(2026, 2, 17)
        val lunar = LunarCalendarUtil.solarToLunar(solarDate)
        assertNotNull(lunar)
        assertEquals(1, lunar!!.month)
        assertEquals(1, lunar.day)
    }

    @Test
    fun `invalid lunar date returns null`() {
        val result = LunarCalendarUtil.lunarToSolar(2026, 13, 1)
        assertEquals(null, result)
    }
}
