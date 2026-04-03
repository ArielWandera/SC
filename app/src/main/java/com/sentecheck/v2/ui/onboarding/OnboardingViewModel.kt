package com.sentecheck.v2.ui.onboarding

import android.app.Application
import android.telephony.SubscriptionManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.sentecheck.v2.SenteCheckApp
import com.sentecheck.v2.data.db.entity.SimProfile
import com.sentecheck.v2.worker.BackfillWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---------------------------------------------------------------------------
// Domain types shared across onboarding screens
// ---------------------------------------------------------------------------

enum class SimLabel(val displayName: String) {
    MTN_MOMO("MTN MoMo"),
    AIRTEL_MONEY("Airtel Money"),
    DATA_ONLY("Data Only / Other")
}

enum class BackfillLimit(val value: Int, val displayKey: String) {
    LAST_100(100,         "backfill_100"),
    LAST_500(500,         "backfill_500"),
    LAST_1000(1_000,      "backfill_1000"),
    ALL(Int.MAX_VALUE,    "backfill_all")
}

data class DetectedSim(
    val slotIndex: Int,
    val carrierName: String,
    val phoneNumber: String
)

// ---------------------------------------------------------------------------
// ViewModel
// ---------------------------------------------------------------------------

class OnboardingViewModel(app: Application) : AndroidViewModel(app) {

    private val senteCheckApp = app as SenteCheckApp
    private val securePrefs   = senteCheckApp.securePrefs
    private val context       = app.applicationContext

    // --- Consent ---

    fun recordConsent() {
        securePrefs.consentTimestamp = System.currentTimeMillis()
    }

    // --- SIM detection ---

    val detectedSims: List<DetectedSim> by lazy { detectSims() }

    private val _simLabels = MutableStateFlow(
        mapOf(0 to SimLabel.MTN_MOMO, 1 to SimLabel.AIRTEL_MONEY)
    )
    val simLabels: StateFlow<Map<Int, SimLabel>> = _simLabels.asStateFlow()

    fun setSimLabel(slotIndex: Int, label: SimLabel) {
        _simLabels.update { it + (slotIndex to label) }
    }

    private fun detectSims(): List<DetectedSim> {
        return try {
            val sm   = context.getSystemService(SubscriptionManager::class.java)
            val subs = sm.activeSubscriptionInfoList ?: return defaultSims()
            subs.map { info ->
                val slot = SubscriptionManager.getSlotIndex(info.subscriptionId)
                    .let { if (it == SubscriptionManager.INVALID_SIM_SLOT_INDEX) info.simSlotIndex else it }
                DetectedSim(
                    slotIndex   = slot,
                    carrierName = info.carrierName?.toString() ?: "SIM ${slot + 1}",
                    phoneNumber = @Suppress("DEPRECATION") info.number ?: ""
                )
            }.sortedBy { it.slotIndex }
        } catch (_: SecurityException) {
            defaultSims()
        }
    }

    private fun defaultSims() = listOf(
        DetectedSim(0, "SIM 1", ""),
        DetectedSim(1, "SIM 2", "")
    )

    fun saveSimProfiles() {
        viewModelScope.launch(Dispatchers.IO) {
            val dao = senteCheckApp.database.simProfileDao()
            dao.deleteAll()
            _simLabels.value.entries
                .filter { (_, label) -> label != SimLabel.DATA_ONLY }
                .forEach { (slot, label) ->
                    val sim = detectedSims.find { it.slotIndex == slot }
                    dao.insert(
                        SimProfile(
                            slot        = slot,
                            label       = label.displayName,
                            phoneNumber = sim?.phoneNumber ?: ""
                        )
                    )
                }
        }
    }

    // --- Backfill ---

    private val _selectedLimit = MutableStateFlow(BackfillLimit.LAST_500)
    val selectedLimit: StateFlow<BackfillLimit> = _selectedLimit.asStateFlow()

    fun selectBackfillLimit(limit: BackfillLimit) { _selectedLimit.value = limit }

    val backfillWorkInfo: Flow<WorkInfo?> =
        WorkManager.getInstance(context)
            .getWorkInfosForUniqueWorkFlow(BackfillWorker.WORK_NAME)
            .map { it.firstOrNull() }

    fun startBackfill() {
        val request = OneTimeWorkRequestBuilder<BackfillWorker>()
            .setInputData(workDataOf(BackfillWorker.KEY_LIMIT to _selectedLimit.value.value))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            BackfillWorker.WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    // --- Complete onboarding ---

    fun completeOnboarding() {
        securePrefs.onboardingComplete = true
    }
}
