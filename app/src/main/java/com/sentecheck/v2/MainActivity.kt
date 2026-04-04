package com.sentecheck.v2

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.compose.rememberNavController
import com.sentecheck.v2.navigation.AppNavHost
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.SenteCheckApp
import com.sentecheck.v2.ui.theme.SenteCheckTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Prevent screenshots and recent-apps thumbnail from showing financial data
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        val securePrefs = (application as SenteCheckApp).securePrefs
        val startDestination = if (securePrefs.onboardingComplete) {
            Screen.Home.route
        } else {
            Screen.Welcome.route
        }

        enableEdgeToEdge()
        setContent {
            SenteCheckTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    AppNavHost(
                        navController    = navController,
                        startDestination = startDestination,
                        app              = application as SenteCheckApp
                    )
                }
            }
        }
    }
}
