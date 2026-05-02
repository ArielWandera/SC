package com.sentecheck.v2.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.db.AppDatabase
import com.sentecheck.v2.data.prefs.SecurePrefs
import com.sentecheck.v2.export.CsvExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val storeRawSms: Boolean = true,
    val dataRetentionYears: Int = 2,
    val showDeleteConfirm: Boolean = false,
    val showExportWarning: Boolean = false,
    val exportIntent: android.content.Intent? = null,
    val isExporting: Boolean = false,
    val resetComplete: Boolean = false
)

class SettingsViewModel(
    private val prefs: SecurePrefs,
    private val database: AppDatabase
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            storeRawSms        = prefs.storeRawSms,
            dataRetentionYears = prefs.dataRetentionYears
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    // ---- Toggles ----

    fun setStoreRawSms(value: Boolean) {
        prefs.storeRawSms = value
        _uiState.value = _uiState.value.copy(storeRawSms = value)
    }

    fun setDataRetentionYears(years: Int) {
        prefs.dataRetentionYears = years
        _uiState.value = _uiState.value.copy(dataRetentionYears = years)
    }

    // ---- Export ----

    fun onExportClicked() {
        _uiState.value = _uiState.value.copy(showExportWarning = true)
    }

    fun dismissExportWarning() {
        _uiState.value = _uiState.value.copy(showExportWarning = false)
    }

    fun confirmExport(context: Context) {
        _uiState.value = _uiState.value.copy(showExportWarning = false, isExporting = true)
        viewModelScope.launch {
            val intent = CsvExporter.exportAndGetShareIntent(context, database)
            _uiState.value = _uiState.value.copy(isExporting = false, exportIntent = intent)
        }
    }

    fun exportIntentConsumed() {
        _uiState.value = _uiState.value.copy(exportIntent = null)
    }

    // ---- Delete all data ----

    fun onDeleteAllClicked() {
        _uiState.value = _uiState.value.copy(showDeleteConfirm = true)
    }

    fun dismissDeleteConfirm() {
        _uiState.value = _uiState.value.copy(showDeleteConfirm = false)
    }

    fun confirmDeleteAll() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                database.transactionDao().deleteAll()
                database.merchantDao().deleteAll()
                database.personDao().deleteAll()
                database.loanDao().deleteAll()
                database.loanDao().deleteAllPayments()
                // VACUUM to reclaim disk space
                database.openHelper.writableDatabase.execSQL("VACUUM")
            }
            prefs.clearAll()
            _uiState.value = _uiState.value.copy(showDeleteConfirm = false, resetComplete = true)
        }
    }
}
