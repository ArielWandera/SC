package com.sentecheck.v2

import android.os.Bundle
import android.view.WindowManager
import com.sentecheck.v2.BuildConfig
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.sentecheck.v2.navigation.AppNavHost
import com.sentecheck.v2.navigation.MAIN_GRAPH
import com.sentecheck.v2.navigation.ONBOARDING_GRAPH
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.security.BiometricLockManager
import com.sentecheck.v2.security.LockState
import com.sentecheck.v2.ui.lock.LockScreen
import com.sentecheck.v2.ui.lock.NoLockScreenWarning
import com.sentecheck.v2.ui.theme.SenteCheckTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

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
            MAIN_GRAPH
        } else {
            ONBOARDING_GRAPH
        }

        // Catch up on any SMS that arrived while the app was closed
        if (securePrefs.onboardingComplete) {
            lifecycleScope.launch(Dispatchers.IO) {
                val since = securePrefs.lastSyncTimestamp
                val inserted = app.smsRepository.syncSince(since)
                securePrefs.lastSyncTimestamp = System.currentTimeMillis()

                // Refresh balance and card info from latest SMS (before dedup/reparsing)
                // This ensures dashboard shows the most recent balance, not an older SMS
                app.smsRepository.refreshSideChannelData()

                // Apply data retention policy
                val retentionYears = securePrefs.dataRetentionYears
                if (retentionYears > 0) {
                    val cutoffMs = System.currentTimeMillis() -
                            (retentionYears * 365L * 24 * 60 * 60 * 1000)
                    app.database.transactionDao().deleteOlderThan(cutoffMs)
                }

                // Re-parse any transactions from an older parser version
                app.smsRepository.reParseStaleTransactions()
                // Patch zero-amount bundles every launch — catches bundles that previously
                // had no "next" balance anchor but may now have one after new transactions arrived
                app.smsRepository.patchZeroAmountBundles()
                // Remove exact-body duplicates and Financial Transaction Id duplicates
                app.smsRepository.retroactiveDedup()
                // Soft-delete reversed transactions from FAILED TRANSACTION SMS
                app.smsRepository.retroactiveHandleFailedTransactions()
                // Flag cross-SIM transfers — run every launch so historical pairs are caught
                app.smsRepository.detectInternalTransfers()
                // Link all cash withdrawals to "Me" person (self-transactions)
                app.smsRepository.retroactiveLinkWithdrawalsToSelf()
                // Log and re-parse stored UNKNOWNs (catches parser bug fixes)
                if (BuildConfig.DEBUG) app.smsRepository.reParseUnknowns()
            }
        }

        enableEdgeToEdge()
        setContent {
            SenteCheckTheme {
                Surface(modifier = Modifier.fillMaxSize()) {

                    val lockState by BiometricLockManager.lockState.collectAsState()

                    when (lockState) {
                        LockState.LOCKED -> {
                            LockScreen(
                                onUnlockClicked = {
                                    BiometricLockManager.prompt(
                                        activity = this@MainActivity,
                                        onNoLockScreen = {
                                            // State transitions to NO_LOCK_SCREEN inside prompt()
                                        }
                                    )
                                }
                            )
                        }

                        LockState.NO_LOCK_SCREEN -> {
                            // Show warning once; remember it so it never shows again
                            if (!securePrefs.noLockScreenWarned) {
                                NoLockScreenWarning(
                                    onDismiss = {
                                        securePrefs.noLockScreenWarned = true
                                        BiometricLockManager.forceUnlock()
                                    }
                                )
                            } else {
                                // Already warned previously — just let them in
                                BiometricLockManager.forceUnlock()
                                AppContent(app, startDestination)
                            }
                        }

                        LockState.UNLOCKED -> {
                            AppContent(app, startDestination)
                        }
                    }
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // Decides whether to prompt based on cold launch vs. background time
        BiometricLockManager.onAppForegrounded(this)

        // If already LOCKED, trigger the prompt immediately — no tap required
        if (BiometricLockManager.lockState.value == LockState.LOCKED) {
            BiometricLockManager.prompt(
                activity = this,
                onNoLockScreen = { /* handled in setContent */ }
            )
        }
    }

    override fun onStop() {
        super.onStop()
        BiometricLockManager.onAppBackgrounded()
    }
}

@androidx.compose.runtime.Composable
private fun AppContent(app: SenteCheckApp, startDestination: String) {
    val navController = rememberNavController()
    AppNavHost(
        navController    = navController,
        startDestination = startDestination,
        app              = app
    )
}
