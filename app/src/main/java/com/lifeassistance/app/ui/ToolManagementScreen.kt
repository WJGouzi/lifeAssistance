package com.lifeassistance.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragIndicator
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.toolapi.ToolAvailability
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.ui.BackNavigationHeader
import kotlinx.coroutines.launch

private enum class ToolManagementExit { Back, Training }
private const val SAVE_BLOCKED_MESSAGE = "工具任务结束后才能保存显示状态。"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolManagementScreen(
    onBack: () -> Unit,
    onOpenTraining: () -> Unit,
    trainingExitRequested: Boolean,
    onTrainingExitRequestConsumed: () -> Unit,
    viewModel: ToolManagementViewModel = hiltViewModel(),
) {
    val savedLayout by viewModel.toolLayout.collectAsStateWithLifecycle()
    val availability by viewModel.availability.collectAsStateWithLifecycle()
    val draft = viewModel.draft
    val editing = draft != null
    val layout = draft?.layout ?: savedLayout
    var pickerToolId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftIcon by rememberSaveable { mutableStateOf<HomeToolIcon?>(null) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    var pendingExit by rememberSaveable { mutableStateOf<ToolManagementExit?>(null) }
    var saveBlocked by rememberSaveable { mutableStateOf(false) }
    val dragState = remember { ToolListDragState() }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    fun leave(destination: ToolManagementExit) {
        pendingExit = null
        saveBlocked = false
        when (destination) {
            ToolManagementExit.Back -> onBack()
            ToolManagementExit.Training -> onOpenTraining()
        }
    }

    fun requestExit(destination: ToolManagementExit) {
        if (viewModel.draft == null) leave(destination)
        else if (pendingExit == null) {
            saveBlocked = false
            pendingExit = destination
        }
    }

    val goBack = {
        if (dragState.active?.dragging == true) dragState.active = null
        else requestExit(ToolManagementExit.Back)
    }
    BackHandler(enabled = editing, onBack = goBack)
    LaunchedEffect(trainingExitRequested) {
        if (trainingExitRequested) {
            onTrainingExitRequestConsumed()
            dragState.active = null
            requestExit(ToolManagementExit.Training)
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbars) },
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        containerColor = MaterialTheme.colorScheme.background,
    ) { _ ->
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            BackNavigationHeader("工具管理", goBack) {
                if (editing) {
                    IconButton(onClick = {
                        dragState.active = null
                        if (!viewModel.save()) scope.launch { snackbars.showSnackbar(SAVE_BLOCKED_MESSAGE) }
                    }) {
                        Icon(Icons.Rounded.Check, "完成编辑", tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }
            Text(
                "首页工具",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            ReorderableToolList(
                layout = layout,
                editing = editing,
                dragState = dragState,
                onEdit = viewModel::beginEditing,
                onMove = viewModel::move,
                modifier = Modifier.weight(1f, fill = false),
            ) { tool, moveBy ->
                ManagedToolRow(
                    tool = tool,
                    customIcon = layout.icons[tool.id],
                    availability = availability,
                    hidden = tool.id in (draft?.hiddenIds ?: availability.hiddenIds),
                    editing = editing,
                    onSetVisible = { visible ->
                        if (!viewModel.setVisible(tool.id, visible)) {
                            scope.launch { snackbars.showSnackbar("工具任务结束后可更改首页显示") }
                        }
                    },
                    onIcon = {
                        draftIcon = layout.icons[tool.id]
                        pickerToolId = tool.id
                    },
                    onMoveBy = moveBy,
                )
            }
            Text(
                if (editing) "拖动把手排序，点左侧换图标，点勾保存。" else "长按工具可调整顺序或更换图标。",
                modifier = Modifier.padding(horizontal = 12.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (editing) {
                TextButton(onClick = { confirmRestore = true }) { Text("恢复默认") }
            }
        }
    }

    val pickerTool = layout.tools.firstOrNull { it.id == pickerToolId }
    if (pickerTool != null) {
        ToolManagementSheet(
            title = "更换图标",
            action = "应用",
            onDismiss = { pickerToolId = null },
            onConfirm = {
                viewModel.setIcon(pickerTool.id, draftIcon)
                pickerToolId = null
            },
        ) {
            ToolIconPicker(pickerTool, draftIcon, onSelect = { draftIcon = it })
        }
    }
    if (confirmRestore) {
        ToolManagementSheet(
            title = "恢复默认布局？",
            action = "恢复默认",
            onDismiss = { confirmRestore = false },
            onConfirm = {
                confirmRestore = false
                viewModel.restoreDefaults()
            },
        ) {
            Text(
                "保存后，所有工具都会重新显示在首页，并恢复默认顺序和图标。原先开启的定时推送将恢复。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    val destination = pendingExit
    if (destination != null && pickerTool == null && !confirmRestore) {
        val dirty = viewModel.hasChanges()
        ToolManagementSheet(
            title = if (dirty) "保存修改后退出？" else "退出编辑？",
            action = if (dirty) "保存并退出" else "退出",
            cancelLabel = "继续编辑",
            onDismiss = { pendingExit = null; saveBlocked = false },
            onConfirm = {
                if (viewModel.save()) leave(destination)
                else saveBlocked = true
            },
            onDiscard = if (dirty) ({ viewModel.discard(); leave(destination) }) else null,
        ) {
            Text(
                if (dirty) "工具布局还有待保存的修改。" else "当前没有待保存的修改。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (saveBlocked) Text(SAVE_BLOCKED_MESSAGE, color = MaterialTheme.colorScheme.error)
        }
    }
}

@Composable
private fun ManagedToolRow(
    tool: ToolPlugin,
    customIcon: HomeToolIcon?,
    availability: ToolAvailability,
    hidden: Boolean,
    editing: Boolean,
    onSetVisible: (Boolean) -> Unit,
    onIcon: () -> Unit,
    onMoveBy: (Int) -> Boolean,
) {
    val busy = tool.id in availability.busyIds
    val note = when {
        busy -> "任务结束后可更改"
        tool.id in availability.hiddenIds && tool.hasScheduledReminders -> "定时推送已暂停"
        else -> null
    }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 72.dp).padding(start = 12.dp, end = if (editing) 5.dp else 12.dp, top = 9.dp, bottom = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            val label = "更换${tool.title}图标"
            ToolIconTile(tool, customIcon, modifier = if (editing) {
                Modifier.clickable(role = Role.Button, onClick = onIcon).semantics { contentDescription = label }
            } else Modifier)
            if (editing) {
                Surface(
                    modifier = Modifier.align(Alignment.BottomEnd).size(15.dp),
                    shape = RoundedCornerShape(4.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Edit, null, Modifier.size(10.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(tool.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            if (note != null) Text(note, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        VisibilitySwitch(tool.title, !hidden, !busy, onSetVisible)
        if (editing) {
            Box(
                modifier = Modifier.size(40.dp).onKeyEvent {
                    if (it.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (it.key) {
                        Key.DirectionUp -> onMoveBy(-1)
                        Key.DirectionDown -> onMoveBy(1)
                        else -> false
                    }
                }.focusable(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.DragIndicator, "调整${tool.title}顺序", tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun VisibilitySwitch(title: String, visible: Boolean, enabled: Boolean, onSetVisible: (Boolean) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = if (visible) colors.onPrimaryContainer else colors.onSurfaceVariant
    val track = if (visible) colors.primaryContainer else colors.surfaceVariant
    val dot: @Composable () -> Unit = { Box(Modifier.size(16.dp).background(content, CircleShape)) }
    val label = "在首页显示$title"
    Box(
        Modifier.size(width = 64.dp, height = 48.dp)
            .toggleable(visible, enabled = enabled, role = Role.Switch, onValueChange = onSetVisible)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier.fillMaxWidth().alpha(if (enabled) 1f else 0.55f).background(track, CircleShape)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (!visible) dot()
            Text(if (visible) "显示" else "隐藏", color = content, style = MaterialTheme.typography.labelSmall)
            if (visible) dot()
        }
    }
}

@Composable
private fun ToolIconTile(tool: ToolPlugin, customIcon: HomeToolIcon?, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.size(44.dp).background(MaterialTheme.colorScheme.surfaceVariant, shape),
        contentAlignment = Alignment.Center,
    ) {
        ToolCardIcon(tool.icon, customIcon, size = 25)
    }
}

@Composable
private fun ToolIconPicker(tool: ToolPlugin, selected: HomeToolIcon?, onSelect: (HomeToolIcon?) -> Unit) {
    Row(
        Modifier.fillMaxWidth().border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp)).padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ToolIconTile(tool, selected)
        Column {
            Text(tool.title, fontWeight = FontWeight.Bold)
            Text("首页图标预览", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val options = listOf(null) + HomeToolIcon.entries
    options.chunked(4).forEach { row ->
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            row.forEach { icon ->
                val chosen = selected == icon
                val shape = RoundedCornerShape(12.dp)
                val color = if (chosen) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant
                val border = if (chosen) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                Column(
                    Modifier.weight(1f).background(color, shape).border(1.dp, border, shape)
                        .selectable(chosen, role = Role.RadioButton, onClick = { onSelect(icon) }).padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    ToolCardIcon(tool.icon, icon, size = 22)
                    Text(icon?.label ?: "默认", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolManagementSheet(
    title: String,
    action: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    cancelLabel: String = "取消",
    onDiscard: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        dragHandle = null,
    ) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                IconButton(onClick = onDismiss) { Icon(Icons.Rounded.Close, "关闭") }
            }
            content()
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text(cancelLabel) }
                Button(onClick = onConfirm, modifier = Modifier.weight(1f)) { Text(action) }
            }
            if (onDiscard != null) {
                TextButton(onClick = onDiscard, modifier = Modifier.fillMaxWidth()) {
                    Text("放弃并退出", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}
