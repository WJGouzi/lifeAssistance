package com.lifeassistance.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.audio.VoicePackRepository
import com.lifeassistance.core.backup.BackupManager
import com.lifeassistance.core.backup.NasConfig
import com.lifeassistance.core.backup.NasConfigRepository
import com.lifeassistance.core.notify.KeepAliveStatus
import com.lifeassistance.core.notify.OriginOsKeepAliveChecker
import com.lifeassistance.core.ui.theme.AccentPalette
import com.lifeassistance.core.ui.theme.ThemeConfig
import com.lifeassistance.core.ui.theme.ThemeMode
import com.lifeassistance.core.ui.theme.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeConfig: ThemeConfig = ThemeConfig(),
    val nasConfig: NasConfig = NasConfig(),
    val keepAliveStatus: KeepAliveStatus = KeepAliveStatus(false, false, false),
    val activeVoiceName: String = "御姐风",
)

@HiltViewModel
class SystemSettingsViewModel @Inject constructor(
    private val themeRepository: ThemeRepository,
    private val nasConfigRepository: NasConfigRepository,
    private val voicePackRepository: VoicePackRepository,
    private val backupManager: BackupManager,
    val keepAliveChecker: OriginOsKeepAliveChecker,
) : ViewModel() {

    private val keepAliveTrigger = MutableStateFlow(0)

    val uiState = combine(
        themeRepository.themeConfig,
        nasConfigRepository.config,
        voicePackRepository.packs,
        voicePackRepository.selectedVoiceId,
        keepAliveTrigger,
    ) { theme, nas, packs, selectedId, _ ->
        val voiceName = packs.firstOrNull { it.id == selectedId }?.name ?: "御姐风"
        SettingsUiState(
            themeConfig = theme,
            nasConfig = nas,
            keepAliveStatus = keepAliveChecker.checkStatus(),
            activeVoiceName = voiceName,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(keepAliveStatus = keepAliveChecker.checkStatus()),
    )

    fun refreshKeepAlive() {
        keepAliveTrigger.value += 1
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themeRepository.setThemeMode(mode) }
    }

    fun setAccentPalette(accent: AccentPalette) {
        viewModelScope.launch { themeRepository.setAccentPalette(accent) }
    }

    suspend fun verifyAndSaveNas(url: String, user: String, pass: String): Result<Unit> =
        nasConfigRepository.verifyAndSave(url, user, pass)

    suspend fun exportBackupJson(): String = backupManager.exportAllAsJson()
}

@Composable
fun SystemSettingsScreen(
    onBack: () -> Unit,
    onOpenVoiceHub: () -> Unit,
    viewModel: SystemSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshKeepAlive()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var nasUrl by remember(state.nasConfig.webDavUrl) { mutableStateOf(state.nasConfig.webDavUrl) }
    var nasUser by remember(state.nasConfig.username) { mutableStateOf(state.nasConfig.username) }
    var nasPass by remember(state.nasConfig.password) { mutableStateOf(state.nasConfig.password) }
    var isVerifyingNas by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val payload = viewModel.exportBackupJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(payload.toByteArray(Charsets.UTF_8))
                    }
                }.onSuccess {
                    snackbarHostState.showSnackbar("本地备份已导出成功")
                }.onFailure {
                    snackbarHostState.showSnackbar("导出失败：${it.message}")
                }
            }
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Top bar matching 05_sys_settings.png
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    text = "系统设置",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            }

            // 1. Theme & Global Accent matching 05_sys_settings.png
            SettingsCard(emoji = "🎨", title = "主题与全局配色") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ThemeMode.entries.forEach { mode ->
                        val selected = state.themeConfig.mode == mode
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(
                                1.dp,
                                if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { viewModel.setThemeMode(mode) },
                        ) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "全局主题色：",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        AccentPalette.entries.forEach { palette ->
                            val selected = state.themeConfig.accent == palette
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryDark)
                                    .then(
                                        if (selected) {
                                            Modifier.border(2.5.dp, Color.White, CircleShape)
                                        } else {
                                            Modifier
                                        }
                                    )
                                    .clickable { viewModel.setAccentPalette(palette) },
                            )
                        }
                    }
                }
            }

            // 2. OriginOS Keep-Alive Self-Check (3 compact pills in one row)
            SettingsCard(emoji = "🛡️", title = "vivo OriginOS 推送保活自检") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    KeepAliveChip(
                        label = "通知权限",
                        ready = state.keepAliveStatus.notificationGranted,
                        modifier = Modifier.weight(1f),
                        onClick = { context.startActivity(viewModel.keepAliveChecker.notificationSettingsIntent()) },
                    )
                    KeepAliveChip(
                        label = "精准闹钟",
                        ready = state.keepAliveStatus.exactAlarmGranted,
                        modifier = Modifier.weight(1f),
                        onClick = { context.startActivity(viewModel.keepAliveChecker.exactAlarmSettingsIntent()) },
                    )
                    KeepAliveChip(
                        label = "后台白名单",
                        ready = state.keepAliveStatus.ignoringBatteryOptimizations,
                        modifier = Modifier.weight(1f),
                        onClick = { context.startActivity(viewModel.keepAliveChecker.batteryOptimizationSettingsIntent()) },
                    )
                }
            }

            // 3. System Voice Pack Management
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenVoiceHub),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("🎙️", fontSize = 15.sp)
                            Text("系统语音包管理", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = "进入管理 ›",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            )
                        }
                    }
                    Text(
                        text = buildAnnotatedString {
                            append("当前默认：")
                            withStyle(SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)) {
                                append(state.activeVoiceName)
                            }
                            append(" · 支持联网试听下载与本地 ZIP 导入")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // 4. UGREEN NAS WebDAV Backup + Local ZIP Export
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text("☁️", fontSize = 15.sp)
                            Text("绿联 NAS WebDAV 备份", style = MaterialTheme.typography.titleMedium)
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = if (state.nasConfig.isConfigured) "已配置" else "未配置",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (state.nasConfig.isConfigured) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    Color(0xFFF59E0B)
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    val fieldColors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    )

                    OutlinedTextField(
                        value = nasUrl,
                        onValueChange = { nasUrl = it },
                        placeholder = { Text("输入地址，如 http://192.168.1.100:5005", fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = nasUser,
                            onValueChange = { nasUser = it },
                            placeholder = { Text("NAS 账号", fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedTextField(
                            value = nasPass,
                            onValueChange = { nasPass = it },
                            placeholder = { Text("密码", fontSize = 12.sp) },
                            visualTransformation = PasswordVisualTransformation(),
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = fieldColors,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Button(
                        enabled = !isVerifyingNas,
                        onClick = {
                            if (nasUrl.isBlank()) {
                                scope.launch { snackbarHostState.showSnackbar("请先输入绿联 NAS WebDAV 地址") }
                                return@Button
                            }
                            isVerifyingNas = true
                            scope.launch {
                                val res = viewModel.verifyAndSaveNas(nasUrl, nasUser, nasPass)
                                isVerifyingNas = false
                                snackbarHostState.showSnackbar(
                                    res.fold(
                                        onSuccess = { "WebDAV 验证通过，已激活 NAS 同步" },
                                        onFailure = { "验证失败：${it.message}" },
                                    )
                                )
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp),
                    ) {
                        Text(
                            text = if (isVerifyingNas) "验证连接中..." else "验证并保存 NAS 配置",
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Button(
                        onClick = { exportLauncher.launch("lifeAssistance_backup.json") },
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
                        Text("📁 导出本地备份 ZIP", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    emoji: String,
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(emoji, fontSize = 15.sp)
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            content()
        }
    }
}

@Composable
private fun KeepAliveChip(
    label: String,
    ready: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                softWrap = false,
            )
            Spacer(Modifier.size(4.dp))
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (ready) Color(0xFF22C55E) else Color(0xFFF59E0B)),
            )
        }
    }
}
