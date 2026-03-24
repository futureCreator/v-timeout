package com.handongho.vtimeout.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    // selectedDate = 유저가 DatePicker에서 선택한 날짜 (음력이면 음력 날짜 자체)
    // 편집 시: originDate를 그대로 보여줌 (originDate는 항상 원본 입력 날짜)
    var selectedDate by remember { mutableStateOf(editSchedule?.originDate ?: editSchedule?.targetDate) }
    var showDatePicker by remember { mutableStateOf(false) }

    // Anniversary fields
    var repeatMode by remember {
        mutableStateOf(editSchedule?.repeatMode ?: if (isAnniversary) RepeatMode.EVERY_100_DAYS else RepeatMode.NONE)
    }
    var isLunar by remember { mutableStateOf(editSchedule?.isLunar ?: false) }

    // 음력일 때 양력 변환 미리보기 (올해 기준)
    val solarPreview = if (isAnniversary && isLunar && selectedDate != null) {
        val year = LocalDate.now().year
        LunarCalendarUtil.lunarToSolar(year, selectedDate!!.monthValue, selectedDate!!.dayOfMonth)
    } else {
        null
    }

    val isValid = name.isNotBlank() && selectedDate != null && if (isAnniversary && isLunar) {
        solarPreview != null || LunarCalendarUtil.lunarToSolar(
            LocalDate.now().year + 1, selectedDate!!.monthValue, selectedDate!!.dayOfMonth
        ) != null
    } else if (!isAnniversary) {
        selectedDate?.isAfter(LocalDate.now()) == true
    } else {
        true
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

            // Date picker button
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                val label = if (selectedDate != null) {
                    if (isAnniversary && isLunar) {
                        "음력 ${selectedDate}"
                    } else {
                        selectedDate.toString()
                    }
                } else {
                    if (isAnniversary) "시작일 선택" else "목표일 선택"
                }
                Text(
                    text = label,
                    color = if (selectedDate != null)
                        MaterialTheme.colorScheme.onSurface
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 음력일 때 올해 양력 변환 결과 미리보기
            if (isAnniversary && isLunar && selectedDate != null) {
                Spacer(modifier = Modifier.height(8.dp))
                if (solarPreview != null) {
                    Text(
                        text = "올해 양력 → ${solarPreview}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else {
                    Text(
                        text = "유효하지 않은 음력 날짜입니다",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Save button
            Button(
                onClick = {
                    val date = selectedDate ?: return@Button

                    if (isAnniversary && isLunar) {
                        // originDate = 음력 원본 날짜 그대로 저장 (LocalDate 형태)
                        // targetDate = 양력 변환값 (advance에서 계산됨)
                        // 초기 targetDate로 올해 양력 변환값 사용 (advance에서 올바른 값으로 갱신됨)
                        val initialSolar = LunarCalendarUtil.lunarToSolar(
                            date.year, date.monthValue, date.dayOfMonth
                        ) ?: return@Button

                        onSave(
                            name.trim(),
                            initialSolar,     // targetDate: 양력 (advance가 갱신할 초기값)
                            repeatMode,
                            true,
                            date,             // originDate: 음력 원본 날짜 그대로
                            date.monthValue,  // lunarMonth
                            date.dayOfMonth   // lunarDay
                        )
                    } else if (isAnniversary) {
                        onSave(name.trim(), date, repeatMode, false, date, null, null)
                    } else {
                        onSave(name.trim(), date, RepeatMode.NONE, false, null, null, null)
                    }
                },
                enabled = isValid,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("저장")
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    // Date picker dialog
    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(
            initialSelectedDateMillis = selectedDate?.atStartOfDay(ZoneId.systemDefault())
                ?.toInstant()?.toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { millis ->
                        selectedDate = Instant.ofEpochMilli(millis)
                            .atZone(ZoneId.systemDefault())
                            .toLocalDate()
                    }
                    showDatePicker = false
                }) { Text("확인") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("취소") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
