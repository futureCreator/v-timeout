package com.handongho.vtimeout.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.handongho.vtimeout.ui.theme.*
import com.handongho.vtimeout.viewmodel.ScheduleUiItem

@Composable
fun ScheduleItem(
    item: ScheduleUiItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val state = stateFromDaysLeft(item.daysLeft)
    val ddayColor = when (state) {
        CharacterState.COMFORTABLE -> ComfortableStart
        CharacterState.CAUTION -> CautionStart
        CharacterState.URGENT -> UrgentStart
    }
    val ddayText = if (item.daysLeft > 0) "D-${item.daysLeft}" else "D-Day"

    val targetDate = item.schedule.targetDate

    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Calendar block
            Column(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "${targetDate.monthValue}월",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${targetDate.dayOfMonth}",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            // Name + milestone/lunar info
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.schedule.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Milestone or lunar info
                val subtitle = buildSubtitle(item)
                if (subtitle != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // D-day
            Text(
                text = ddayText,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = ddayColor
            )
        }
    }
}

private fun buildSubtitle(item: ScheduleUiItem): String? {
    val parts = mutableListOf<String>()

    // Milestone text
    item.milestone?.let { parts.add(it) }

    // Lunar date info: "음력 1.1 → 양력 2026.2.17"
    if (item.schedule.isLunar && item.schedule.lunarMonth != null && item.schedule.lunarDay != null) {
        val target = item.schedule.targetDate
        parts.add("음력 ${item.schedule.lunarMonth}.${item.schedule.lunarDay} → 양력 ${target.year}.${target.monthValue}.${target.dayOfMonth}")
    }

    return parts.joinToString(" · ").ifEmpty { null }
}
