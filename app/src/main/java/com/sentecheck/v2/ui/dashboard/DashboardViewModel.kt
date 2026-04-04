package com.sentecheck.v2.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.MonthSummary
import com.sentecheck.v2.domain.model.RankedSpender
import com.sentecheck.v2.domain.usecase.GetMonthSummaryUseCase
import com.sentecheck.v2.domain.usecase.GetRankedSpendersUseCase
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class DashboardFilter { ALL, IN, OUT }

data class DashboardUiState(
    val isLoading: Boolean = true,
    val summary: MonthSummary? = null,
    val rankedSpenders: List<RankedSpender> = emptyList(),
    val filter: DashboardFilter = DashboardFilter.ALL,
    val currentMonthKey: String = "",
    val availableMonths: List<String> = emptyList(),
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

class DashboardViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val getMonthSummary = GetMonthSummaryUseCase(repository)
    private val getRankedSpenders = GetRankedSpendersUseCase(repository)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var allMonths: List<String> = emptyList()

    init {
        loadInitial()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            val months = repository.getAllMonthKeys()
            val current = Formatters.currentMonthKey()
            // Include current month even if no transactions yet
            allMonths = if (months.contains(current)) months else (months + current).sorted()
            val startKey = current
            _uiState.value = _uiState.value.copy(
                availableMonths = allMonths,
                currentMonthKey = startKey
            )
            loadMonth(startKey)
        }
    }

    private fun loadMonth(monthKey: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val summary = getMonthSummary(monthKey)
            val spenders = getRankedSpenders(monthKey)
            val idx = allMonths.indexOf(monthKey)
            _uiState.value = _uiState.value.copy(
                isLoading = false,
                summary = summary,
                rankedSpenders = spenders,
                currentMonthKey = monthKey,
                canGoBack = idx > 0,
                canGoForward = idx < allMonths.lastIndex
            )
        }
    }

    fun goToPreviousMonth() {
        val idx = allMonths.indexOf(_uiState.value.currentMonthKey)
        if (idx > 0) loadMonth(allMonths[idx - 1])
    }

    fun goToNextMonth() {
        val idx = allMonths.indexOf(_uiState.value.currentMonthKey)
        if (idx < allMonths.lastIndex) loadMonth(allMonths[idx + 1])
    }

    fun jumpToMonth(monthKey: String) {
        if (allMonths.contains(monthKey)) loadMonth(monthKey)
    }

    fun setFilter(filter: DashboardFilter) {
        _uiState.value = _uiState.value.copy(filter = filter)
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value = DashboardUiState()
    }
}
