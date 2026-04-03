package com.sentecheck.v2.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.sentecheck.v2.ui.onboarding.OnboardingViewModel
import com.sentecheck.v2.ui.onboarding.screens.BackfillScreen
import com.sentecheck.v2.ui.onboarding.screens.BatteryScreen
import com.sentecheck.v2.ui.onboarding.screens.PermissionScreen
import com.sentecheck.v2.ui.onboarding.screens.SimSetupScreen
import com.sentecheck.v2.ui.onboarding.screens.WelcomeScreen

sealed class Screen(val route: String) {
    object Welcome    : Screen("onboarding/welcome")
    object Permission : Screen("onboarding/permission")
    object SimSetup   : Screen("onboarding/sim_setup")
    object Backfill   : Screen("onboarding/backfill")
    object Battery    : Screen("onboarding/battery")
    object Home       : Screen("home")
}

private const val ONBOARDING_GRAPH = "onboarding"

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: String,
    modifier: Modifier = Modifier
) {
    NavHost(
        navController    = navController,
        startDestination = startDestination,
        modifier         = modifier
    ) {
        navigation(startDestination = Screen.Welcome.route, route = ONBOARDING_GRAPH) {

            composable(Screen.Welcome.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = viewModel(parent)
                WelcomeScreen(navController = navController, viewModel = vm)
            }

            composable(Screen.Permission.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = viewModel(parent)
                PermissionScreen(navController = navController, viewModel = vm)
            }

            composable(Screen.SimSetup.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = viewModel(parent)
                SimSetupScreen(navController = navController, viewModel = vm)
            }

            composable(Screen.Backfill.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = viewModel(parent)
                BackfillScreen(navController = navController, viewModel = vm)
            }

            composable(Screen.Battery.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                val vm: OnboardingViewModel = viewModel(parent)
                BatteryScreen(navController = navController, viewModel = vm)
            }
        }

        // Phase 3 placeholder
        composable(Screen.Home.route) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Dashboard — Phase 3")
            }
        }
    }
}
