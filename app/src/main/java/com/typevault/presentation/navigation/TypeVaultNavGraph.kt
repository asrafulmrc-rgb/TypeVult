package com.typevault.presentation.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.typevault.presentation.clips.ClipsScreen
import com.typevault.presentation.insights.InsightsScreen
import com.typevault.presentation.location.LocationIntelligenceScreen
import com.typevault.presentation.onboarding.OnboardingScreen
import com.typevault.presentation.reveal.LadderRevealScreen
import com.typevault.presentation.settings.ExcludedAppsScreen
import com.typevault.presentation.settings.RecycleBinScreen
import com.typevault.presentation.settings.SettingsScreen
import com.typevault.presentation.typing.TypingHistoryScreen

sealed class TopTab(val route: String, val label: String, val icon: ImageVector) {
    data object Typing : TopTab("typing", "Typing", Icons.Default.Keyboard)
    data object Clips : TopTab("clips", "Clips", Icons.Default.ContentPaste)
    data object Insights : TopTab("insights", "Insights", Icons.Default.BarChart)
    data object Settings : TopTab("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun TypeVaultNavGraph(isOnboardingCompleted: Boolean) {
    val navController = rememberNavController()
    val tabs = listOf(TopTab.Typing, TopTab.Clips, TopTab.Insights, TopTab.Settings)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = currentRoute in tabs.map { it.route }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = currentRoute == tab.route,
                            onClick = {
                                navController.navigate(tab.route) {
                                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (isOnboardingCompleted) TopTab.Typing.route else "onboarding",
            modifier = Modifier.padding(innerPadding)
        ) {
            composable("onboarding") {
                OnboardingScreen(
                    onFinished = {
                        navController.navigate(TopTab.Typing.route) {
                            popUpTo("onboarding") { inclusive = true }
                        }
                    }
                )
            }
            composable(TopTab.Typing.route) {
                TypingHistoryScreen(onOpenReveal = { id -> navController.navigate("reveal/$id") })
            }
            composable(TopTab.Clips.route) {
                ClipsScreen()
            }
            composable(TopTab.Insights.route) {
                InsightsScreen(onOpenLocationIntelligence = { navController.navigate("location") })
            }
            composable(TopTab.Settings.route) {
                SettingsScreen(
                    onOpenRecycleBin = { navController.navigate("recycle_bin") },
                    onOpenExcludedApps = { navController.navigate("excluded_apps") }
                )
            }
            composable(
                route = "reveal/{sessionId}",
                arguments = listOf(navArgument("sessionId") { type = NavType.LongType })
            ) {
                LadderRevealScreen(onBack = { navController.popBackStack() })
            }
            composable("location") {
                LocationIntelligenceScreen(
                    onBack = { navController.popBackStack() },
                    onOpenReveal = { id -> navController.navigate("reveal/$id") }
                )
            }
            composable("recycle_bin") {
                RecycleBinScreen(onBack = { navController.popBackStack() })
            }
            composable("excluded_apps") {
                ExcludedAppsScreen(onBack = { navController.popBackStack() })
            }
        }
    }
}
