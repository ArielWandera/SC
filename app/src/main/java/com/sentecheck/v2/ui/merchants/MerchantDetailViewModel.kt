package com.sentecheck.v2.ui.merchants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.sentecheck.v2.data.db.dao.MonthlyMerchantTotal
import com.sentecheck.v2.data.db.dao.TransactionWithName
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

data class MerchantDetailUiState(
    val isLoading: Boolean = true,
    val merchant: Merchant? = null,
    val totalSpent: String = "",
    val monthlyTotals: List<MonthlyMerchantTotal> = emptyList()
)

class MerchantDetailViewModel(
    private val repository: TransactionRepository,
    private val merchantId: Long
) : ViewModel() {

    private val _uiState = MutableStateFlow(MerchantDetailUiState())
    val uiState: StateFlow<MerchantDetailUiState> = _uiState.asStateFlow()

    val transactions: Flow<PagingData<TransactionUiModel>> =
        repository.getByMerchantPaged(merchantId)
            .map { pagingData ->
                pagingData.map { row: TransactionWithName ->
                    val txn = row.transaction
                    TransactionUiModel(
                        id = txn.id,
                        amount = Formatters.formatAmount(txn.amount),
                        amountPositive = txn.type in listOf("RECEIVED", "LOAN_RECEIVED"),
                        counterparty = row.merchantDisplayName ?: _uiState.value.merchant?.displayName ?: "—",
                        dateLabel = Formatters.formatDate(txn.timestamp),
                        typeLabel = txn.type.lowercase().replace('_', ' ')
                            .replaceFirstChar { it.uppercase() },
                        rawType = txn.type,
                        simSlot = txn.simSlot,
                        isInternalTransfer = txn.isInternalTransfer,
                        category = _uiState.value.merchant?.category,
                        feeAndTax = txn.feeAndTax,
                        note = txn.note
                    )
                }
            }
            .cachedIn(viewModelScope)

    init {
        viewModelScope.launch {
            val merchant = repository.getMerchantById(merchantId)
            val total = repository.sumOutForMerchant(merchantId)
            val monthly = repository.monthlyTotalsForMerchant(merchantId)
            _uiState.value = MerchantDetailUiState(
                isLoading = false,
                merchant = merchant,
                totalSpent = Formatters.formatAmount(total),
                monthlyTotals = monthly
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value = MerchantDetailUiState()
    }
}
