package com.handongho.vtimeout.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.ScheduleDao
import com.handongho.vtimeout.data.ScheduleType
import com.handongho.vtimeout.util.RepeatCalculator
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ScheduleUiItem(
    val schedule: Schedule,
    val daysLeft: Long,
    val milestone: String? = null
)

class MainViewModel(private val dao: ScheduleDao) : ViewModel() {

    private val _today = MutableStateFlow(LocalDate.now())

    private val _selectedTab = MutableStateFlow(ScheduleType.GENERAL)
    val selectedTab: StateFlow<ScheduleType> = _selectedTab

    // 세 개의 Flow를 combine하여 탭 변경에 반응적으로 필터링
    val items: StateFlow<List<ScheduleUiItem>> = combine(
        dao.getAll(), _today, _selectedTab
    ) { schedules, today, tab ->
        schedules
            .filter { it.type == tab }
            .map { schedule ->
                val daysLeft = (schedule.targetDate.toEpochDay() - today.toEpochDay()).coerceAtLeast(0)
                val milestone = RepeatCalculator.calculateMilestone(schedule)
                ScheduleUiItem(schedule = schedule, daysLeft = daysLeft, milestone = milestone)
            }.sortedWith(
                compareBy<ScheduleUiItem> { it.daysLeft }
                    .thenBy { it.schedule.targetDate }
                    .thenBy { it.schedule.createdAt }
            )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun selectTab(tab: ScheduleType) {
        _selectedTab.value = tab
    }

    fun refreshToday() {
        _today.value = LocalDate.now()
    }

    // auto-advance와 cleanup을 단일 코루틴에서 순차 실행 (경쟁 조건 방지)
    fun onResume() {
        viewModelScope.launch {
            // 1. 먼저 기념일 auto-advance
            val today = LocalDate.now()
            val expired = dao.getExpiredAnniversaries(today.toEpochDay())
            for (schedule in expired) {
                val nextDate = RepeatCalculator.advanceToNextOccurrence(schedule, today)
                dao.update(schedule.copy(targetDate = nextDate))
            }
            // 2. 그 다음 일반 일정 만료 삭제
            dao.deleteExpired(today.toEpochDay())
            // 3. 오늘 날짜 갱신
            _today.value = today
        }
    }

    fun addSchedule(
        name: String,
        targetDate: LocalDate,
        type: ScheduleType = ScheduleType.GENERAL,
        repeatMode: RepeatMode = RepeatMode.NONE,
        isLunar: Boolean = false,
        originDate: LocalDate? = null,
        lunarMonth: Int? = null,
        lunarDay: Int? = null
    ) {
        viewModelScope.launch {
            val schedule = Schedule(
                name = name,
                targetDate = targetDate,
                type = type,
                repeatMode = repeatMode,
                isLunar = isLunar,
                originDate = originDate,
                lunarMonth = lunarMonth,
                lunarDay = lunarDay
            )
            // 과거 날짜인 기념일은 즉시 다음 회차로 advance
            val finalTarget = if (type == ScheduleType.ANNIVERSARY && repeatMode != RepeatMode.NONE) {
                RepeatCalculator.advanceToNextOccurrence(schedule, LocalDate.now())
            } else {
                targetDate
            }
            dao.insert(schedule.copy(targetDate = finalTarget))
        }
    }

    fun updateSchedule(schedule: Schedule) {
        viewModelScope.launch {
            dao.update(schedule)
        }
    }

    fun deleteSchedule(id: Long) {
        viewModelScope.launch {
            dao.deleteById(id)
        }
    }

    fun reinsertSchedule(schedule: Schedule) {
        viewModelScope.launch {
            dao.insert(schedule.copy(id = 0))
        }
    }
}
