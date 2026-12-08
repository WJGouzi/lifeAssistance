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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeassistance.core.toolapi.ToolAvailability
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.core.ui.BackNavigationHeader
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class ToolManagementViewModel @Inject constructor(
    private val layout: HomeToolLayout,
    private val visibility: ToolVisibility,
) : ViewModel() {
    val toolLayout = layout.state
    val availability = visibility.state

    fun move(id: String, targetId: String) = layout.move(id, targetId)
    fun setIcon(id: String, icon: HomeToolIcon?) = layout.setIcon(id, icon)
    fun setVisible(id: String, visible: Boolean) = visibility.setHidden(id, !visible)

    fun restoreDefaults(): Boolean {
        if (!visibility.replaceHidden(emptySet())) return false
        layout.reset()
        return true
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ToolManagementScreen(onBack: () -> Unit, viewModel: ToolManagementViewModel = hiltViewModel()) {
    val layout by viewModel.toolLayout.collectAsStateWithLifecycle()
    val availability by viewModel.availability.collectAsStateWithLifecycle()
    var editing by rememberSaveable { mutableStateOf(false) }
    var pickerToolId by rememberSaveable { mutableStateOf<String?>(null) }
    var draftIcon by rememberSaveable { mutableStateOf<HomeToolIcon?>(null) }
    var confirmRestore by rememberSaveable { mutableStateOf(false) }
    val dragState = remember { ToolListDragState() }
    val snackbars = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val goBack = {
        when {
            dragState.active?.dragging == true -> dragState.active = null
            editing -> editing = false
            else -> onBack()
        }
    }
    BackHandler(enabled = editing, onBack = goBack)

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
                    IconButton(onClick = { dragState.active = null; editing = false }) {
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
                onEdit = { editing = true },
                onMove = viewModel::move,
                modifier = Modifier.weight(1f, fill = false),
            ) { tool, moveBy ->
                ManagedToolRow(
                    tool = tool,
                    customIcon = layout.icons[tool.id],
                    availability = availability,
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
                if (editing) "拖动把手调整顺序，点左侧图标可更换。" else "长按工具可调整顺序或更换图标。",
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
                if (!viewModel.restoreDefaults()) {
                    scope.launch { snackbars.showSnackbar("请等工具任务结束后再恢复默认") }
                }
            },
        ) {
            Text(
                "所有工具都会重新显示在首页，并恢复默认顺序和图标。原先开启的定时推送将恢复。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ManagedToolRow(
    tool: ToolPlugin,
    customIcon: HomeToolIcon?,
    availability: ToolAvailability,
    editing: Boolean,
    onSetVisible: (Boolean) -> Unit,
    onIcon: () -> Unit,
    onMoveBy: (Int) -> Boolean,
) {
    val hidden = tool.id in availability.hiddenIds
    val busy = tool.id in availability.busyIds
    val note = when {
        busy -> "任务结束后可更改"
        hidden && tool.hasScheduledReminders -> "定时推送已暂停"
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
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(onClick = onConfirm, modifier = Modifier.weight(1f)) { Text(action) }
            }
        }
    }
}
