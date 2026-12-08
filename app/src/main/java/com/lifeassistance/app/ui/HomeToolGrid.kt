package com.lifeassistance.app.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridItemInfo
import androidx.compose.foundation.lazy.grid.LazyGridLayoutInfo
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.lifeassistance.core.toolapi.ToolPlugin
import kotlin.math.roundToInt

private class ToolCardDrag(val id: String, val anchor: Offset, val size: IntSize, pointer: Offset) {
    var pointer by mutableStateOf(pointer)
}

@Composable
internal fun HomeToolGrid(
    tools: List<ToolPlugin>,
    onMove: (String, String) -> Boolean,
    trackedToolId: String,
    revealTrackedTool: Boolean,
    onTrackedToolRevealed: () -> Unit,
    onTrackedToolVisibilityChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    card: @Composable (ToolPlugin, isPreview: Boolean) -> Unit,
) {
    val grid = rememberLazyGridState()
    val move by rememberUpdatedState(onMove)
    val reportVisibility by rememberUpdatedState(onTrackedToolVisibilityChanged)
    val haptics = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val density = LocalDensity.current
    val edge = with(density) { 48.dp.toPx() }
    val maxScroll = with(density) { 12.dp.toPx() }
    var drag by remember { mutableStateOf<ToolCardDrag?>(null) }
    val targetKey by remember(grid, rtl) {
        derivedStateOf { drag?.let { grid.layoutInfo.toolAt(it.pointer, rtl)?.key } }
    }
    val scrollSpeed by remember(grid, edge, maxScroll) {
        derivedStateOf {
            val pointer = drag?.pointer ?: return@derivedStateOf 0f
            val height = grid.layoutInfo.viewportSize.height
            when {
                pointer.y < edge -> -maxScroll * (1 - pointer.y / edge).coerceIn(0f, 1f)
                pointer.y > height - edge -> maxScroll * (1 - (height - pointer.y) / edge).coerceIn(0f, 1f)
                else -> 0f
            }
        }
    }
    LaunchedEffect(scrollSpeed) {
        if (scrollSpeed == 0f) return@LaunchedEffect
        while (grid.scrollBy(scrollSpeed) != 0f) withFrameNanos { }
    }
    LaunchedEffect(grid, trackedToolId) {
        snapshotFlow {
            val layout = grid.layoutInfo
            layout.totalItemsCount == 0 || layout.visibleItemsInfo.any { item ->
                item.key == trackedToolId && item.offset.y < layout.viewportEndOffset &&
                    item.offset.y + item.size.height > layout.viewportStartOffset
            }
        }.collect { reportVisibility(it) }
    }
    LaunchedEffect(revealTrackedTool, tools) {
        if (!revealTrackedTool) return@LaunchedEffect
        val index = tools.indexOfFirst { it.id == trackedToolId }
        if (index >= 0) {
            grid.scrollToItem(index)
            onTrackedToolRevealed()
        }
    }

    val cardShape = RoundedCornerShape(18.dp)
    Box(modifier.fillMaxWidth().clipToBounds()) {
        LazyVerticalGrid(
            columns = GridCells.Fixed(2),
            state = grid,
            contentPadding = PaddingValues(bottom = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.matchParentSize().pointerInput(grid, rtl, haptics) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { pointer ->
                        val layout = grid.layoutInfo
                        val item = layout.toolAt(pointer, rtl)
                        if (item != null) {
                            val start = item.topLeft(layout.viewportSize.width, rtl)
                            drag = ToolCardDrag(item.key as String, pointer - start, item.size, pointer)
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    },
                    onDrag = { change, _ -> drag?.pointer = change.position },
                    onDragCancel = { drag = null },
                    onDragEnd = {
                        val active = drag
                        drag = null
                        if (active != null) {
                            val target = grid.layoutInfo.toolAt(active.pointer, rtl)
                            (target?.key as? String)?.let { move(active.id, it) }
                        }
                    },
                )
            },
        ) {
            itemsIndexed(tools, key = { _, tool -> tool.id }) { index, tool ->
                val isDragged = drag?.id == tool.id
                val isTarget = !isDragged && targetKey == tool.id
                Box(
                    Modifier.animateItem()
                        .alpha(if (isDragged) 0.3f else 1f)
                        .then(if (isTarget) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, cardShape) else Modifier)
                        .semantics {
                            customActions = buildList {
                                tools.getOrNull(index - 1)?.let { previous ->
                                    add(CustomAccessibilityAction("向前移动${tool.title}") { move(tool.id, previous.id) })
                                }
                                tools.getOrNull(index + 1)?.let { next ->
                                    add(CustomAccessibilityAction("向后移动${tool.title}") { move(tool.id, next.id) })
                                }
                            }
                        },
                ) {
                    card(tool, false)
                }
            }
        }

        drag?.let { active ->
            val tool = tools.firstOrNull { it.id == active.id } ?: return@let
            Box(
                Modifier.absoluteOffset {
                    val start = active.pointer - active.anchor
                    IntOffset(start.x.roundToInt(), start.y.roundToInt())
                }
                    .size(with(density) { active.size.width.toDp() }, with(density) { active.size.height.toDp() })
                    .shadow(12.dp, cardShape)
                    .clearAndSetSemantics { },
            ) {
                card(tool, true)
            }
        }
    }
}

private fun LazyGridLayoutInfo.toolAt(pointer: Offset, rtl: Boolean): LazyGridItemInfo? =
    visibleItemsInfo.firstOrNull { item ->
        val start = item.topLeft(viewportSize.width, rtl)
        pointer.x >= start.x && pointer.x < start.x + item.size.width &&
            pointer.y >= start.y && pointer.y < start.y + item.size.height
    }

private fun LazyGridItemInfo.topLeft(viewportWidth: Int, rtl: Boolean): Offset {
    val left = if (rtl) viewportWidth - offset.x - size.width else offset.x
    return Offset(left.toFloat(), offset.y.toFloat())
}
