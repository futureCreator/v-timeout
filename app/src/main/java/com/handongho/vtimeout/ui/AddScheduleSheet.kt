package com.handongho.vtimeout.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.data.RepeatMode
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.util.LunarCalendarUtil
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddScheduleSheet(
    editSchedule: Schedule? = null,
    isAnniversary: Boolean = false,
    onSave: (
        name: String,
        targetDate: LocalDate,
        repeatMode: RepeatMode,
        isLunar: Boolean,
        originDate: LocalDate?,
        lunarMonth: Int?,
        lunarDay: Int?
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(editSchedule?.name ?: "") }
    var targetDate by remember { mutableStateOf(editSchedule?.targetDate) }
    var showTargetPicker by remember { mutableStateOf(false) }

    // Anniversary fields
    var repeatMode by remember {
        mutableStateOf(editSchedule?.repeatMode ?: if (isAnniversary) RepeatMode.EVERY_100_DAYS else RepeatMode.NONE)
    }
    var isLunar by remember { mutableStateOf(editSchedule?.isLunar ?: false) }
    var lunarMonthText by remember { mutableStateOf(editSchedule?.lunarMonth?.toString() ?: "") }
    var lunarDayText by remember { mutableStateOf(editSchedule?.lunarDay?.toString() ?: "") }

    // Compute originDate and actual targetDate for lunar
    val lunarMonth = lunarMonthText.toIntOrNull()
    val lunarDay = lunarDayText.toIntOrNull()

    val computedTargetDate = if (isAnniversary && isLunar && lunarMonth != null && lunarDay != null) {
        val currentYear = LocalDate.now().year
        LunarCalendarUtil.lunarToSolar(currentYear, lunarMonth, lunarDay)
            ?: LunarCalendarUtil.lunarToSolar(currentYear + 1, lunarMonth, lunarDay)
    } else {
        targetDate
    }

    val isValid = name.isNotBlank() && if (isAnniversary && isLunar) {
        lunarMonth != null && lunarDay != null && lunarMonth in 1..12 && lunarDay in 1..30 && computedTargetDate != null
    } else if (isAnniversary) {
        targetDate != null
    } else {
        targetDate != null && targetDate?.isAfter(LocalDate.now()) == true
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = if (editSchedule != null) {
                    if (isAnniversary) "기념일 수정" else "일정 수정"
                } else {
                    if (isAnniversary) "새 기념일" else "새 일정"
                },
                style = MaterialTheme.typography.headlineMedium
            )

            Spacer(modifier = Modifier.height(20.dp))

            // Name field
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 50) name = it },
                label = { Text("이름") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Anniversary-specific fields
            if (isAnniversary) {
                // Repeat mode selector
                Text(
                    text = "반복",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    val modes = listOf(
                        RepeatMode.EVERY_100_DAYS to "100일",
                        RepeatMode.MONTHLY to "매달",
                        RepeatMode.YEARLY to "매년"
                    )
                    modes.forEachIndexed { index, (mode, label) ->
                        SegmentedButton(
                            selected = repeatMode == mode,
                            onClick = { repeatMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(index, modes.size)
                        ) {
                            Text(label)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Lunar toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "음력",
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Switch(
                        checked = isLunar,
                        onCheckedChange = { isLunar = it }
                    )
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Date input
            if (isAnniversary && isLunar) {
                // Lunar date input — month/day fields
                Text(
                    text = "음력 날짜",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = lunarMonthText,
                        onValueChange = { v ->
                            if (v.length <= 2 && v.all { it.isDigit() }) lunarMonthText = v
                        },
                        label = { Text("월") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = lunarDayText,
                        onValueChange = { v ->
                            if (v.length <= 2 && v.all { it.isDigit() }) lunarDayText = v
                        },
                        label = { Text("일") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                // Show converted solar date
                if (computedTargetDate != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "→ 양력 ${computedTargetDate}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            } else {
                // Solar date picker button
                OutlinedButton(
                    onClick = { showTargetPicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = targetDate?.toString() ?: if (isAnniversary) "시작일 선택" else "목표일 선택",
                        color = if (targetDate != null)
                            MaterialTheme.colorScheme.onSurface
                        else
                            MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save button
            Button(
                onClick = {
                    val finalTarget: LocalDate
                    val finalOrigin: LocalDate?
                    val finalLunarMonth: Int?
                    val finalLunarDay: Int?

                    if (isAnniversary && isLunar && computedTargetDate != null) {
                        finalTarget = computedTargetDate
                        finalOrigin = computedTargetDate
                        finalLunarMonth = lunarMonth
                        finalLunarDay = lunarDay
                    } else if (isAnniversary && targetDate != null) {
                        finalTarget = targetDate!!
                        finalOrigin = targetDate!!
                        finalLunarMonth = null
                        finalLunarDay = null
                    } else if (targetDate != null) {
                        finalTarget = targetDate!!
                        finalOrigin = null
                        finalLunarMonth = null
                        finalLunarDay = null
                    } else return@Button

                    onSave(
                        name.trim(),
                        finalTarget,
                        if (isAnniversary) repeatMode else RepeatMode.NONE,
                        isLunar && isAnniversary,
                        finalOrigin,
                        finalLunarMonth,
                        finalLunarDay
                    )
                },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("저장")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Solar date picker dialog
    if (showTargetPicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = targetDate?.atStartOfDay(ZoneId.systemDefault())
                ?.toInstant()?.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showTargetPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        targetDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                    showTargetPicker = false
                }) { Text("확인") }
            },
            dismissButton = {
                TextButton(onClick = { showTargetPicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
