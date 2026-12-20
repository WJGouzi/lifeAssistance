package com.lifeassistance.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.lifeassistance.app.ui.HomeDashboardScreen
import com.lifeassistance.app.ui.AboutAppScreen
import com.lifeassistance.app.ui.OpenSourceScreen
import com.lifeassistance.app.ui.RoleSettingsScreen
import com.lifeassistance.app.ui.SystemSettingsScreen
import com.lifeassistance.app.ui.ToolManagementScreen
import com.lifeassistance.app.ui.VoiceHubScreen
import com.lifeassistance.core.security.BiometricAuthHelper
import com.lifeassistance.core.security.PrivacyPreferencesRepository
import com.lifeassistance.core.toolapi.ToolVisibility
import com.lifeassistance.feature.dailybriefing.BriefingLink
import com.lifeassistance.feature.dailybriefing.BriefingUpdates
import kotlinx.coroutines.flow.first
import com.lifeassistance.core.toolapi.ToolRegistry
import com.lifeassistance.core.ui.theme.LifeAssistanceTheme
import com.lifeassistance.core.ui.theme.ThemeConfig
import com.lifeassistance.core.ui.theme.ThemeRepository
import com.lifeassistance.feature.pctrainer.PcTrainerRoutes
import com.lifeassistance.feature.pctrainer.training.PcTrainingSession
import com.lifeassistance.feature.pctrainer.ui.PcTrainingMonitor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.MutableStateFlow
import javax.inject.Inject

object AppRoutes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val ROLE_SETTINGS = "role_settings"
    const val VOICE_HUB = "voice_hub"
    const val TOOL_MANAGEMENT = "tool_management"
    const val ABOUT = "about"
    const val OPEN_SOURCE = "open_source"
}

private const val TOOL_MANAGEMENT_TRAINING_REQUEST = "tool_management_training_request"

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var themeRepository: ThemeRepository

    @Inject
    lateinit var toolRegistry: ToolRegistry

    @Inject
    lateinit var training: PcTrainingSession

    @Inject lateinit var briefingUpdates: BriefingUpdates
    @Inject lateinit var privacy: PrivacyPreferencesRepository
    @Inject lateinit var visibility: ToolVisibility

    private val briefingDestination = MutableStateFlow<String?>(null)

    override fun onResume() {
        super.onResume()
        briefingUpdates.refresh()
    }

    private val openTrainingFromNotification = MutableStateFlow(false)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        briefingDestination.value = BriefingLink.destination(intent, packageName.endsWith(".debug"))
        if (intent.action == PcTrainerRoutes.OPEN_TRAINING_ACTION) openTrainingFromNotification.value = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.action == PcTrainerRoutes.OPEN_TRAINING_ACTION) {
            openTrainingFromNotification.value = true
        }
        if (savedInstanceState == null) {
            briefingDestination.value = BriefingLink.destination(intent, packageName.endsWith(".debug"))
        }
        enableEdgeToEdge()
        setContent {
            val themeConfig by themeRepository.themeConfig.collectAsStateWithLifecycle(
                initialValue = ThemeConfig(),
            )
            LifeAssistanceTheme(themeConfig = themeConfig) {
                val navController = rememberNavController()
                val hasTrainingSession by training.hasSession.collectAsStateWithLifecycle(initialValue = training.isActive)
                val entry by navController.currentBackStackEntryAsState()
                val route = entry?.destination?.route
                var homeCardVisible by remember { mutableStateOf(true) }
                val openFromNotification by openTrainingFromNotification.collectAsStateWithLifecycle()
                val issueRoute by briefingDestination.collectAsStateWithLifecycle()
                LaunchedEffect(issueRoute, route) {
                    val target = issueRoute ?: return@LaunchedEffect
                    if (route == null) return@LaunchedEffect
                    val locked = BriefingLink.tool in privacy.settings.first().lockedToolIds
                    briefingDestination.value = null
                    if (visibility.isHidden(BriefingLink.tool)) return@LaunchedEffect
                    val open = {
                        if (!visibility.isHidden(BriefingLink.tool)) navController.navigate(target) {
                            popUpTo(AppRoutes.HOME)
                        }
                    }
                    if (locked) {
                        BiometricAuthHelper.authenticate(this@MainActivity, "解锁 每日简报",
                            onSuccess = open, onError = {})
                    } else open()
                }
                val navigateToTraining = {
                    if (training.isActive) navController.navigate(PcTrainerRoutes.TRAINING) { launchSingleTop = true }
                }
                val openTraining = {
                    if (training.isActive) {
                        val current = navController.currentBackStackEntry
                        if (current?.destination?.route == AppRoutes.TOOL_MANAGEMENT) {
                            current.savedStateHandle[TOOL_MANAGEMENT_TRAINING_REQUEST] = true
                        } else {
                            navigateToTraining()
                        }
                    }
                }
                LaunchedEffect(openFromNotification, route) {
                    if (openFromNotification && route != null) {
                        openTrainingFromNotification.value = false
                        openTraining()
                    }
                }
                val showFloating = hasTrainingSession && route != null && route != PcTrainerRoutes.TRAINING &&
                    (route != AppRoutes.HOME || !homeCardVisible)
                Box(Modifier.fillMaxSize()) {
                    NavHost(
                        navController = navController,
                        startDestination = AppRoutes.HOME,
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        composable(AppRoutes.HOME) { homeEntry ->
                            val revealCard by homeEntry.savedStateHandle
                                .getStateFlow(PcTrainerRoutes.REVEAL_TRAINING_CARD, false).collectAsStateWithLifecycle()
                            HomeDashboardScreen(
                                activity = this@MainActivity,
                                onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                                onOpenToolManagement = { navController.navigate(AppRoutes.TOOL_MANAGEMENT) },
                                onOpenTool = { destination -> navController.navigate(destination) },
                                training = training,
                                hasTrainingSession = hasTrainingSession,
                                revealTrainingCard = revealCard,
                                onTrainingCardRevealed = {
                                    homeEntry.savedStateHandle[PcTrainerRoutes.REVEAL_TRAINING_CARD] = false
                                },
                                onTrainingCardVisibilityChanged = { homeCardVisible = it },
                                onOpenTraining = openTraining,
                            )
                        }
                        composable(AppRoutes.SETTINGS) {
                            SystemSettingsScreen(
                                onBack = { navController.popBackStack() },
                                onOpenVoiceHub = { navController.navigate(AppRoutes.VOICE_HUB) },
                                onOpenToolManagement = { navController.navigate(AppRoutes.TOOL_MANAGEMENT) },
                                onOpenRoleSettings = { navController.navigate(AppRoutes.ROLE_SETTINGS) },
                                onOpenAbout = { navController.navigate(AppRoutes.ABOUT) },
                            )
                        }
                        composable(AppRoutes.ROLE_SETTINGS) {
                            RoleSettingsScreen(onBack = { navController.popBackStack() })
                        }
                        composable(AppRoutes.VOICE_HUB) {
                            VoiceHubScreen(onBack = { navController.popBackStack() })
                        }
                        composable(AppRoutes.TOOL_MANAGEMENT) { managementEntry ->
                            val trainingExitRequested by managementEntry.savedStateHandle
                                .getStateFlow(TOOL_MANAGEMENT_TRAINING_REQUEST, false).collectAsStateWithLifecycle()
                            ToolManagementScreen(
                                onBack = { navController.popBackStack() },
                                onOpenTraining = navigateToTraining,
                                trainingExitRequested = trainingExitRequested,
                                onTrainingExitRequestConsumed = {
                                    managementEntry.savedStateHandle[TOOL_MANAGEMENT_TRAINING_REQUEST] = false
                                },
                            )
                        }
                        composable(AppRoutes.ABOUT) {
                            AboutAppScreen(
                                onBack = { navController.popBackStack() },
                                onOpenSource = { navController.navigate(AppRoutes.OPEN_SOURCE) },
                            )
                        }
                        composable(AppRoutes.OPEN_SOURCE) {
                            OpenSourceScreen(onBack = { navController.popBackStack() })
                        }

                        toolRegistry.tools.forEach { plugin ->
                            plugin.registerNavGraph(navGraphBuilder = this, navController = navController)
                        }
                    }
                    if (showFloating) {
                        Box(
                            Modifier.matchParentSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
                            contentAlignment = Alignment.BottomEnd,
                        ) {
                            PcTrainingMonitor(
                                training = training,
                                onExpand = openTraining,
                                floating = true,
                            )
                        }
                    }
                }
            }
        }
    }
}
