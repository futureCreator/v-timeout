package com.handongho.vtimeout.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.handongho.vtimeout.data.Schedule
import com.handongho.vtimeout.viewmodel.MainViewModel
import com.handongho.vtimeout.viewmodel.ScheduleUiItem
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel) {
    val items by viewModel.items.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var editingSchedule by remember { mutableStateOf<Schedule?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Refresh today + cleanup on every resume
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshToday()
        viewModel.cleanupExpired()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("v-timeout") }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showAddSheet = true }
            ) {
                Icon(Icons.Default.Add, contentDescription = "일정 추가")
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        if (items.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    PixelCharacter(
                        state = CharacterState.COMFORTABLE,
                        modifier = Modifier.size(56.dp, 72.dp)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "일정을 추가해보세요!",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = items,
                    key = { it.schedule.id }
                ) { item ->
                    SwipeToDismissItem(
                        item = item,
                        onDelete = { deletedItem ->
                            viewModel.deleteSchedule(deletedItem.schedule.id)
                        },
                        onClick = { editingSchedule = item.schedule },
                        snackbarHostState = snackbarHostState,
                        onUndo = { schedule ->
                            viewModel.reinsertSchedule(schedule)
                        }
                    )
                }
            }
        }
    }

    if (showAddSheet) {
        AddScheduleSheet(
            onSave = { name, targetDate ->
                viewModel.addSchedule(name, targetDate)
                showAddSheet = false
            },
            onDismiss = { showAddSheet = false }
        )
    }

    editingSchedule?.let { schedule ->
        AddScheduleSheet(
            editSchedule = schedule,
            onSave = { name, targetDate ->
                viewModel.updateSchedule(
                    schedule.copy(name = name, targetDate = targetDate)
                )
                editingSchedule = null
            },
            onDismiss = { editingSchedule = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeToDismissItem(
    item: ScheduleUiItem,
    onDelete: (ScheduleUiItem) -> Unit,
    onClick: () -> Unit,
    snackbarHostState: SnackbarHostState,
    onUndo: (Schedule) -> Unit
) {
    val scope = rememberCoroutineScope()
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                val deleted = item.schedule
                onDelete(item)
                scope.launch {
                    val result = snackbarHostState.showSnackbar(
                        message = "일정이 삭제되었습니다",
                        actionLabel = "실행 취소",
                        duration = SnackbarDuration.Short
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        onUndo(deleted)
                    }
                }
                true
            } else false
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        backgroundContent = {
            val color by animateColorAsState(
                if (dismissState.targetValue == SwipeToDismissBoxValue.EndToStart)
                    Color(0xFFFF6B6B) else Color.Transparent,
                label = "swipe-bg"
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(color, shape = androidx.compose.foundation.shape.RoundedCornerShape(12.dp))
                    .padding(end = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    Icons.Default.Delete,
                    contentDescription = "삭제",
                    tint = Color.White
                )
            }
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true
    ) {
        ScheduleItem(item = item, onClick = onClick)
    }
}
