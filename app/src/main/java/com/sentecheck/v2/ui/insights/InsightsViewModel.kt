package com.sentecheck.v2.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.fee.FeeInsightsUseCase
import com.sentecheck.v2.domain.fee.MonthInsights
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class InsightsUiState(
    val isLoading: Boolean = true,
    val currentMonthKey: String = "",
    val monthLabel: String = "",
    val insights: MonthInsights? = null,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

class InsightsViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val useCase = FeeInsightsUseCase(repository)

    private val _uiState = MutableStateFlow(InsightsUiState())
    val uiState: StateFlow<InsightsUiState> = _uiState.asStateFlow()

    private var allMonths: List<String> = emptyList()

    init {
        loadInitial()
    }

    private fun loadInitial() {
        viewModelScope.launch {
            val months = repository.getAllMonthKeys()
            val current = Formatters.currentMonthKey()
            allMonths = if (months.contains(current)) months else (months + current).sorted()
            loadMonth(current)
        }
    }

    private fun loadMonth(monthKey: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val insights = useCase(monthKey)
            val idx = allMonths.indexOf(monthKey)
            _uiState.value = InsightsUiState(
                isLoading        = false,
                currentMonthKey  = monthKey,
                monthLabel       = Formatters.monthLabel(monthKey),
                insights         = insights,
                canGoBack        = idx > 0,
                canGoForward     = idx < allMonths.lastIndex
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

    override fun onCleared() {
        super.onCleared()
        _uiState.value = InsightsUiState()
    }
}
