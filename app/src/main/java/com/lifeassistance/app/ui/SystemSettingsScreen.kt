package com.lifeassistance.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ColorLens
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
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
import com.lifeassistance.core.backup.NasBackupOutcome
import com.lifeassistance.core.backup.NasConfig
import com.lifeassistance.core.backup.NasConfigRepository
import com.lifeassistance.core.notify.KeepAliveStatus
import com.lifeassistance.core.notify.OriginOsBackgroundOption
import com.lifeassistance.core.notify.OriginOsKeepAliveChecker
import com.lifeassistance.core.ui.BackNavigationHeader
import com.lifeassistance.core.ui.CompanionRole
import com.lifeassistance.core.ui.CompanionRoleRepository
import com.lifeassistance.core.ui.ProfileGender
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import com.lifeassistance.core.ui.ProfilePreferencesRepository
import com.lifeassistance.core.ui.theme.AccentPalette
import com.lifeassistance.core.ui.theme.ThemeConfig
import com.lifeassistance.core.ui.theme.ThemeMode
import com.lifeassistance.core.ui.theme.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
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
    private val profilePreferences: ProfilePreferencesRepository,
    private val companionRoleRepository: CompanionRoleRepository,
    private val training: PcTrainingSession,
    val keepAliveChecker: OriginOsKeepAliveChecker,
) : ViewModel() {

    private val keepAliveTrigger = MutableStateFlow(0)
    val gender = profilePreferences.gender.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
    val companionRole = companionRoleRepository.role.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5_000),
        CompanionRole.LIN,
    )
    val hasTrainingSession = training.hasSession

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

    fun confirmOriginOsOption(option: OriginOsBackgroundOption, enabled: Boolean) {
        keepAliveChecker.confirmOriginOsOption(option, enabled)
        refreshKeepAlive()
    }

    fun setGender(gender: ProfileGender?) {
        viewModelScope.launch {
            if (!training.isActive) profilePreferences.setGender(gender)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themeRepository.setThemeMode(mode) }
    }

    fun setAccentPalette(accent: AccentPalette) {
        viewModelScope.launch { themeRepository.setAccentPalette(accent) }
    }

    fun setCustomAccent(color: Color) {
        viewModelScope.launch { themeRepository.setCustomAccent(color) }
    }

    suspend fun verifyAndSaveNas(url: String, user: String, pass: String): Result<Unit> =
        nasConfigRepository.verifyAndSave(url, user, pass)

    suspend fun exportBackupJson(): String = backupManager.exportAllAsJson()

    suspend fun backUpToNas(): Result<NasBackupOutcome> {
        val backup = try {
            backupManager.exportForNas()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            return Result.failure(IllegalStateException("无法读取手机上的备份数据"))
        }
        return nasConfigRepository.uploadBackup(backup)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SystemSettingsScreen(
    onBack: () -> Unit,
    onOpenVoiceHub: () -> Unit,
    onOpenToolManagement: () -> Unit,
    onOpenRoleSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    viewModel: SystemSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val gender by viewModel.gender.collectAsStateWithLifecycle()
    val companionRole by viewModel.companionRole.collectAsStateWithLifecycle()
    val hasTrainingSession by viewModel.hasTrainingSession.collectAsStateWithLifecycle(initialValue = false)
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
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
    var isBackingUp by remember { mutableStateOf(false) }
    var isEditingNas by rememberSaveable { mutableStateOf(false) }
    var showAccentPicker by rememberSaveable { mutableStateOf(false) }
    var originOsOption by rememberSaveable { mutableStateOf<OriginOsBackgroundOption?>(null) }

    originOsOption?.let { option ->
        AlertDialog(
            onDismissRequest = { originOsOption = null },
            title = { Text(option.label) },
            text = { Text("此项状态由你确认。可在「${option.settingsPath}」查看生活助手的设置。") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.confirmOriginOsOption(option, true)
                    originOsOption = null
                }) { Text("已开启") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        viewModel.confirmOriginOsOption(option, false)
                        originOsOption = null
                    }) { Text("未开启") }
                    TextButton(onClick = {
                        originOsOption = null
                        viewModel.keepAliveChecker.originOsSettingsIntents(option).any { intent ->
                            runCatching { context.startActivity(intent) }.isSuccess
                        }
                    }) { Text("系统设置") }
                }
            },
        )
    }

    if (showAccentPicker) {
        AccentColorDialog(
            initialColor = state.themeConfig.customAccent ?: MaterialTheme.colorScheme.primary,
            onDismiss = { showAccentPicker = false },
            onConfirm = { color ->
                viewModel.setCustomAccent(color)
                showAccentPicker = false
            },
        )
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                runCatching {
                    val payload = viewModel.exportBackupJson()
                    checkNotNull(context.contentResolver.openOutputStream(uri)) { "无法打开备份文件" }.use { out ->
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

    val nasBringIntoViewRequester = remember { BringIntoViewRequester() }
    val scrollState = rememberScrollState()

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BackNavigationHeader("系统设置", onBack) {
                IconButton(onClick = onOpenAbout) {
                    Icon(Icons.Rounded.ErrorOutline, contentDescription = "关于生活助手")
                }
            }

            Column(
                modifier = Modifier.weight(1f).verticalScroll(scrollState),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                SettingsNavigationCard(
                    title = "工具管理",
                    subtitle = "首页显示、排序和图标",
                    leading = Icons.Rounded.GridView,
                    onClick = onOpenToolManagement,
                )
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
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "全局主题色：",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(end = 4.dp),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                            AccentPalette.entries.forEach { palette ->
                                val selected = state.themeConfig.accent == palette
                                val isCustom = palette == AccentPalette.CUSTOM
                                val savedColor = state.themeConfig.customAccent
                                val swatch = if (isCustom) savedColor ?: MaterialTheme.colorScheme.surfaceVariant else palette.primaryDark
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(swatch)
                                        .then(
                                            if (selected) {
                                                Modifier.border(2.5.dp, Color.White, CircleShape)
                                            } else if (isCustom) {
                                                Modifier.border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .selectable(selected = selected, role = Role.RadioButton) {
                                            if (isCustom) showAccentPicker = true else viewModel.setAccentPalette(palette)
                                        }
                                        .semantics { contentDescription = palette.label },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (isCustom) {
                                        Icon(
                                            imageVector = Icons.Rounded.ColorLens,
                                            contentDescription = null,
                                            tint = when {
                                                savedColor == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                                savedColor.luminance() > 0.179f -> Color.Black
                                                else -> Color.White
                                            },
                                            modifier = Modifier.size(17.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                SettingsCard(emoji = "👤", title = "性别") {
                    Row(
                        modifier = Modifier.fillMaxWidth().selectableGroup(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (listOf<ProfileGender?>(null) + ProfileGender.entries).forEach { option ->
                            val selected = gender == option
                            val label = option?.label ?: "未设置"
                            val shape = RoundedCornerShape(10.dp)
                            val colors = MaterialTheme.colorScheme
                            Box(
                                modifier = Modifier.weight(1f).clip(shape)
                                    .background(if (selected) colors.primary else colors.surfaceVariant)
                                    .border(1.dp, if (selected) colors.primary else colors.outline, shape)
                                    .selectable(selected = selected, enabled = !hasTrainingSession, role = Role.RadioButton) { viewModel.setGender(option) }
                                    .semantics { contentDescription = label }
                                    .padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label,
                                    color = if (selected) colors.onPrimary else colors.onSurface,
                                    style = MaterialTheme.typography.labelMedium,
                                )
                            }
                        }
                    }
                    if (hasTrainingSession) {
                        Text("本次训练结算后可修改。", style = MaterialTheme.typography.bodySmall)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onOpenRoleSettings),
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
                            Text(
                                text = "🧑‍⚕️ 角色设置",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = "切换 ›",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Image(
                                painter = painterResource(companionRole.avatarRes),
                                contentDescription = companionRole.displayName,
                                contentScale = ContentScale.Crop,
                                alignment = Alignment.TopCenter,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                Text(
                                    text = "${companionRole.displayName} · ${companionRole.style}",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "「${companionRole.greeting}」",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                val isOriginOs = viewModel.keepAliveChecker.isOriginOsDevice
                if (!state.keepAliveStatus.configuredOnce) {
                    SettingsCard(emoji = "🛡️", title = if (isOriginOs) "vivo OriginOS 推送保活自检" else "推送保活自检") {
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
                        if (isOriginOs) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                KeepAliveChip(
                                    label = OriginOsBackgroundOption.AUTOSTART.label,
                                    ready = state.keepAliveStatus.originOsAutostartConfirmed,
                                    modifier = Modifier.weight(1f),
                                    onClick = { originOsOption = OriginOsBackgroundOption.AUTOSTART },
                                )
                                KeepAliveChip(
                                    label = OriginOsBackgroundOption.BACKGROUND_POWER.label,
                                    ready = state.keepAliveStatus.originOsBackgroundPowerConfirmed,
                                    modifier = Modifier.weight(1f),
                                    onClick = { originOsOption = OriginOsBackgroundOption.BACKGROUND_POWER },
                                )
                            }
                            if (state.keepAliveStatus.originOsAutostartConfirmed == null ||
                                state.keepAliveStatus.originOsBackgroundPowerConfirmed == null
                            ) {
                                Text(
                                    "灰点表示待确认。手机上已开启时，点对应卡片确认即可。",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    style = MaterialTheme.typography.bodySmall,
                                )
                            }
                        }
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

                // NAS and local backups
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(nasBringIntoViewRequester),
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
                                    text = if (state.nasConfig.isConfigured) "已连接" else "未配置",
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

                        if (state.nasConfig.isConfigured && !isEditingNas) {
                            val lastBackup = state.nasConfig.lastSyncEpochMs?.let { epochMs ->
                                Instant.ofEpochMilli(epochMs).atZone(ZoneId.systemDefault())
                                    .format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"))
                            }
                            Text(
                                state.nasConfig.webDavUrl,
                                style = MaterialTheme.typography.bodyMedium,
                            )
                            Text(
                                lastBackup?.let { "上次备份  $it" } ?: "尚未备份",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                "每个工具保留一份 backup.json 和 backup.md。备份成功后更新文件内容和备份时间。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Button(
                                    enabled = !isBackingUp,
                                    onClick = {
                                        isBackingUp = true
                                        scope.launch {
                                            val result = try {
                                                viewModel.backUpToNas()
                                            } finally {
                                                isBackingUp = false
                                            }
                                            snackbarHostState.showSnackbar(result.fold(
                                                onSuccess = { outcome ->
                                                    when (outcome) {
                                                        NasBackupOutcome.SAVED -> "已备份到 NAS"
                                                        NasBackupOutcome.SAVED_WITH_HISTORY ->
                                                            "已备份到 NAS，部分旧备份未能清理"
                                                    }
                                                },
                                                onFailure = { "备份失败：${it.message}" },
                                            ))
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.weight(1f).height(46.dp),
                                ) {
                                    Text(if (isBackingUp) "备份中…" else "立即备份", fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    enabled = !isBackingUp,
                                    onClick = { isEditingNas = true },
                                ) { Text("编辑连接") }
                            }
                        } else {
                            val fieldColors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                focusedBorderColor = MaterialTheme.colorScheme.primary,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                            )

                            OutlinedTextField(
                                value = nasUrl,
                                onValueChange = { nasUrl = it },
                                placeholder = { Text("WebDAV 目录，如 http://192.168.1.100:5005/备份", fontSize = 12.sp) },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                colors = fieldColors,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusEvent { event ->
                                        if (event.isFocused) {
                                            scope.launch { nasBringIntoViewRequester.bringIntoView() }
                                        }
                                    },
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
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusEvent { event ->
                                            if (event.isFocused) {
                                                scope.launch { nasBringIntoViewRequester.bringIntoView() }
                                            }
                                        },
                                )
                                OutlinedTextField(
                                    value = nasPass,
                                    onValueChange = { nasPass = it },
                                    placeholder = { Text("密码", fontSize = 12.sp) },
                                    visualTransformation = PasswordVisualTransformation(),
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = fieldColors,
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusEvent { event ->
                                            if (event.isFocused) {
                                                scope.launch { nasBringIntoViewRequester.bringIntoView() }
                                            }
                                        },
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
                                        val res = try {
                                            viewModel.verifyAndSaveNas(nasUrl, nasUser, nasPass)
                                        } finally {
                                            isVerifyingNas = false
                                        }
                                        if (res.isSuccess) {
                                            focusManager.clearFocus()
                                            isEditingNas = false
                                        }
                                        snackbarHostState.showSnackbar(
                                            res.fold(
                                                onSuccess = { "WebDAV 已连接，可以备份" },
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
                            if (state.nasConfig.isConfigured) {
                                TextButton(
                                    enabled = !isVerifyingNas,
                                    onClick = {
                                        focusManager.clearFocus()
                                        nasUrl = state.nasConfig.webDavUrl
                                        nasUser = state.nasConfig.username
                                        nasPass = state.nasConfig.password
                                        isEditingNas = false
                                    },
                                ) { Text("取消编辑") }
                            }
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
                            Text("📁 导出本地备份 JSON", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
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
    ready: Boolean?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .semantics {
                stateDescription = when (ready) {
                    true -> "已开启"
                    false -> "未开启"
                    null -> "待确认"
                }
            },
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
                    .background(when (ready) {
                        true -> Color(0xFF22C55E)
                        false -> Color(0xFFF59E0B)
                        null -> MaterialTheme.colorScheme.outline
                    }),
            )
        }
    }
}
