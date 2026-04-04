package com.sentecheck.v2

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.sentecheck.v2.navigation.AppNavHost
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.theme.SenteCheckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Prevent screenshots and recent-apps thumbnail from showing financial data
        window.setFlags(
            WindowManager.LayoutParams.FLAG_SECURE,
            WindowManager.LayoutParams.FLAG_SECURE
        )

        val app = application as SenteCheckApp
        val securePrefs = app.securePrefs

        val startDestination = if (securePrefs.onboardingComplete) {
            Screen.Home.route
        } else {
            Screen.Welcome.route
        }

        // Catch up on any SMS that arrived while the app was closed
        if (securePrefs.onboardingComplete) {
            lifecycleScope.launch(Dispatchers.IO) {
                val since = securePrefs.lastSyncTimestamp
                val inserted = app.smsRepository.syncSince(since)
                if (inserted > 0) {
                    app.smsRepository.detectInternalTransfers()
                }
                securePrefs.lastSyncTimestamp = System.currentTimeMillis()

                // Apply data retention policy
                val retentionYears = securePrefs.dataRetentionYears
                if (retentionYears > 0) {
                    val cutoffMs = System.currentTimeMillis() -
                            (retentionYears * 365L * 24 * 60 * 60 * 1000)
                    app.database.transactionDao().deleteOlderThan(cutoffMs)
                }

                // Re-parse any transactions from an older parser version
                app.smsRepository.reParseStaleTransactions()
            }
        }

        enableEdgeToEdge()
        setContent {
            SenteCheckTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val navController = rememberNavController()
                    AppNavHost(
                        navController    = navController,
                        startDestination = startDestination,
                        app              = app
                    )
                }
            }
        }
    }
}
