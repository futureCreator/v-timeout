package com.handongho.vtimeout.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.data.ScheduleDao
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class ScheduleUiItem(
    val schedule: Schedule,
    val daysLeft: Long
)

class MainViewModel(private val dao: ScheduleDao) : ViewModel() {

    private val _today = MutableStateFlow(LocalDate.now())

    val items: StateFlow<List<ScheduleUiItem>> = dao.getAll()
        .combine(_today) { schedules, today ->
            schedules.map { schedule ->
                val daysLeft = (schedule.targetDate.toEpochDay() - today.toEpochDay()).coerceAtLeast(0)
                ScheduleUiItem(schedule = schedule, daysLeft = daysLeft)
            }.sortedWith(
                compareBy<ScheduleUiItem> { it.daysLeft }
                    .thenBy { it.schedule.targetDate }
                    .thenBy { it.schedule.createdAt }
            )
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun refreshToday() {
        _today.value = LocalDate.now()
    }

    fun cleanupExpired() {
        viewModelScope.launch {
            dao.deleteExpired(LocalDate.now().toEpochDay())
        }
    }

    fun addSchedule(name: String, targetDate: LocalDate) {
        viewModelScope.launch {
            dao.insert(Schedule(name = name, targetDate = targetDate))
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
