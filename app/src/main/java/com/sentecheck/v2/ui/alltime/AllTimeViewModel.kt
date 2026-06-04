package com.sentecheck.v2.ui.alltime

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.db.dao.MonthSummaryRow
import com.sentecheck.v2.data.repository.TransactionRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class AllTimeUiState(
    val isLoading: Boolean = true,
    val totalIn: Long = 0L,
    val totalOut: Long = 0L,
    val topMerchants: List<Pair<String, Long>> = emptyList(),
    val topPeople: List<Pair<String, Long>> = emptyList(),
    val monthSummaries: List<MonthSummaryRow> = emptyList(),
    val transactionCount: Int = 0
) {
    val net: Long get() = totalIn - totalOut
}

class AllTimeViewModel(private val repository: TransactionRepository) : ViewModel() {

    private val _uiState = MutableStateFlow(AllTimeUiState())
    val uiState: StateFlow<AllTimeUiState> = _uiState.asStateFlow()

    init { load() }

    private fun load() {
        viewModelScope.launch {
            coroutineScope {
                val inJob        = async { repository.sumInAllTime() }
                val outJob       = async { repository.sumOutAllTime() }
                val merchantsJob = async {
                    repository.topMerchantsAllTimeNamed(5).map { it.displayName to it.total }
                }
                val peopleJob    = async {
                    repository.topPeopleAllTime(5).map { it.personName to it.total }
                }
                val monthsJob    = async { repository.monthSummaries() }
                val countJob     = async { repository.countAllTransactions() }

                _uiState.value = AllTimeUiState(
                    isLoading        = false,
                    totalIn          = inJob.await(),
                    totalOut         = outJob.await(),
                    topMerchants     = merchantsJob.await(),
                    topPeople        = peopleJob.await(),
                    monthSummaries   = monthsJob.await(),
                    transactionCount = countJob.await()
                )
            }
        }
    }
}
