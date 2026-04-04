package com.sentecheck.v2.security

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.sentecheck.v2.BuildConfig
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "BiometricLockManager"

/** How long the app can be in the background before re-locking (2 minutes). */
private const val BACKGROUND_TIMEOUT_MS = 2 * 60 * 1000L

enum class LockState {
    LOCKED,          // needs auth
    UNLOCKED,        // authenticated, good to go
    NO_LOCK_SCREEN,  // device has no PIN/pattern/fingerprint — warn but don't block
}

/**
 * Singleton that owns the lock state for the lifetime of the process.
 * MainActivity drives it via onStart / onStop.
 */
object BiometricLockManager {

    private val _lockState = MutableStateFlow(LockState.LOCKED)
    val lockState: StateFlow<LockState> = _lockState.asStateFlow()

    /** Elapsed-realtime ms when the app last moved to background. -1 = never. */
    private var backgroundedAt: Long = -1L

    /** Called from MainActivity.onStart — decides whether to prompt. */
    fun onAppForegrounded(context: Context) {
        val elapsed = if (backgroundedAt < 0) Long.MAX_VALUE
                      else SystemClock.elapsedRealtime() - backgroundedAt

        if (_lockState.value == LockState.UNLOCKED && elapsed < BACKGROUND_TIMEOUT_MS) {
            // Still within grace period — don't interrupt the user
            return
        }

        // Cold launch OR back from background > 2 min → need to re-authenticate
        _lockState.value = LockState.LOCKED
    }

    /** Called from MainActivity.onStop. */
    fun onAppBackgrounded() {
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    /**
     * Shows the BiometricPrompt. Must be called from a FragmentActivity.
     * [onNoLockScreen] is called if the device has no lock screen at all.
     */
    fun prompt(
        activity: FragmentActivity,
        onNoLockScreen: () -> Unit
    ) {
        val biometricManager = BiometricManager.from(activity)
        val authenticators = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

        when (biometricManager.canAuthenticate(authenticators)) {
            BiometricManager.BIOMETRIC_SUCCESS -> {
                showPrompt(activity)
            }
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED,
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE,
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                // No lock screen configured on this device
                _lockState.value = LockState.NO_LOCK_SCREEN
                onNoLockScreen()
            }
            else -> {
                // Treat unknown states conservatively — try to show the prompt anyway
                showPrompt(activity)
            }
        }
    }

    private fun showPrompt(activity: FragmentActivity) {
        val executor = ContextCompat.getMainExecutor(activity)
        val biometricPrompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult
                ) {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Auth succeeded")
                    _lockState.value = LockState.UNLOCKED
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Auth error $errorCode: $errString")
                    // Stay LOCKED — the screen remains shown
                    // User can retry by tapping "Unlock"
                }

                override fun onAuthenticationFailed() {
                    if (BuildConfig.DEBUG) Log.d(TAG, "Auth failed (wrong biometric)")
                    // BiometricPrompt handles retries and lockout automatically
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("SenteCheck")
            .setSubtitle("Verify your identity to continue")
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    /** Force-unlock without auth — used after "Delete all data" resets the app. */
    fun forceUnlock() {
        _lockState.value = LockState.UNLOCKED
    }
}
