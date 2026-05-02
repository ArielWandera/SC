package com.sentecheck.v2.ui.main

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Insights
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Person
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavController
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.TextSecondaryDark

data class BottomNavItem(
    val route: String,
    val label: String,
    val icon:  ImageVector
)

// Settings is intentionally absent — it lives in the Dashboard header gear icon.
// Loans is intentionally absent — accessible from Settings.
val bottomNavItems = listOf(
    BottomNavItem(Screen.Home.route,         "Home",         Icons.Filled.Home),
    BottomNavItem(Screen.Transactions.route, "Transactions", Icons.Filled.List),
    BottomNavItem(Screen.People.route,       "People",       Icons.Filled.Person),
    BottomNavItem(Screen.Insights.route,     "Insights",     Icons.Filled.Insights),
)

@Composable
fun MainScaffold(
    navController: NavController,
    content: @Composable () -> Unit
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        bottomBar = {
            NavigationBar {
                bottomNavItems.forEach { item ->
                    val selected = currentRoute == item.route ||
                        currentRoute?.startsWith("${item.route}?") == true
                    NavigationBarItem(
                        icon     = { Icon(item.icon, contentDescription = item.label) },
                        label    = { Text(item.label) },
                        selected = selected,
                        colors   = NavigationBarItemDefaults.colors(
                            indicatorColor       = GoldAccent.copy(alpha = 0.15f),
                            selectedIconColor    = GoldAccent,
                            selectedTextColor    = GoldAccent,
                            unselectedIconColor  = TextSecondaryDark,
                            unselectedTextColor  = TextSecondaryDark,
                        ),
                        onClick  = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState    = true
                            }
                        }
                    )
                }
            }
        }
    ) { paddingValues ->
        Box(modifier = Modifier.padding(paddingValues)) {
            content()
        }
    }
}
