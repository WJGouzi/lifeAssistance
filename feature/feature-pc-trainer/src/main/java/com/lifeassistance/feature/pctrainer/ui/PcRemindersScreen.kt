package com.lifeassistance.feature.pctrainer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.notify.ReminderRepeatMode
import com.lifeassistance.core.notify.ReminderRepeatSchedule
import com.lifeassistance.core.ui.BackNavigationHeader
import com.lifeassistance.core.ui.ReminderRepeatLabel
import com.lifeassistance.feature.pctrainer.data.DEFAULT_CUSTOM_REMINDER_TITLE
import com.lifeassistance.feature.pctrainer.data.PcReminderPreset
import com.lifeassistance.feature.pctrainer.data.PcTrainerReminderCoordinator
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.data.PcTrainerState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale
import javax.inject.Inject
import kotlin.math.abs
import kotlin.math.roundToInt

@HiltViewModel
class PcRemindersViewModel @Inject constructor(
    private val repository: PcTrainerRepository,
    private val coordinator: PcTrainerReminderCoordinator,
) : ViewModel() {
    val state = repository.state.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PcTrainerState(),
    )

    val repeatSchedule = coordinator.repeatSchedule.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ReminderRepeatSchedule(),
    )

    suspend fun setRepeatSchedule(schedule: ReminderRepeatSchedule) {
        coordinator.setRepeatSchedule(schedule)
    }

    fun hasActivePlan(state: PcTrainerState): Boolean = repository.resolveActivePlan(state) != null

    suspend fun setReminderEnabled(preset: PcReminderPreset?, time: String, enabled: Boolean) {
        if (preset == null) coordinator.setCustomEnabled(time, enabled)
        else coordinator.setPresetEnabled(preset, enabled)
    }

    suspend fun saveReminder(preset: PcReminderPreset?, oldTime: String?, time: LocalTime, title: String): Boolean {
        if (preset == null) return coordinator.saveCustom(oldTime, time, title)
        coordinator.savePreset(preset, time, title)
        return true
    }

    suspend fun deleteReminder(preset: PcReminderPreset?, customTime: String?) {
        if (preset != null) coordinator.deletePreset(preset)
        else if (customTime != null) coordinator.deleteCustom(customTime)
    }
}

private data class TimePickerTarget(
    val preset: PcReminderPreset? = null,
    val customTime: String? = null,
    val title: String,
    val time: LocalTime,
)

private data class ReminderListItem(
    val preset: PcReminderPreset?,
    val title: String,
    val timeText: String,
    val enabled: Boolean,
)

@Composable
fun PcRemindersScreen(
    onBack: () -> Unit,
    viewModel: PcRemindersViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val repeatSchedule by viewModel.repeatSchedule.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var pickerTarget by remember { mutableStateOf<TimePickerTarget?>(null) }
    var saving by remember { mutableStateOf(false) }
    var pickerError by remember { mutableStateOf<String?>(null) }
    val reminders = remember(state) {
        buildList {
            for (preset in PcReminderPreset.entries) {
                if (preset.id in state.deletedReminderPresets) continue
                add(
                    ReminderListItem(
                        preset = preset,
                        title = state.presetTitle(preset),
                        timeText = state.presetTime(preset),
                        enabled = state.presetEnabled(preset),
                    )
                )
            }
            for (time in state.customReminderTimes) {
                add(
                    ReminderListItem(
                        preset = null,
                        title = state.customTitle(time),
                        timeText = time,
                        enabled = state.customReminderEnabled(time),
                    )
                )
            }
        }.sortedBy { LocalTime.parse(it.timeText) }
    }

    fun deleteReminder(preset: PcReminderPreset?, customTime: String?, title: String) {
        scope.launch {
            viewModel.deleteReminder(preset, customTime)
            snackbarHostState.showSnackbar("已删除$title")
        }
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            modifier = if (pickerTarget == null) Modifier else Modifier.clearAndSetSemantics {},
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp)) {
                        Button(
                            onClick = {
                                pickerTarget = TimePickerTarget(title = DEFAULT_CUSTOM_REMINDER_TITLE, time = LocalTime.now())
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.size(4.dp))
                            Text("添加自定义提醒时间", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(innerPadding).statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                BackNavigationHeader("训练定时提醒", onBack) {
                    ReminderRepeatLabel(
                        label = repeatSchedule.topBarLabel,
                        selectedModeIndex = repeatSchedule.mode.ordinal,
                        customDaysMask = repeatSchedule.customDaysMask,
                        onSelectEveryDay = {
                            scope.launch {
                                viewModel.setRepeatSchedule(repeatSchedule.copy(mode = ReminderRepeatMode.EVERY_DAY))
                                snackbarHostState.showSnackbar("已切换为每天提醒")
                            }
                        },
                        onSelectWorkdays = {
                            scope.launch {
                                viewModel.setRepeatSchedule(repeatSchedule.copy(mode = ReminderRepeatMode.WORKDAYS))
                                snackbarHostState.showSnackbar("已切换为工作日提醒")
                            }
                        },
                        onSelectCustomDays = { mask ->
                            scope.launch {
                                viewModel.setRepeatSchedule(ReminderRepeatSchedule(ReminderRepeatMode.CUSTOM, mask))
                                snackbarHostState.showSnackbar("已更新自定义提醒日期")
                            }
                        },
                    )
                }
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (!viewModel.hasActivePlan(state)) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                            border = BorderStroke(1.dp, Color(0xFFF59E0B).copy(alpha = 0.45f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "启用与系统性别一致的训练计划后，才会收到定时提醒。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            )
                        }
                    }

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
                            reminders.forEach { reminder ->
                                val customTime = reminder.timeText.takeIf { reminder.preset == null }
                                key(reminder.preset?.id ?: reminder.timeText) {
                                    SwipeToDeleteReminderRow(
                                        title = reminder.title,
                                        onDelete = { deleteReminder(reminder.preset, customTime, reminder.title) },
                                    ) {
                                        ReminderRow(
                                            title = reminder.title,
                                            subtitle = reminder.preset?.subtitle,
                                            timeText = reminder.timeText,
                                            checked = reminder.enabled,
                                            onEdit = {
                                                pickerTarget = TimePickerTarget(
                                                    preset = reminder.preset,
                                                    customTime = customTime,
                                                    title = reminder.title,
                                                    time = LocalTime.parse(reminder.timeText),
                                                )
                                            },
                                            onCheckedChange = { enabled ->
                                                scope.launch {
                                                    viewModel.setReminderEnabled(reminder.preset, reminder.timeText, enabled)
                                                    val message = if (enabled) {
                                                        "已开启 ${reminder.timeText} 每日提醒"
                                                    } else {
                                                        "已关闭 ${reminder.timeText} 提醒"
                                                    }
                                                    snackbarHostState.showSnackbar(message)
                                                }
                                            },
                                        )
                                    }
                                }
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
                            text = "点击提醒可修改标题和时间，左滑可删除。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(14.dp),
                        )
                    }
                }
            }
        }

        pickerTarget?.let { target ->
            val isEditing = target.preset != null || target.customTime != null
            VivoWheelTimePickerSheet(
                title = target.title,
                initialHour = target.time.hour,
                initialMinute = target.time.minute,
                isEditing = isEditing,
                saving = saving,
                error = pickerError,
                onChange = { pickerError = null },
                onDismiss = {
                    if (!saving) {
                        pickerError = null
                        pickerTarget = null
                    }
                },
                onConfirm = { title, hour, minute ->
                    val time = LocalTime.of(hour, minute)
                    val displayTime = PcTrainerReminderCoordinator.formatTime(time)
                    val normalizedTitle = title.trim().ifBlank { target.preset?.title ?: DEFAULT_CUSTOM_REMINDER_TITLE }
                    saving = true
                    scope.launch {
                        val saved = try {
                            viewModel.saveReminder(target.preset, target.customTime, time, normalizedTitle)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            pickerError = "暂时无法保存提醒，请重试。"
                            return@launch
                        } finally {
                            saving = false
                        }
                        if (saved) {
                            pickerTarget = null
                            pickerError = null
                            val action = if (isEditing) "已保存" else "已添加"
                            snackbarHostState.showSnackbar("$action $displayTime $normalizedTitle")
                        } else {
                            pickerError = "该时间已有自定义提醒，请换个时间。"
                        }
                    }
                },
            )
        }
    }
}

@Composable
private fun SwipeToDeleteReminderRow(
    title: String,
    onDelete: () -> Unit,
    content: @Composable () -> Unit,
) {
    val deleteWidthDp = 76.dp
    val deleteWidthPx = with(LocalDensity.current) { deleteWidthDp.toPx() }
    var offsetX by remember { mutableFloatStateOf(0f) }
    val animatedOffset = animateFloatAsState(offsetX, label = "提醒滑动位置")

    Box(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).clip(RoundedCornerShape(12.dp))
            .semantics {
                customActions = listOf(CustomAccessibilityAction("删除$title") {
                    onDelete()
                    true
                })
            },
    ) {
        if (offsetX < 0f) {
            Box(
                modifier = Modifier.align(Alignment.CenterEnd).width(deleteWidthDp).fillMaxHeight()
                    .background(Color(0xFFEF4444)).clickable(onClick = onDelete),
                contentAlignment = Alignment.Center,
            ) {
                Text("删除", style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
                .offset { IntOffset(animatedOffset.value.roundToInt(), 0) }
                .pointerInput(deleteWidthPx) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, dragAmount ->
                            change.consume()
                            offsetX = (offsetX + dragAmount).coerceIn(-deleteWidthPx, 0f)
                        },
                        onDragEnd = {
                            offsetX = if (offsetX < -deleteWidthPx * 0.4f) -deleteWidthPx else 0f
                        },
                        onDragCancel = { offsetX = 0f },
                    )
                },
            content = content,
        )
    }
}

/**
 * vivo OriginOS-inspired smooth vertical wheel time picker (24h hour & minute wheels)
 * with infinite circular scrolling, snap physics, graduated scale/alpha fade, and haptics.
 */
@Composable
private fun VivoWheelTimePickerSheet(
    title: String,
    initialHour: Int,
    initialMinute: Int,
    isEditing: Boolean,
    saving: Boolean,
    error: String?,
    onChange: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (String, Int, Int) -> Unit,
) {
    var editedTitle by remember(title) { mutableStateOf(title) }
    var hour by remember(initialHour, initialMinute) { mutableIntStateOf(initialHour) }
    var minute by remember(initialHour, initialMinute) { mutableIntStateOf(initialMinute) }
    val keyboard = LocalSoftwareKeyboardController.current

    BackHandler {}
    DisposableEffect(keyboard) {
        onDispose { keyboard?.hide() }
    }

    Box(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.32f))
            .semantics { paneTitle = "时间选择器" },
        contentAlignment = Alignment.BottomCenter,
    ) {
        Box(
            Modifier.matchParentSize()
                .clickable(interactionSource = null, indication = null, enabled = !saving, onClick = onDismiss)
                .semantics { contentDescription = "关闭时间选择器" },
        )
        Surface(
            modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth().statusBarsPadding().imePadding(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(
                    modifier = Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    OutlinedTextField(
                        value = editedTitle,
                        onValueChange = { value ->
                            if (value.length <= 40) editedTitle = value
                        },
                        label = { Text("提醒标题") },
                        leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                        singleLine = true,
                        enabled = !saving,
                        textStyle = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { keyboard?.hide() }),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    // vivo-style infinite vertical wheel picker
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // Subtle center highlight band
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WheelNumberColumn(
                                    count = 24,
                                    initialValue = initialHour,
                                    onValueChanged = {
                                        if (hour != it) onChange()
                                        hour = it
                                    },
                                )
                                Text(
                                    text = "时",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                WheelNumberColumn(
                                    count = 60,
                                    initialValue = initialMinute,
                                    onValueChanged = {
                                        if (minute != it) onChange()
                                        minute = it
                                    },
                                )
                                Text(
                                    text = "分",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium,
                                )
                            }
                        }
                    }

                    if (error != null) {
                        Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                val timeText = PcTrainerReminderCoordinator.formatTime(LocalTime.of(hour, minute))
                Button(
                    enabled = !saving,
                    onClick = { onConfirm(editedTitle, hour, minute) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = if (isEditing) "保存 $timeText 提醒" else "添加 $timeText 提醒",
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun WheelNumberColumn(
    count: Int,
    initialValue: Int,
    onValueChanged: (Int) -> Unit,
) {
    val itemHeightDp = 46.dp
    val visibleCount = 5
    val totalHeightDp = itemHeightDp * visibleCount
    val verticalPaddingDp = itemHeightDp * (visibleCount / 2)

    val halfRange = (Int.MAX_VALUE / 2) - ((Int.MAX_VALUE / 2) % count)
    val initialIndex = halfRange + initialValue.coerceIn(0, count - 1)

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialIndex)
    val flingBehavior = rememberSnapFlingBehavior(lazyListState = listState)
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    val centerIndex by remember {
        derivedStateOf {
            val layoutInfo = listState.layoutInfo
            val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
            layoutInfo.visibleItemsInfo.minByOrNull { item ->
                abs((item.offset + item.size / 2) - viewportCenter)
            }?.index ?: listState.firstVisibleItemIndex
        }
    }

    // Emit value changes as the wheel snaps/scrolls across items
    LaunchedEffect(listState) {
        var initialized = false
        snapshotFlow { centerIndex }
            .distinctUntilChanged()
            .collect { idx ->
                val value = ((idx % count) + count) % count
                if (initialized) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onValueChanged(value)
                } else {
                    initialized = true
                }
            }
    }

    LazyColumn(
        state = listState,
        flingBehavior = flingBehavior,
        contentPadding = PaddingValues(vertical = verticalPaddingDp),
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(84.dp)
            .height(totalHeightDp),
    ) {
        items(count = Int.MAX_VALUE, key = { it }) { index ->
            val value = ((index % count) + count) % count
            val distance = abs(index - centerIndex)
            val scale = when (distance) {
                0 -> 1f
                1 -> 0.78f
                2 -> 0.58f
                else -> 0.48f
            }
            val alpha = when (distance) {
                0 -> 1f
                1 -> 0.36f
                2 -> 0.14f
                else -> 0.05f
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(itemHeightDp)
                    .clickable(enabled = distance != 0) {
                        scope.launch { listState.animateScrollToItem(index) }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = String.format(Locale.US, "%02d", value),
                    style = TextStyle(
                        fontSize = 36.sp,
                        fontWeight = if (distance == 0) FontWeight.Bold else FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFeatureSettings = "tnum",
                    ),
                    modifier = Modifier.graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    },
                )
            }
        }
    }
}

@Composable
private fun ReminderRow(
    title: String,
    timeText: String,
    subtitle: String? = null,
    checked: Boolean,
    onEdit: () -> Unit,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f).clip(RoundedCornerShape(8.dp)).clickable(onClick = onEdit)
                .heightIn(min = 52.dp).padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Medium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (subtitle != null) {
                    Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                    Icon(
                        Icons.Rounded.Edit,
                        contentDescription = "修改标题和时间",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.semantics { contentDescription = "$title $timeText 开关" },
        )
    }
}
