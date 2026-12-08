package com.lifeassistance.core.toolapi

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState

fun NavGraphBuilder.toolDestination(
    route: String,
    toolId: String,
    visibility: ToolVisibility,
    controller: NavHostController,
    content: @Composable () -> Unit,
) {
    composable(route) { destination ->
        val availability by visibility.state.collectAsState()
        val current by controller.currentBackStackEntryAsState()
        if (toolId in availability.hiddenIds) {
            LaunchedEffect(current) {
                if (controller.currentBackStackEntry == destination) controller.popBackStack()
            }
        } else {
            content()
        }
    }
}
