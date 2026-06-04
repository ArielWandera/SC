package com.sentecheck.v2.ui.merchants

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.sentecheck.v2.data.db.dao.MonthlyMerchantTotal
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.repository.FilterParams
import com.sentecheck.v2.data.repository.SortOrder
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import com.sentecheck.v2.ui.transactions.toUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MerchantDetailUiState(
    val isLoading: Boolean = true,
    val merchant: Merchant? = null,
    val totalSpent: String = "",
    val monthlyTotals: List<MonthlyMerchantTotal> = emptyList()
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class MerchantDetailViewModel(
    private val repository: TransactionRepository,
    private val merchantId: Long,
    private val simProfileDao: SimProfileDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(MerchantDetailUiState())
    val uiState: StateFlow<MerchantDetailUiState> = _uiState.asStateFlow()

    val simLabels: StateFlow<Map<Int, String>> = simProfileDao.getAll()
        .map { profiles -> profiles.associate { it.slot to it.label } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    // Filter state
    val direction   = MutableStateFlow<String?>(null)
    val simSlot     = MutableStateFlow<Int?>(null)
    val amountQuery = MutableStateFlow("")

    private data class MerchantFilter(
        val labels: Map<Int, String>,
        val direction: String?,
        val simSlot: Int?,
        val amountText: String
    )

    val transactions: Flow<PagingData<TransactionUiModel>> =
        combine(
            simLabels,
            direction,
            simSlot,
            amountQuery.debounce(300).distinctUntilChanged()
        ) { labels, dir, slot, amt -> MerchantFilter(labels, dir, slot, amt) }
        .flatMapLatest { f ->
            val params = FilterParams(
                merchantId  = merchantId,
                direction   = f.direction,
                simSlot     = f.simSlot,
                amountExact = f.amountText.trim().toLongOrNull(),
                sortOrder   = SortOrder.NEWEST
            )
            repository.getFilteredPaged(params)
                .map { pagingData -> pagingData.map { it.toUiModel(f.labels) } }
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
