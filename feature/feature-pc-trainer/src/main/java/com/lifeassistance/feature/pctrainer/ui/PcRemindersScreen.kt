package com.lifeassistance.feature.pctrainer.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.notify.LocalAlarmScheduler
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.PcTrainerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject

@HiltViewModel
class PcRemindersViewModel @Inject constructor(
    private val repository: PcTrainerRepository,
    private val alarmScheduler: LocalAlarmScheduler,
) : ViewModel() {
    val state = repository.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PcTrainerState(),
    )

    fun setReminder(slot: String, hour: Int, minute: Int, label: String, enabled: Boolean) {
        val code = when (slot) {
            "morning" -> 1001
            "noon" -> 1002
            else -> 1003
        }
        viewModelScope.launch {
            repository.setReminderEnabled(slot, enabled)
            if (enabled) {
                alarmScheduler.scheduleDailyReminder(code, hour, minute, label)
            } else {
                alarmScheduler.cancelDailyReminder(code)
            }
        }
    }

    fun addCustomTime(hour: Int, minute: Int) {
        val formatted = String.format(Locale.US, "%02d:%02d", hour, minute)
        val code = 2000 + hour * 60 + minute
        viewModelScope.launch {
            repository.addCustomReminderTime(formatted)
            alarmScheduler.scheduleDailyReminder(code, hour, minute, "自定义提醒 $formatted")
        }
    }

    fun removeCustomTime(timeText: String) {
        val parts = timeText.split(":")
        val h = parts.getOrNull(0)?.toIntOrNull() ?: 0
        val m = parts.getOrNull(1)?.toIntOrNull() ?: 0
        val code = 2000 + h * 60 + m
        viewModelScope.launch {
            repository.removeCustomReminderTime(timeText)
            alarmScheduler.cancelDailyReminder(code)
        }
    }

    fun triggerTestNotification() {
        alarmScheduler.scheduleTestReminder(delaySeconds = 5)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PcRemindersScreen(
    onBack: () -> Unit,
    viewModel: PcRemindersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var showTimePickerSheet by remember { mutableStateOf(false) }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onBack),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "返回",
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                Text(
                    text = "训练定时提醒",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 3.10: Card title updated to "推送时间设置"
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "⏰ 推送时间设置",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )

                    ReminderSwitchRow(
                        label = "早间提醒 · 08:00 (仰卧激活)",
                        checked = state.morningReminderEnabled,
                        onCheckedChange = {
                            viewModel.setReminder("morning", 8, 0, "早间提醒", it)
                            scope.launch {
                                snackbarHostState.showSnackbar(if (it) "已开启 08:00 每日精准推送" else "已关闭 08:00 推送")
                            }
                        },
                    )
                    ReminderSwitchRow(
                        label = "午间提醒 · 12:30 (坐姿快收)",
                        checked = state.noonReminderEnabled,
                        onCheckedChange = {
                            viewModel.setReminder("noon", 12, 30, "午间提醒", it)
                            scope.launch {
                                snackbarHostState.showSnackbar(if (it) "已开启 12:30 每日精准推送" else "已关闭 12:30 推送")
                            }
                        },
                    )
                    ReminderSwitchRow(
                        label = "晚间提醒 · 22:00 (深度耐力)",
                        checked = state.nightReminderEnabled,
                        onCheckedChange = {
                            viewModel.setReminder("night", 22, 0, "晚间提醒", it)
                            scope.launch {
                                snackbarHostState.showSnackbar(if (it) "已开启 22:00 每日精准推送" else "已关闭 22:00 推送")
                            }
                        },
                    )

                    state.customReminderTimes.sorted().forEach { timeText ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "自定义提醒 · $timeText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Medium,
                            )
                            IconButton(
                                onClick = {
                                    viewModel.removeCustomTime(timeText)
                                    scope.launch { snackbarHostState.showSnackbar("已删除自定义提醒 $timeText") }
                                },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "删除提醒",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { showTimePickerSheet = true },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.size(4.dp))
                        Text("添加自定义提醒时间", fontWeight = FontWeight.SemiBold)
                    }

                    Button(
                        onClick = {
                            viewModel.triggerTestNotification()
                            scope.launch {
                                snackbarHostState.showSnackbar("已预约 5 秒后精准本地推送，请留意顶部通知栏")
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(44.dp),
                    ) {
                        Text("🔔 发送 5 秒后测试推送", fontWeight = FontWeight.Bold)
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = "💡 推送内置同日防重与次日自动续约机制。若锁屏提醒延迟，请前往首页右上角「⚙️ 系统设置 -> 推送保活自检」开启通知与精准闹钟权限。",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }
    }

    // 3.10: Redesigned sleek custom time picker ModalBottomSheet
    if (showTimePickerSheet) {
        SleekTimePickerSheet(
            onDismiss = { showTimePickerSheet = false },
            onConfirm = { h, m ->
                showTimePickerSheet = false
                viewModel.addCustomTime(h, m)
                val formatted = String.format(Locale.US, "%02d:%02d", h, m)
                scope.launch {
                    snackbarHostState.showSnackbar("已添加每日 $formatted 精准推送（锁屏自动脱敏）")
                }
            },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SleekTimePickerSheet(
    onDismiss: () -> Unit,
    onConfirm: (Int, Int) -> Unit,
) {
    var hour by remember { mutableIntStateOf(20) }
    var minute by remember { mutableIntStateOf(30) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = "添加自定义提醒时间",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )

            // Quick preset chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                listOf(7 to 30, 15 to 0, 20 to 30, 23 to 0).forEach { (ph, pm) ->
                    val active = hour == ph && minute == pm
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(
                            1.dp,
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable {
                                hour = ph
                                minute = pm
                            },
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = String.format(Locale.US, "%02d:%02d", ph, pm),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Sleek digital drum-style hour & minute selector
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 24.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TimeDrumColumn(
                        value = hour,
                        label = "时",
                        onIncrement = { hour = (hour + 1) % 24 },
                        onDecrement = { hour = (hour + 23) % 24 },
                    )
                    Text(
                        text = ":",
                        style = TextStyle(
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        ),
                    )
                    TimeDrumColumn(
                        value = minute,
                        label = "分",
                        onIncrement = { minute = (minute + 5) % 60 },
                        onDecrement = { minute = (minute + 55) % 60 },
                    )
                }
            }

            Button(
                onClick = { onConfirm(hour, minute) },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
            ) {
                Text(
                    text = String.format(Locale.US, "确认添加 %02d:%02d 提醒", hour, minute),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun TimeDrumColumn(
    value: Int,
    label: String,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        IconButton(onClick = onIncrement) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "加")
        }
        Text(
            text = String.format(Locale.US, "%02d", value),
            style = TextStyle(
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onBackground,
                fontFeatureSettings = "tnum",
            ),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        IconButton(onClick = onDecrement) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "减")
        }
    }
}

@Composable
private fun ReminderSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
        )
    }
}
