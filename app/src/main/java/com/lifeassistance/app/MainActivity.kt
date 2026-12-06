package com.lifeassistance.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.lifeassistance.app.ui.HomeDashboardScreen
import com.lifeassistance.app.ui.SystemSettingsScreen
import com.lifeassistance.app.ui.VoiceHubScreen
import com.lifeassistance.core.toolapi.ToolRegistry
import com.lifeassistance.core.ui.theme.LifeAssistanceTheme
import com.lifeassistance.core.ui.theme.ThemeConfig
import com.lifeassistance.core.ui.theme.ThemeRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

object AppRoutes {
    const val HOME = "home"
    const val SETTINGS = "settings"
    const val VOICE_HUB = "voice_hub"
}

@AndroidEntryPoint
class MainActivity : FragmentActivity() {

    @Inject
    lateinit var themeRepository: ThemeRepository

    @Inject
    lateinit var toolRegistry: ToolRegistry

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val themeConfig by themeRepository.themeConfig.collectAsStateWithLifecycle(
                initialValue = ThemeConfig(),
            )
            LifeAssistanceTheme(themeConfig = themeConfig) {
                val navController = rememberNavController()
                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.HOME,
                ) {
                    composable(AppRoutes.HOME) {
                        HomeDashboardScreen(
                            activity = this@MainActivity,
                            onOpenSettings = { navController.navigate(AppRoutes.SETTINGS) },
                            onOpenTool = { route -> navController.navigate(route) },
                        )
                    }
                    composable(AppRoutes.SETTINGS) {
                        SystemSettingsScreen(
                            onBack = { navController.popBackStack() },
                            onOpenVoiceHub = { navController.navigate(AppRoutes.VOICE_HUB) },
                        )
                    }
                    composable(AppRoutes.VOICE_HUB) {
                        VoiceHubScreen(
                            onBack = { navController.popBackStack() },
                        )
                    }

                    // Auto-register every discovered feature-* ToolPlugin's navigation graph
                    toolRegistry.tools.forEach { plugin ->
                        plugin.registerNavGraph(
                            navGraphBuilder = this,
                            navController = navController,
                        )
                    }
                }
            }
        }
    }
}
