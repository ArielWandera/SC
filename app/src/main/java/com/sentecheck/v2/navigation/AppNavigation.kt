package com.sentecheck.v2.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import androidx.navigation.navArgument
import com.sentecheck.v2.SenteCheckApp
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.flags.LocalFeatureFlags
import com.sentecheck.v2.ui.dashboard.DashboardScreen
import com.sentecheck.v2.ui.dashboard.DashboardViewModel
import com.sentecheck.v2.ui.main.MainScaffold
import com.sentecheck.v2.ui.merchants.MerchantDetailScreen
import com.sentecheck.v2.ui.merchants.MerchantDetailViewModel
import com.sentecheck.v2.ui.onboarding.OnboardingViewModel
import com.sentecheck.v2.ui.onboarding.screens.BackfillScreen
import com.sentecheck.v2.ui.onboarding.screens.BatteryScreen
import com.sentecheck.v2.ui.onboarding.screens.PermissionScreen
import com.sentecheck.v2.ui.onboarding.screens.SimSetupScreen
import com.sentecheck.v2.ui.onboarding.screens.WelcomeScreen
import com.sentecheck.v2.ui.insights.InsightsScreen
import com.sentecheck.v2.ui.insights.InsightsViewModel
import com.sentecheck.v2.ui.loans.LoanScreen
import com.sentecheck.v2.ui.loans.LoanViewModel
import com.sentecheck.v2.ui.settings.SettingsScreen
import com.sentecheck.v2.ui.settings.SettingsViewModel
import com.sentecheck.v2.ui.people.PeopleScreen
import com.sentecheck.v2.ui.people.PeopleViewModel
import com.sentecheck.v2.ui.transactions.TransactionListScreen
import com.sentecheck.v2.ui.transactions.TransactionListViewModel

sealed class Screen(val route: String) {
    // Onboarding
    object Welcome    : Screen("onboarding/welcome")
    object Permission : Screen("onboarding/permission")
    object SimSetup   : Screen("onboarding/sim_setup")
    object Backfill   : Screen("onboarding/backfill")
    object Battery    : Screen("onboarding/battery")

    // Main
    object Home         : Screen("home")
    object Transactions : Screen("transactions") {
        const val routePattern = "transactions?monthKey={monthKey}&direction={direction}"
        fun deepLink(monthKey: String? = null, direction: String? = null): String {
            val parts = buildList {
                monthKey?.let  { add("monthKey=$it") }
                direction?.let { add("direction=$it") }
            }.joinToString("&")
            return if (parts.isEmpty()) route else "$route?$parts"
        }
    }
    object Loans        : Screen("loans")
    object Settings     : Screen("settings")

    // People
    object People : Screen("people")

    // Insights
    object Insights : Screen("insights")

    // Detail
    object MerchantDetail : Screen("merchant/{merchantId}") {
        fun route(merchantId: Long) = "merchant/$merchantId"
    }
}

internal const val ONBOARDING_GRAPH = "onboarding"
internal const val MAIN_GRAPH       = "main"

@Composable
fun AppNavHost(
    navController: NavHostController,
    startDestination: String,
    app: SenteCheckApp,
    modifier: Modifier = Modifier
) {
    // Build shared dependencies once — survives recomposition
    val repository = remember {
        TransactionRepository(
            transactionDao = app.database.transactionDao(),
            merchantDao    = app.database.merchantDao()
        )
    }
    val personDao      = remember { app.database.personDao() }
    val simProfileDao  = remember { app.database.simProfileDao() }
    val featureFlags   = remember { LocalFeatureFlags(app.securePrefs) }

    NavHost(
        navController    = navController,
        startDestination = startDestination,
        modifier         = modifier
    ) {

        // ---------------------------------------------------------------
        // Onboarding graph — ViewModel scoped to graph lifetime
        // ---------------------------------------------------------------
        navigation(startDestination = Screen.Welcome.route, route = ONBOARDING_GRAPH) {

            composable(Screen.Welcome.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                WelcomeScreen(navController, viewModel(parent))
            }
            composable(Screen.Permission.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                PermissionScreen(navController, viewModel(parent))
            }
            composable(Screen.SimSetup.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                SimSetupScreen(navController, viewModel(parent))
            }
            composable(Screen.Backfill.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                BackfillScreen(navController, viewModel(parent))
            }
            composable(Screen.Battery.route) { entry ->
                val parent = remember(entry) { navController.getBackStackEntry(ONBOARDING_GRAPH) }
                BatteryScreen(navController, viewModel(parent))
            }
        }

        // ---------------------------------------------------------------
        // Main graph — bottom nav lives here
        // ---------------------------------------------------------------
        navigation(startDestination = Screen.Home.route, route = MAIN_GRAPH) {

            composable(Screen.Home.route) {
                val vm: DashboardViewModel = viewModel(
                    factory = viewModelFactory { initializer { DashboardViewModel(repository) } }
                )
                MainScaffold(navController) {
                    DashboardScreen(navController, vm)
                }
            }
            composable(
                route     = Screen.Transactions.routePattern,
                arguments = listOf(
                    navArgument("monthKey")  { type = NavType.StringType; nullable = true; defaultValue = null },
                    navArgument("direction") { type = NavType.StringType; nullable = true; defaultValue = null }
                )
            ) { entry ->
                val monthKey  = entry.arguments?.getString("monthKey")
                val direction = entry.arguments?.getString("direction")
                val vm: TransactionListViewModel = viewModel(
                    factory = viewModelFactory { initializer {
                        TransactionListViewModel(repository, simProfileDao, monthKey, direction)
                    }}
                )
                MainScaffold(navController) {
                    TransactionListScreen(navController, vm)
                }
            }
            composable(Screen.Insights.route) {
                val vm: InsightsViewModel = viewModel(
                    factory = viewModelFactory { initializer { InsightsViewModel(repository) } }
                )
                MainScaffold(navController) {
                    InsightsScreen(vm)
                }
            }
            // Loans accessible from Settings — no bottom nav slot
            composable(Screen.Loans.route) {
                val vm: LoanViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { LoanViewModel(app.database.loanDao()) }
                    }
                )
                LoanScreen(navController, vm)
            }
            composable(Screen.Settings.route) {
                val vm: SettingsViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { SettingsViewModel(app.securePrefs, app.database) }
                    }
                )
                // Settings has no bottom nav — it's a utility, not a destination
                SettingsScreen(navController, vm)
            }
            composable(Screen.People.route) {
                val vm: PeopleViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { PeopleViewModel(personDao, repository, featureFlags) }
                    }
                )
                MainScaffold(navController) {
                    PeopleScreen(navController, vm)
                }
            }
            composable(
                route     = Screen.MerchantDetail.route,
                arguments = listOf(navArgument("merchantId") { type = NavType.LongType })
            ) { entry ->
                val merchantId = entry.arguments?.getLong("merchantId") ?: return@composable
                val vm: MerchantDetailViewModel = viewModel(
                    factory = viewModelFactory {
                        initializer { MerchantDetailViewModel(repository, merchantId) }
                    }
                )
                MerchantDetailScreen(navController, vm)
            }
        }
    }
}
