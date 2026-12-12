package com.lifeassistance.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Shared top-right clickable repeat schedule label (每天 / 工作日 / 自定义时间)
 * used by both PC trainer and Shoulder Care reminder screens.
 */
@Composable
fun ReminderRepeatLabel(
    label: String,
    selectedModeIndex: Int, // 0 = EVERY_DAY, 1 = WORKDAYS, 2 = CUSTOM
    customDaysMask: Int,
    onSelectEveryDay: () -> Unit,
    onSelectWorkdays: () -> Unit,
    onSelectCustomDays: (Int) -> Unit,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showCustomDialog by remember { mutableStateOf(false) }

    if (showCustomDialog) {
        CustomWeekdaysDialog(
            initialMask = customDaysMask,
            onDismiss = { showCustomDialog = false },
            onConfirm = { mask ->
                showCustomDialog = false
                onSelectCustomDays(mask)
            },
        )
    }

    Box {
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .clip(RoundedCornerShape(999.dp))
                .clickable { menuExpanded = true },
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
            ) {
                Text(
                    text = label,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = Icons.Rounded.ArrowDropDown,
                    contentDescription = "切换重复周期",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            listOf(
                0 to "每天",
                1 to "工作日",
                2 to "自定义时间",
            ).forEach { (idx, title) ->
                val isSelected = selectedModeIndex == idx
                DropdownMenuItem(
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    } else null,
                    onClick = {
                        menuExpanded = false
                        when (idx) {
                            0 -> onSelectEveryDay()
                            1 -> onSelectWorkdays()
                            else -> showCustomDialog = true
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun CustomWeekdaysDialog(
    initialMask: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit,
) {
    var mask by remember(initialMask) { mutableIntStateOf(if (initialMask == 0) 0b1111111 else initialMask) }
    val dayNames = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("自定义提醒日期") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "选择需要推送提醒的星期（至少选择一天）：",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (0..3).forEach { idx ->
                        WeekdayChip(
                            label = dayNames[idx],
                            selected = (mask and (1 shl idx)) != 0,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val bit = 1 shl idx
                                val next = mask xor bit
                                if (next != 0) mask = next
                            },
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    (4..6).forEach { idx ->
                        WeekdayChip(
                            label = dayNames[idx],
                            selected = (mask and (1 shl idx)) != 0,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val bit = 1 shl idx
                                val next = mask xor bit
                                if (next != 0) mask = next
                            },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(mask) }) {
                Text("确定", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun WeekdayChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(vertical = 8.dp),
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
