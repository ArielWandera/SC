package com.sentecheck.v2.ui.budget

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.prefs.SecurePrefs
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class BudgetUiState(
    val monthLabel:   String = "",
    val totalSpent:   Long   = 0L,
    val limit:        Long   = 0L,   // 0 = not set
    val percentUsed:  Int    = 0,
    val isLoading:    Boolean = true
)

class BudgetViewModel(
    private val securePrefs: SecurePrefs,
    private val repository:  TransactionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(BudgetUiState())
    val uiState: StateFlow<BudgetUiState> = _uiState.asStateFlow()

    init { load() }

    private fun load() {
        viewModelScope.launch {
            val monthKey  = Formatters.currentMonthKey()
            val spent     = repository.sumOutForMonth(monthKey)
            val limit     = securePrefs.monthlySpendingLimit
            val pct       = if (limit > 0) ((spent * 100L) / limit).toInt().coerceAtMost(100) else 0
            _uiState.value = BudgetUiState(
                monthLabel  = Formatters.monthLabel(monthKey),
                totalSpent  = spent,
                limit       = limit,
                percentUsed = pct,
                isLoading   = false
            )
        }
    }

    fun setLimit(ugx: Long) {
        securePrefs.monthlySpendingLimit = ugx
        load()
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value = BudgetUiState()
    }
}
