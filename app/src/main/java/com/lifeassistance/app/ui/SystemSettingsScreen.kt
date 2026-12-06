package com.lifeassistance.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.core.backup.NasConfig
import com.lifeassistance.core.backup.NasConfigRepository
import com.lifeassistance.core.notify.KeepAliveStatus
import com.lifeassistance.core.notify.OriginOsKeepAliveChecker
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import com.lifeassistance.core.security.PrivacySettings
import com.lifeassistance.core.ui.theme.AccentPalette
import com.lifeassistance.core.ui.theme.ThemeConfig
import com.lifeassistance.core.ui.theme.ThemeMode
import com.lifeassistance.core.ui.theme.ThemeRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeConfig: ThemeConfig = ThemeConfig(),
    val privacy: PrivacySettings = PrivacySettings(),
    val nasConfig: NasConfig = NasConfig(),
    val keepAliveStatus: KeepAliveStatus = KeepAliveStatus(false, false, false),
)

@HiltViewModel
class SystemSettingsViewModel @Inject constructor(
    private val themeRepository: ThemeRepository,
    private val privacyRepository: PrivacyPreferencesRepository,
    private val nasConfigRepository: NasConfigRepository,
    val keepAliveChecker: OriginOsKeepAliveChecker,
) : ViewModel() {

    val uiState = combine(
        themeRepository.themeConfig,
        privacyRepository.settings,
        nasConfigRepository.config,
    ) { theme, privacy, nas ->
        SettingsUiState(
            themeConfig = theme,
            privacy = privacy,
            nasConfig = nas,
            keepAliveStatus = keepAliveChecker.checkStatus(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(keepAliveStatus = keepAliveChecker.checkStatus()),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { themeRepository.setThemeMode(mode) }
    }

    fun setAccentPalette(accent: AccentPalette) {
        viewModelScope.launch { themeRepository.setAccentPalette(accent) }
    }

    fun setPcTrainerLocked(locked: Boolean) {
        viewModelScope.launch { privacyRepository.setToolLocked("pc_trainer", locked) }
    }

    fun setMaskNotificationText(enabled: Boolean) {
        viewModelScope.launch { privacyRepository.setMaskNotificationText(enabled) }
    }

    suspend fun verifyAndSaveNas(url: String, user: String, pass: String): Result<Unit> =
        nasConfigRepository.verifyAndSave(url, user, pass)

    fun clearNasConfig() {
        viewModelScope.launch { nasConfigRepository.clearConfig() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SystemSettingsScreen(
    onBack: () -> Unit,
    onOpenVoiceHub: () -> Unit,
    viewModel: SystemSettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var nasUrl by remember(state.nasConfig.webDavUrl) { mutableStateOf(state.nasConfig.webDavUrl) }
    var nasUser by remember(state.nasConfig.username) { mutableStateOf(state.nasConfig.username) }
    var nasPass by remember(state.nasConfig.password) { mutableStateOf(state.nasConfig.password) }
    var isVerifyingNas by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("系统设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Theme & Global Accent
            SettingsSectionCard(title = "主题与全局配色") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.themeConfig.mode == mode,
                            onClick = { viewModel.setThemeMode(mode) },
                            label = { Text(mode.label) },
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AccentPalette.entries.forEach { palette ->
                        val selected = state.themeConfig.accent == palette
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { viewModel.setAccentPalette(palette) }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(if (selected) 30.dp else 24.dp)
                                    .clip(CircleShape)
                                    .background(palette.primaryDark),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = palette.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                        }
                    }
                }
            }

            // 2. OriginOS Keep-Alive Self-Check
            SettingsSectionCard(title = "vivo OriginOS 推送保活自检") {
                KeepAliveItemRow(
                    label = "通知发送权限 (POST_NOTIFICATIONS)",
                    ready = state.keepAliveStatus.notificationGranted,
                    onFix = { context.startActivity(viewModel.keepAliveChecker.notificationSettingsIntent()) },
                )
                KeepAliveItemRow(
                    label = "精准闹钟权限 (SCHEDULE_EXACT_ALARM)",
                    ready = state.keepAliveStatus.exactAlarmGranted,
                    onFix = { context.startActivity(viewModel.keepAliveChecker.exactAlarmSettingsIntent()) },
                )
                KeepAliveItemRow(
                    label = "后台高耗电白名单",
                    ready = state.keepAliveStatus.ignoringBatteryOptimizations,
                    onFix = { context.startActivity(viewModel.keepAliveChecker.batteryOptimizationSettingsIntent()) },
                )
            }

            // 3. System Voice Pack Hub
            SettingsSectionCard(title = "系统自然语音包") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable(onClick = onOpenVoiceHub)
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "在线语音包广场",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = "联网刷新自然音色清单、试听下载与本地导入",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                    )
                }
            }

            // 4. Privacy & Anti-Awkwardness
            SettingsSectionCard(title = "隐私与防社死") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("PC 肌训练生物识别锁", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "进入工具前需验证指纹/面容",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = "pc_trainer" in state.privacy.lockedToolIds,
                        onCheckedChange = viewModel::setPcTrainerLocked,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("通知文案脱敏（默认开启）", style = MaterialTheme.typography.bodyMedium)
                        Text(
                            text = "锁屏仅显示中性提醒“今日习惯打卡时间到了”",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = state.privacy.maskNotificationText,
                        onCheckedChange = viewModel::setMaskNotificationText,
                    )
                }
            }

            // 5. UGREEN NAS WebDAV Backup (hidden on Home until verified)
            SettingsSectionCard(title = "绿联 NAS WebDAV 备份（可选）") {
                Text(
                    text = if (state.nasConfig.isConfigured) {
                        "已验证并激活：${state.nasConfig.webDavUrl}"
                    } else {
                        "未配置时首页与工具内均自动隐藏同步状态；验证保存后才激活。"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = if (state.nasConfig.isConfigured) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
                OutlinedTextField(
                    value = nasUrl,
                    onValueChange = { nasUrl = it },
                    label = { Text("WebDAV 地址") },
                    placeholder = { Text("https://nas.example.com:5006/lifeAssistance/") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nasUser,
                    onValueChange = { nasUser = it },
                    label = { Text("账号") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = nasPass,
                    onValueChange = { nasPass = it },
                    label = { Text("密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        enabled = !isVerifyingNas && nasUrl.isNotBlank(),
                        onClick = {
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
                    ) {
                        Text(if (isVerifyingNas) "验证中..." else "验证并保存")
                    }
                    if (state.nasConfig.isConfigured) {
                        OutlinedButton(onClick = viewModel::clearNasConfig) {
                            Text("清除配置")
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun SettingsSectionCard(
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
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
            )
            content()
        }
    }
}

@Composable
private fun KeepAliveItemRow(
    label: String,
    ready: Boolean,
    onFix: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = if (ready) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                contentDescription = null,
                tint = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
            )
        }
        if (!ready) {
            OutlinedButton(onClick = onFix) {
                Text("去开启")
            }
        } else {
            Text(
                text = "已就绪",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
