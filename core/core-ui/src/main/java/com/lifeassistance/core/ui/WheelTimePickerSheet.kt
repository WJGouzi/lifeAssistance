package com.lifeassistance.core.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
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
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import java.time.LocalTime
import java.util.Locale
import kotlin.math.abs

/**
 * PC 肌、肩颈提醒和简报共用的 24 小时时分滚轮。
 * onConfirm 返回错误文案时保留草稿。关闭时将确认的时分交给 onClose，取消时传 null。
 */
@Composable
fun WheelTimePickerSheet(
    initialTime: LocalTime,
    title: String,
    isEditing: Boolean = true,
    editTitle: Boolean = true,
    onClose: (LocalTime?) -> Unit,
    onConfirm: suspend (String, LocalTime) -> String?,
) {
    val scope = rememberCoroutineScope()
    var editedTitle by remember(title) { mutableStateOf(title) }
    var hour by remember(initialTime) { mutableIntStateOf(initialTime.hour) }
    var minute by remember(initialTime) { mutableIntStateOf(initialTime.minute) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    BackHandler { if (!saving) onClose(null) }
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
                .clickable(interactionSource = null, indication = null, enabled = !saving) { onClose(null) }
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
                    if (editTitle) {
                        OutlinedTextField(
                            value = editedTitle,
                            onValueChange = { value ->
                                if (value.length <= 40 || value.length < editedTitle.length) {
                                    editedTitle = value
                                    error = null
                                }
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
                    } else {
                        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.fillMaxWidth())
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(230.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        // 以两条分隔线标出居中选项。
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
                                    initialValue = initialTime.hour,
                                    onValueChanged = {
                                        if (hour != it) error = null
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
                                    initialValue = initialTime.minute,
                                    onValueChanged = {
                                        if (minute != it) error = null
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

                    error?.let {
                        Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                val selected = LocalTime.of(hour, minute)
                val timeText = selected.toString()
                Button(
                    enabled = !saving,
                    onClick = {
                        if (saving) return@Button
                        saving = true
                        scope.launch {
                            try {
                                error = onConfirm(editedTitle, selected)
                                if (error == null) onClose(selected)
                            } catch (e: CancellationException) {
                                throw e
                            } catch (_: Exception) {
                                error = "暂时无法保存，请重试。"
                            } finally {
                                saving = false
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    Text(
                        text = when {
                            !editTitle -> "确定 $timeText"
                            isEditing -> "保存 $timeText 提醒"
                            else -> "添加 $timeText 提醒"
                        },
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

    // 首次定位不振动，滚动期间只在居中项变化时反馈。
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
