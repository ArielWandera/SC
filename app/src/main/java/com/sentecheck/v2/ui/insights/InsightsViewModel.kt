package com.sentecheck.v2.ui.insights

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.bundle.BundleOffer
import com.sentecheck.v2.data.db.dao.CategoryTotal
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.db.dao.UserBundleDao
import com.sentecheck.v2.data.db.entity.SimProfile
import com.sentecheck.v2.data.db.entity.toBundleOffer
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.bundle.BundleInsights
import com.sentecheck.v2.domain.bundle.BundleInsightsUseCase
import com.sentecheck.v2.domain.fee.FeeInsightsUseCase
import com.sentecheck.v2.domain.fee.MonthInsights
import com.sentecheck.v2.domain.model.BalanceGap
import com.sentecheck.v2.domain.pattern.PatternInsights
import com.sentecheck.v2.domain.pattern.PatternInsightsUseCase
import com.sentecheck.v2.domain.usecase.ConsistencyCheckUseCase
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

data class InsightsUiState(
    val isLoading: Boolean = true,
    val currentMonthKey: String = "",
    val monthLabel: String = "",
    val insights: MonthInsights? = null,
    val bundleInsights: BundleInsights? = null,
    val categorySpending: List<CategoryTotal> = emptyList(),
    val patternInsights: PatternInsights? = null,
    val gaps: List<BalanceGap> = emptyList(),
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val selectedTab: Int = 0
)

class InsightsViewModel(
    private val repository: TransactionRepository,
    private val simProfileDao: SimProfileDao,
    private val userBundleDao: UserBundleDao,
    initialTab: Int = 0
) : ViewModel() {

    private val feeUseCase          = FeeInsightsUseCase(repository)
    private val bundleUseCase       = BundleInsightsUseCase(repository)
    private val patternUseCase      = PatternInsightsUseCase(repository)
    private val consistencyUseCase  = ConsistencyCheckUseCase(repository)

    private val _uiState = MutableStateFlow(InsightsUiState(selectedTab = initialTab.coerceIn(0, 3)))
    val uiState: StateFlow<InsightsUiState> = _uiState.asStateFlow()

    private var allMonths:    List<String>     = emptyList()
    private var simProfiles:  List<SimProfile> = emptyList()
    private var extraBundles: List<BundleOffer> = emptyList()

    init {
        viewModelScope.launch {
            simProfiles  = simProfileDao.getAll().first()
            extraBundles = userBundleDao.getAllList().map { it.toBundleOffer() }
            val months   = repository.getAllMonthKeys()
            val current  = Formatters.currentMonthKey()
            allMonths    = if (months.contains(current)) months else (months + current).sorted()
            consistencyUseCase.observe(simProfiles)
                .onEach { gaps -> _uiState.value = _uiState.value.copy(gaps = gaps) }
                .launchIn(viewModelScope)
            loadMonth(current)
        }
    }

    private fun loadMonth(monthKey: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            val idx = allMonths.indexOf(monthKey)
            coroutineScope {
                val slotNetworks = simProfiles.associate { p ->
                    p.slot to if (p.label.contains("MTN", ignoreCase = true))
                        com.sentecheck.v2.domain.fee.SimNetwork.MTN
                    else
                        com.sentecheck.v2.domain.fee.SimNetwork.AIRTEL
                }
                val feeJob       = async { feeUseCase(monthKey, slotNetworks) }
                val bundleJob    = async { bundleUseCase(monthKey, simProfiles, extraBundles) }
                val categoryJob  = async { repository.spendingByCategoryForMonth(monthKey) }
                val patternJob   = async { patternUseCase(monthKey) }
                _uiState.value = _uiState.value.copy(
                    isLoading        = false,
                    currentMonthKey  = monthKey,
                    monthLabel       = Formatters.monthLabel(monthKey),
                    insights         = feeJob.await(),
                    bundleInsights   = bundleJob.await(),
                    categorySpending = categoryJob.await(),
                    patternInsights  = patternJob.await(),
                    canGoBack        = idx > 0,
                    canGoForward     = idx < allMonths.lastIndex
                )
            }
        }
    }

    fun selectTab(tab: Int) {
        _uiState.value = _uiState.value.copy(selectedTab = tab)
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
