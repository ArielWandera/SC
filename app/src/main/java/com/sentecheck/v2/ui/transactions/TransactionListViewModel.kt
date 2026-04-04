package com.sentecheck.v2.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.sentecheck.v2.data.db.entity.Transaction
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map

data class TransactionListUiState(
    val searchQuery: String = "",
    val selectedMonthKey: String? = null,  // null = all months
    val unknownCount: Int = 0
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TransactionListViewModel(
    private val repository: TransactionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TransactionListUiState())
    val uiState: StateFlow<TransactionListUiState> = _uiState.asStateFlow()

    private val searchQuery = MutableStateFlow("")
    private val monthFilter = MutableStateFlow<String?>(null)

    val transactions: Flow<PagingData<TransactionUiModel>> =
        combine(
            searchQuery.debounce(300).distinctUntilChanged(),
            monthFilter
        ) { query, month -> Pair(query, month) }
        .flatMapLatest { (query, month) ->
            when {
                query.isNotBlank() -> repository.search(query)
                month != null      -> repository.getByMonthPaged(month)
                else               -> repository.getTransactionsPaged()
            }.map { pagingData ->
                pagingData.map { it.toUiModel() }
            }
        }
        .cachedIn(viewModelScope)

    val unknownCount: Flow<Int> = repository.getUnknownCount()

    fun setSearchQuery(query: String) {
        searchQuery.value = query
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun setMonthFilter(monthKey: String?) {
        monthFilter.value = monthKey
        _uiState.value = _uiState.value.copy(selectedMonthKey = monthKey)
    }

    fun clearSearch() {
        setSearchQuery("")
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value = TransactionListUiState()
    }
}

private fun Transaction.toUiModel() = TransactionUiModel(
    id = id,
    amount = Formatters.formatAmount(amount),
    amountPositive = type in listOf("RECEIVED", "LOAN_RECEIVED"),
    counterparty = "—",   // resolved in screen via merchant/person join if needed
    dateLabel = Formatters.formatDate(timestamp),
    typeLabel = type.lowercase().replace('_', ' ')
        .replaceFirstChar { it.uppercase() },
    simSlot = simSlot,
    isInternalTransfer = isInternalTransfer,
    category = null       // enriched later via merchant lookup
)
