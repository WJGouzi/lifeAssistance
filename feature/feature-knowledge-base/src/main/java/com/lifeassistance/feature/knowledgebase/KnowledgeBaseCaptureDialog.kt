package com.lifeassistance.feature.knowledgebase

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private val categoryColorPalette = listOf(
    "#10b981",
    "#8b7cf6",
    "#38bdf8",
    "#f59e0b",
    "#f43f5e",
    "#3c8568",
)

internal fun parseHexColor(hex: String, fallback: Color): Color {
    val clean = hex.removePrefix("#")
    if (clean.length != 6) return fallback
    return runCatching { Color(("FF$clean").toLong(16)) }.getOrDefault(fallback)
}

internal fun readUriPayload(context: Context, uri: Uri): Triple<String, String, ByteArray>? {
    val resolver = context.contentResolver
    val mime = resolver.getType(uri) ?: "application/octet-stream"
    var displayName = "mobile_upload_${System.currentTimeMillis()}"
    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) {
                cursor.getString(idx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
            }
        }
    }
    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
    return Triple(displayName, mime, bytes)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KnowledgeCaptureDialog(
    state: CaptureDialogState,
    categories: List<KbCategory>,
    onUpdate: ((CaptureDialogState) -> CaptureDialogState) -> Unit,
    onOpenNewCategory: () -> Unit,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
) {
    val context = LocalContext.current
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val payload = readUriPayload(context, uri)
            if (payload != null) {
                onUpdate {
                    it.copy(
                        mode = CaptureMode.FILE,
                        fileName = payload.first,
                        fileMime = payload.second,
                        fileBytes = payload.third,
                        error = null,
                    )
                }
            }
        }
    }

    val title = when (state.source) {
        "clipboard" -> "检测到剪贴板链接"
        "share" -> "存入知序 Vault"
        else -> "新增笔记与收藏"
    }
    val description = when (state.source) {
        "clipboard" -> "发现你复制的网页链接，是否导入「知序 Vault」并交由 Mac 后端写入 NAS 与 AI 归档？"
        "share" -> "分享内容将保存原件至 NAS，并由 Mac 后端自动切分、建索引与整理主题 Wiki。"
        else -> "支持随手记 Markdown 笔记、粘贴网页链接或选择手机本地文件上传。"
    }

    AlertDialog(
        onDismissRequest = { if (!state.submitting) onDismiss() },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                if (state.source == "manual") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        listOf(
                            CaptureMode.NOTE to "随手笔记",
                            CaptureMode.URL to "网页链接",
                            CaptureMode.FILE to "本地文件",
                        ).forEach { (mode, label) ->
                            val selected = state.mode == mode
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onUpdate { it.copy(mode = mode, error = null) } },
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }

                when (state.mode) {
                    CaptureMode.URL -> {
                        OutlinedTextField(
                            value = state.url,
                            onValueChange = { value -> onUpdate { it.copy(url = value, error = null) } },
                            label = { Text("网页链接") },
                            placeholder = { Text("https://...") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    CaptureMode.NOTE -> {
                        OutlinedTextField(
                            value = state.noteTitle,
                            onValueChange = { value -> onUpdate { it.copy(noteTitle = value, error = null) } },
                            label = { Text("笔记标题（可选）") },
                            placeholder = { Text("例如：会议灵感记录") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = state.noteBody,
                            onValueChange = { value -> onUpdate { it.copy(noteBody = value, error = null) } },
                            label = { Text("Markdown 正文") },
                            placeholder = { Text("输入文字后将自动保存为 .md 并由 AI 归档…") },
                            minLines = 3,
                            maxLines = 6,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    CaptureMode.FILE -> {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (state.fileName.isNotBlank()) {
                                        val kb = ((state.fileBytes?.size ?: 0) / 1024).coerceAtLeast(1)
                                        "${state.fileName}（约 ${kb} KB）"
                                    } else {
                                        "尚未选择文件（支持 PDF、Word、TXT、Markdown、图片）"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                OutlinedButton(
                                    onClick = {
                                        filePicker.launch(
                                            arrayOf(
                                                "application/pdf",
                                                "text/*",
                                                "image/*",
                                                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                            ),
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(if (state.fileName.isNotBlank()) "重新选择文件" else "从手机选择文件")
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "选择保存分类",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                val uploadable = categories.filter { it.canUpload }
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    uploadable.forEach { cat ->
                        val selected = state.selectedCategoryId == cat.id
                        val dotColor = parseHexColor(cat.color, MaterialTheme.colorScheme.primary)
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                            border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onUpdate { it.copy(selectedCategoryId = cat.id, error = null) } },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(dotColor),
                                )
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.Transparent,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenNewCategory() },
                    ) {
                        Text(
                            text = "＋ 新建分类",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                if (!state.error.isNullOrBlank()) {
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !state.submitting,
                ) {
                    Text("取消")
                }
                TextButton(
                    onClick = onSubmit,
                    enabled = !state.submitting,
                ) {
                    if (state.submitting) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("确认导入并 AI 归档", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    )
}

@Composable
internal fun CategoryEditorDialog(
    state: CategoryDialogState,
    onUpdate: ((CategoryDialogState) -> CategoryDialogState) -> Unit,
    onDismiss: () -> Unit,
    onSave: () -> Unit,
    onDelete: ((KbCategory) -> Unit)? = null,
) {
    val existing = state.existing
    val isUnclassified = existing?.id == "unclassified"
    AlertDialog(
        onDismissRequest = { if (!state.saving) onDismiss() },
        title = {
            Text(
                text = if (existing == null) "新建知识分类" else "编辑分类 · ${existing.name}",
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "分类决定资料与 AI 归档的隔离边界，新入库内容必须归入已启用的分类。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = state.name,
                    onValueChange = { value -> onUpdate { it.copy(name = value, error = null) } },
                    label = { Text("分类名称") },
                    placeholder = { Text("例如：家庭装修、产品灵感") },
                    enabled = !isUnclassified,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "分类标识色",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    categoryColorPalette.forEach { hex ->
                        val selected = state.color.equals(hex, ignoreCase = true)
                        val swatchColor = parseHexColor(hex, MaterialTheme.colorScheme.primary)
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(swatchColor)
                                .then(
                                    if (selected) Modifier.border(2.5.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                    else Modifier,
                                )
                                .clickable { onUpdate { it.copy(color = hex) } },
                        )
                    }
                }
                OutlinedTextField(
                    value = state.description,
                    onValueChange = { value -> onUpdate { it.copy(description = value) } },
                    label = { Text("简介（可选）") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = state.rules,
                    onValueChange = { value -> onUpdate { it.copy(rules = value) } },
                    label = { Text("AI 整理重点（可选）") },
                    placeholder = { Text("例如：重点提取报价对比、条款与避坑要点") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (existing != null && !isUnclassified) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("启用该分类", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = state.enabled,
                            onCheckedChange = { checked -> onUpdate { it.copy(enabled = checked) } },
                        )
                    }
                    if (existing.sources == 0 && existing.wiki == 0 && onDelete != null) {
                        TextButton(
                            onClick = { onDelete(existing) },
                            enabled = !state.saving,
                        ) {
                            Text("删除此空分类", color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
                if (!state.error.isNullOrBlank()) {
                    Text(
                        text = state.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = onDismiss, enabled = !state.saving) {
                    Text("取消")
                }
                TextButton(onClick = onSave, enabled = !state.saving) {
                    if (state.saving) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else {
                        Text("保存分类", fontWeight = FontWeight.Bold)
                    }
                }
            }
        },
    )
}
