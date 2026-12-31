package com.lifeassistance.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudQueue
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.RestaurantMenu
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.lifeassistance.app.R
import com.lifeassistance.core.backup.NasConfigRepository
import com.lifeassistance.core.backup.NasReachability
import com.lifeassistance.core.security.BiometricAuthHelper
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import com.lifeassistance.core.security.PrivacySettings
import com.lifeassistance.core.toolapi.ToolHomeCardStyle
import com.lifeassistance.core.toolapi.ToolIconType
import com.lifeassistance.core.toolapi.ToolPlugin
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.feature.pctrainer.PcTrainerRoutes
import com.lifeassistance.feature.pctrainer.data.PcTrainerRepository
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import com.lifeassistance.feature.pctrainer.ui.PcTrainingMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val tools: List<ToolPlugin> = emptyList(),
    val toolIcons: Map<String, HomeToolIcon> = emptyMap(),
    val privacy: PrivacySettings = PrivacySettings(),
    val hasPendingPcTraining: Boolean = false,
)

@HiltViewModel
class HomeDashboardViewModel @Inject constructor(
    private val toolLayout: HomeToolLayout,
    private val toolVisibility: ToolVisibility,
    private val privacyRepository: PrivacyPreferencesRepository,
    nasConfigRepository: NasConfigRepository,
    pcTrainerRepository: PcTrainerRepository,
) : ViewModel() {

    val nasReachability = nasConfigRepository.observeReachability()

    val uiState = combine(
        privacyRepository.settings,
        toolLayout.state,
        toolVisibility.state,
        pcTrainerRepository.hasPendingTrainingToday,
    ) { privacy, layout, availability, hasPendingPcTraining ->
        HomeUiState(
            tools = layout.tools.filterNot { it.id in availability.hiddenIds },
            toolIcons = layout.icons,
            privacy = privacy,
            hasPendingPcTraining = hasPendingPcTraining && PcTrainerRoutes.TOOL_ID !in availability.hiddenIds,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            tools = toolLayout.state.value.tools.filterNot { toolVisibility.isHidden(it.id) },
            toolIcons = toolLayout.state.value.icons,
        ),
    )

    fun moveTool(toolId: String, targetId: String): Boolean =
        toolLayout.move(toolId, targetId, toolVisibility.state.value.hiddenIds)

    fun setOverviewMask(enabled: Boolean) {
        viewModelScope.launch {
            privacyRepository.setMaskHomeOverview(enabled)
        }
    }

    fun toggleDefaultToolLock() {
        viewModelScope.launch {
            val currentlyLocked = "pc_trainer" in uiState.value.privacy.lockedToolIds
            privacyRepository.setToolLocked("pc_trainer", !currentlyLocked)
        }
    }
}

@Composable
fun HomeDashboardScreen(
    activity: FragmentActivity,
    onOpenSettings: () -> Unit,
    onOpenToolManagement: () -> Unit,
    onOpenTool: (String) -> Unit,
    training: PcTrainingSession,
    hasTrainingSession: Boolean,
    revealTrainingCard: Boolean,
    onTrainingCardRevealed: () -> Unit,
    onTrainingCardVisibilityChanged: (Boolean) -> Unit,
    onOpenTraining: () -> Unit,
    viewModel: HomeDashboardViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val nasReachability by viewModel.nasReachability.collectAsStateWithLifecycle(
        initialValue = NasReachability.NOT_CONFIGURED,
        minActiveState = Lifecycle.State.RESUMED,
    )
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val isPcLocked = "pc_trainer" in state.privacy.lockedToolIds

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Top bar matching 01_home_dashboard.png
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "生活助手",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    IconButton(
                        modifier = Modifier.size(38.dp),
                        onClick = {
                            viewModel.toggleDefaultToolLock()
                            scope.launch {
                                snackbarHostState.showSnackbar(
                                    if (isPcLocked) "已暂时关闭 PC 肌工具生物识别锁" else "已开启 PC 肌工具生物识别锁"
                                )
                            }
                        },
                    ) {
                        Icon(
                            imageVector = if (isPcLocked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                            contentDescription = "工具锁开关",
                            tint = if (isPcLocked) Color(0xFFF5C451) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(38.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = "系统设置",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
            }

            // Today Overview card matching 01_home_dashboard.png
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text("📅", fontSize = 15.sp)
                            Text(
                                text = "今日概览",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            NasStatusBadge(
                                status = nasReachability,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            val masked = state.privacy.maskHomeOverview
                            IconToggleButton(
                                checked = masked,
                                onCheckedChange = viewModel::setOverviewMask,
                                modifier = Modifier
                                    .size(34.dp)
                                    .semantics { contentDescription = "今日概览隐私" },
                            ) {
                                Icon(
                                    painter = painterResource(
                                        if (masked) R.drawable.ic_overview_eye_closed
                                        else R.drawable.ic_overview_eye_open,
                                    ),
                                    contentDescription = null,
                                    modifier = Modifier.size(19.dp),
                                )
                            }
                        }
                    }

                    if (state.hasPendingPcTraining) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                            )
                            Text(
                                text = if (state.privacy.maskHomeOverview) {
                                    if (hasTrainingSession) "今日待办：1 项习惯待打卡" else "今日待办：1 项习惯待开始"
                                } else {
                                    if (hasTrainingSession) "今日待办：PC 肌训练待打卡" else "今日待办：PC 肌训练待开始"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            Text(
                text = "我的工具",
                modifier = Modifier.padding(horizontal = 2.dp),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (state.tools.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text("首页没有显示工具", fontWeight = FontWeight.Bold)
                        OutlinedButton(onClick = onOpenToolManagement, modifier = Modifier.fillMaxWidth()) {
                            Text("管理工具")
                        }
                    }
                }
                return@Column
            }

            HomeToolGrid(
                tools = state.tools,
                onMove = viewModel::moveTool,
                trackedToolId = PcTrainerRoutes.TOOL_ID,
                revealTrackedTool = revealTrainingCard,
                onTrackedToolRevealed = onTrainingCardRevealed,
                onTrackedToolVisibilityChanged = onTrainingCardVisibilityChanged,
                modifier = Modifier.weight(1f),
            ) { plugin, isPreview ->
                if (plugin.id == PcTrainerRoutes.TOOL_ID && hasTrainingSession) {
                    PcTrainingMonitor(training = training, onExpand = onOpenTraining, interactive = !isPreview)
                    return@HomeToolGrid
                }
                val isLocked = plugin.id in state.privacy.lockedToolIds
                ToolPluginCard(
                    plugin = plugin,
                    customIcon = state.toolIcons[plugin.id],
                    isLocked = isLocked,
                    masked = state.privacy.maskHomeOverview,
                    clickable = !isPreview,
                    onClick = {
                        if (isLocked) {
                            BiometricAuthHelper.authenticate(
                                activity = activity,
                                title = "解锁 ${plugin.title}",
                                onSuccess = { onOpenTool(plugin.startRoute) },
                                onError = { msg ->
                                    scope.launch { snackbarHostState.showSnackbar("验证未通过：$msg") }
                                },
                            )
                        } else {
                            onOpenTool(plugin.startRoute)
                        }
                    },
                )
            }
        }
    }
}

@Composable
private fun NasStatusBadge(status: NasReachability, modifier: Modifier = Modifier) {
    val (icon, label) = when (status) {
        NasReachability.NOT_CONFIGURED -> return
        NasReachability.WIFI_REQUIRED -> Icons.Rounded.CloudOff to "仅 Wi-Fi 下检测"
        NasReachability.CHECKING -> Icons.Rounded.CloudQueue to "检测中"
        NasReachability.REACHABLE -> Icons.Rounded.CloudDone to "NAS"
        NasReachability.UNREACHABLE -> Icons.Rounded.CloudOff to "NAS 不可达"
    }
    val reachable = status == NasReachability.REACHABLE
    val colors = MaterialTheme.colorScheme
    val foreground = if (reachable) colors.primary else colors.onSurfaceVariant
    Surface(
        modifier = modifier.clearAndSetSemantics {
            contentDescription = when (status) {
                NasReachability.REACHABLE -> "NAS 可达"
                NasReachability.CHECKING, NasReachability.WIFI_REQUIRED -> "NAS $label"
                else -> label
            }
        },
        shape = RoundedCornerShape(10.dp),
        color = if (reachable) colors.primaryContainer else colors.surfaceVariant,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(icon, contentDescription = null, tint = foreground, modifier = Modifier.size(13.dp))
            Text(text = label, style = MaterialTheme.typography.labelMedium, color = foreground)
        }
    }
}

@Composable
private fun ToolPluginCard(
    plugin: ToolPlugin,
    customIcon: HomeToolIcon?,
    isLocked: Boolean,
    masked: Boolean,
    clickable: Boolean,
    onClick: () -> Unit,
) {
    val summary = remember(plugin) { plugin.observeDailySummary() }
        .collectAsStateWithLifecycle(initialValue = null).value
    val cardStyle = plugin.homeCardStyle
    val statusCard = cardStyle as? ToolHomeCardStyle.Status

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = clickable, onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                ToolCardIcon(plugin.icon, customIcon)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (isLocked) ToolLockBadge()
                    val statusBadge = if (masked) {
                        summary?.maskedBadgeText ?: "就绪"
                    } else {
                        summary?.badgeText ?: "读取中…"
                    }
                    if (statusCard != null && statusBadge.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (masked) {
                                MaterialTheme.colorScheme.surfaceVariant
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ) {
                            Text(
                                text = statusBadge,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (masked) {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.weight(1f, fill = false),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = plugin.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = when {
                        statusCard != null -> plugin.subtitle
                        summary == null -> "读取进度…"
                        masked -> summary.maskedBadgeText
                        else -> summary.badgeText
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            when (cardStyle) {
                is ToolHomeCardStyle.Status -> Text(
                    text = if (masked) cardStyle.footerText else summary?.statusFooterOverride ?: cardStyle.footerText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ToolHomeCardStyle.Progress -> {
                    val progress = if (summary != null && summary.targetCount > 0) {
                        (summary.completedCount.toFloat() / summary.targetCount).coerceIn(0f, 1f)
                    } else {
                        0f
                    }
                    ToolCardProgress(progress)
                }
            }
        }
    }
}

@Composable
internal fun ToolCardIcon(icon: ToolIconType, customIcon: HomeToolIcon? = null, size: Int = 32) {
    if (customIcon != null) {
        Text(text = customIcon.glyph, fontSize = (size - 4).sp)
        return
    }
    val imageVector = when (icon) {
        ToolIconType.FITNESS -> {
            Text(text = "💪", fontSize = (size - 4).sp)
            return
        }
        ToolIconType.TIMER -> Icons.Rounded.Timer
        ToolIconType.HEALTH -> Icons.Rounded.Favorite
        ToolIconType.UTILITY -> Icons.Rounded.Build
        ToolIconType.NEWS -> Icons.Rounded.Newspaper
        ToolIconType.KNOWLEDGE -> Icons.AutoMirrored.Rounded.MenuBook
        ToolIconType.DIET -> Icons.Rounded.RestaurantMenu
    }
    Icon(
        imageVector = imageVector,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(size.dp),
    )
}

@Composable
private fun ToolLockBadge() {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(30.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Lock,
                contentDescription = "已上锁",
                tint = Color(0xFFF5C451),
                modifier = Modifier.size(15.dp),
            )
        }
    }
}

@Composable
private fun ToolCardProgress(progress: Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(6.dp)
            .progressSemantics(progress)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        if (progress > 0f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF38BDF8), MaterialTheme.colorScheme.primary),
                        ),
                    ),
            )
        }
    }
}

@Composable
private fun MoreToolsPlaceholderCard(
    onClick: () -> Unit,
) {
    val outlineColor = MaterialTheme.colorScheme.outline
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(152.dp)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRoundRect(
                color = outlineColor,
                cornerRadius = CornerRadius(18.dp.toPx(), 18.dp.toPx()),
                style = Stroke(
                    width = 1.2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                ),
            )
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp),
            )
            Text(
                text = "更多工具",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "插件化扩展位",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            )
        }
    }
}
