package com.lifeassistance.app.ui

import android.animation.ValueAnimator
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lifeassistance.core.toolapi.ToolPlugin
import kotlin.math.roundToInt

internal class ToolListDragState {
    var active by mutableStateOf<ToolRowDrag?>(null)
}

internal class ToolRowDrag(
    val id: String,
    val initialTop: Int,
    val height: Int,
    val anchor: Float,
    initialOrder: List<String>,
    initialPointer: Float,
) {
    var order by mutableStateOf(initialOrder)
    var y by mutableFloatStateOf(initialPointer - anchor)
    var dragging by mutableStateOf(true)
    var targetTop = initialTop
}

@Composable
internal fun ReorderableToolList(
    layout: HomeToolLayoutState,
    editing: Boolean,
    dragState: ToolListDragState,
    onEdit: () -> Unit,
    onMove: (String, String) -> Boolean,
    modifier: Modifier = Modifier,
    row: @Composable (ToolPlugin, (Int) -> Boolean) -> Unit,
) {
    val list = rememberLazyListState()
    val latestLayout by rememberUpdatedState(layout)
    val isEditing by rememberUpdatedState(editing)
    val edit by rememberUpdatedState(onEdit)
    val move by rememberUpdatedState(onMove)
    val haptics = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val edge = with(density) { 40.dp.toPx() }
    val maxScroll = with(density) { 12.dp.toPx() }
    val motion = remember { ValueAnimator.areAnimatorsEnabled() }
    val drag = dragState.active
    val toolsById = layout.tools.associateBy { it.id }
    val order = if (drag?.dragging == true) drag.order.mapNotNull(toolsById::get) else layout.tools
    val shape = RoundedCornerShape(18.dp)
    val colors = MaterialTheme.colorScheme

    LaunchedEffect(drag, drag?.dragging, editing) {
        if (drag == null) return@LaunchedEffect
        if (drag.dragging) {
            while (dragState.active === drag && drag.dragging) {
                withFrameNanos { }
                val height = list.layoutInfo.viewportSize.height
                val pointer = drag.y + drag.anchor
                val speed = when {
                    pointer < edge -> -maxScroll * (1 - pointer / edge).coerceIn(0f, 1f)
                    pointer > height - edge -> maxScroll * (1 - (height - pointer) / edge).coerceIn(0f, 1f)
                    else -> 0f
                }
                if (speed != 0f && list.scrollBy(speed) != 0f) updateToolDropPosition(drag, list.layoutInfo)
            }
        } else {
            withFrameNanos { }
            val target = list.layoutInfo.visibleItemsInfo.firstOrNull { it.key == drag.id }?.offset ?: drag.targetTop
            if (motion) {
                Animatable(drag.y).animateTo(
                    target.toFloat(),
                    spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMedium),
                ) { drag.y = value }
            }
            if (dragState.active === drag) dragState.active = null
        }
    }

    Box(modifier.fillMaxWidth()) {
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxWidth()
                .background(colors.surface, shape).border(1.dp, colors.outline, shape)
                .pointerInput(list, haptics, rtl) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                        val hit = list.layoutInfo.visibleItemsInfo.firstOrNull {
                            down.position.y >= it.offset && down.position.y < it.offset + it.size
                        } ?: return@awaitEachGesture
                        val pointerX = if (rtl) size.width - down.position.x else down.position.x
                        val fromRight = size.width - pointerX
                        val inGrip = isEditing && fromRight < 45.dp.toPx()
                        val inSwitch = fromRight < (if (isEditing) 126.dp else 84.dp).toPx() && !inGrip
                        if (inSwitch || (isEditing && pointerX < 60.dp.toPx())) return@awaitEachGesture

                        val pressed = if (inGrip) down else awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
                        val id = hit.key as? String ?: return@awaitEachGesture
                        val ids = latestLayout.tools.map { it.id }
                        if (id !in ids) return@awaitEachGesture
                        pressed.consume()
                        edit()
                        if (!inGrip) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        val active = ToolRowDrag(id, hit.offset, hit.size, pressed.position.y - hit.offset, ids, pressed.position.y)
                        dragState.active = active
                        try {
                            while (dragState.active === active) {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                val change = event.changes.firstOrNull { it.id == pressed.id } ?: break
                                if (change.isConsumed) break
                                if (!change.pressed) {
                                    change.consume()
                                    val targetId = ids[active.order.indexOf(id)]
                                    move(id, targetId)
                                    active.dragging = false
                                    return@awaitEachGesture
                                }
                                change.consume()
                                active.y = change.position.y - active.anchor
                                updateToolDropPosition(active, list.layoutInfo)
                            }
                        } finally {
                            if (dragState.active === active && active.dragging) {
                                active.targetTop = active.initialTop
                                active.dragging = false
                            }
                        }
                    }
                },
        ) {
            itemsIndexed(order, key = { _, tool -> tool.id }) { index, tool ->
                val lifted = drag?.id == tool.id
                val frosted = motion && drag?.dragging == true && !lifted
                val moveBy: (Int) -> Boolean = { step ->
                    order.getOrNull(index + step)?.let { move(tool.id, it.id) } ?: false
                }
                val divider = colors.outline
                val dropFill = colors.primary.copy(alpha = 0.09f)
                val dropStroke = colors.primary.copy(alpha = 0.6f)
                val placeholder = Modifier.drawBehind {
                    val inset = 4.dp.toPx()
                    val origin = Offset(inset, inset)
                    val bounds = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
                    val corners = CornerRadius(14.dp.toPx())
                    drawRoundRect(dropFill, origin, bounds, corners)
                    drawRoundRect(dropStroke, origin, bounds, corners, style = Stroke(
                        width = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())),
                    ))
                }
                Box(
                    Modifier.fillMaxWidth()
                        .animateItem(fadeInSpec = null, fadeOutSpec = null)
                        .drawBehind {
                            if (index > 0) drawLine(divider, Offset(60.dp.toPx(), 0f), Offset(size.width - 12.dp.toPx(), 0f))
                        }
                        .then(if (lifted && drag?.dragging == true) placeholder else Modifier),
                ) {
                    Box(
                        if (lifted) {
                            Modifier.graphicsLayer { alpha = 0f }.clearAndSetSemantics { }
                        } else {
                            Modifier.semantics {
                                if (!editing) {
                                    onLongClick(label = "编辑工具列表") { onEdit(); true }
                                } else {
                                    customActions = buildList {
                                        if (index > 0) add(CustomAccessibilityAction("上移${tool.title}") { moveBy(-1) })
                                        if (index + 1 < order.size) add(CustomAccessibilityAction("下移${tool.title}") { moveBy(1) })
                                    }
                                }
                            }.then(if (frosted) Modifier.frostToolRow(colors.surface) else Modifier)
                        },
                    ) { row(tool, moveBy) }
                }
            }
        }

        val liftedTool = drag?.let { toolsById[it.id] }
        if (drag != null && liftedTool != null) {
            val scale by animateFloatAsState(
                targetValue = if (motion && drag.dragging) 1.045f else 1f,
                animationSpec = spring(dampingRatio = 0.63f, stiffness = Spring.StiffnessMedium),
                label = "Dragged tool scale",
            )
            val rowShape = RoundedCornerShape(14.dp)
            Box(
                Modifier.fillMaxWidth()
                    .offset { IntOffset(0, drag.y.roundToInt()) }
                    .graphicsLayer { scaleX = scale; scaleY = scale }
                    .shadow(8.dp, rowShape)
                    .background(colors.surfaceVariant, rowShape)
                    .border(1.dp, colors.outline, rowShape)
                    .clearAndSetSemantics { },
            ) {
                row(liftedTool) { false }
            }
        }
    }
}

private fun updateToolDropPosition(drag: ToolRowDrag, layout: LazyListLayoutInfo) {
    val index = drag.order.indexOf(drag.id)
    val center = drag.y + drag.height / 2f
    val slot = layout.visibleItemsInfo.firstOrNull { it.key == drag.id }
    val slotCenter = (slot?.offset ?: drag.targetTop) + drag.height / 2f
    val target = if (center < slotCenter) {
        layout.visibleItemsInfo.firstOrNull { it.index < index && center < it.offset + it.size / 2f }
    } else {
        layout.visibleItemsInfo.lastOrNull { it.index > index && center > it.offset + it.size / 2f }
    } ?: return
    drag.targetTop = if (target.index < index) target.offset else target.offset + target.size - drag.height
    drag.order = drag.order.toMutableList().apply { add(target.index, removeAt(index)) }
}

private fun Modifier.frostToolRow(surface: androidx.compose.ui.graphics.Color): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        drawWithContent { drawContent(); drawRect(surface.copy(alpha = 0.22f)) }.blur(1.3.dp)
    } else {
        drawWithContent {
            // Approximate the blur with four translucent samples on Android 9–11.
            val content = this
            drawContent()
            val offset = 1.dp.toPx()
            val bounds = Rect(0f, 0f, size.width, size.height)
            val paint = Paint().apply { alpha = 0.17f }
            for (sample in listOf(Offset(-offset, 0f), Offset(offset, 0f), Offset(0f, -offset), Offset(0f, offset))) {
                drawContext.canvas.saveLayer(bounds, paint)
                translate(sample.x, sample.y) { content.drawContent() }
                drawContext.canvas.restore()
            }
            drawRect(surface.copy(alpha = 0.22f))
        }
    }
