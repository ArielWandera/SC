package com.sentecheck.v2.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.prefs.SecurePrefs
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.domain.model.MonthSummary
import com.sentecheck.v2.domain.model.RankedReceiver
import com.sentecheck.v2.domain.model.RankedSpender
import com.sentecheck.v2.domain.model.SimBalance
import com.sentecheck.v2.domain.usecase.ConsistencyCheckUseCase
import com.sentecheck.v2.domain.usecase.GetMonthSummaryUseCase
import com.sentecheck.v2.domain.usecase.GetRankedSpendersUseCase
import com.sentecheck.v2.ui.common.Formatters
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

enum class DashboardFilter { ALL, IN, OUT }

data class DashboardUiState(
    val isLoading: Boolean = true,
    val summary: MonthSummary? = null,
    val rankedSpenders: List<RankedSpender> = emptyList(),
    val topReceivers: List<RankedReceiver> = emptyList(),
    val simBalances: List<SimBalance> = emptyList(),
    val savingsBalance: Long? = null,
    val closingBalance: Long? = null,
    val closingSavingsBalance: Long? = null,
    val monthSavingsNet: Long? = null,
    val hasGaps: Boolean = false,
    val unknownCount: Int = 0,
    val filter: DashboardFilter = DashboardFilter.ALL,
    val currentMonthKey: String = "",
    val availableMonths: List<String> = emptyList(),
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false
)

class DashboardViewModel(
    private val repository: TransactionRepository,
    private val simProfileDao: SimProfileDao,
    private val securePrefs: SecurePrefs? = null
) : ViewModel() {

    private val getMonthSummary    = GetMonthSummaryUseCase(repository)
    private val getRankedSpenders  = GetRankedSpendersUseCase(repository)
    private val consistencyCheck   = ConsistencyCheckUseCase(repository)

    private val _uiState = MutableStateFlow(DashboardUiState())
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private var allMonths: List<String> = emptyList()

    init {
        loadInitial()

        // Reactive SIM balances — re-emit automatically whenever a transaction with a non-null
        // balance is inserted (e.g. live SMS arrives via SmsReceiver). Stays alive across
        // month swipes, unlike the one-shot loadSimBalances() in loadMonth().
        viewModelScope.launch {
            val profiles = simProfileDao.getAll().first()
            if (profiles.isNotEmpty()) {
                val flows = profiles.map { p ->
                    val isMtn    = p.label.contains("MTN",    ignoreCase = true)
                    val isAirtel = p.label.contains("Airtel", ignoreCase = true)
                    repository.getLatestBalanceForSlot(p.slot)
                        .map { bal ->
                            bal?.let {
                                SimBalance(
                                    simLabel         = p.label,
                                    balance          = it,
                                    advanceAvailable = if (isMtn)    securePrefs?.momoAdvanceAvailable?.takeIf { v -> v > 0 } else null,
                                    cardBalance      = if (isAirtel) securePrefs?.airtelCardBalance?.takeIf      { v -> v > 0 } else null
                                )
                            }
                        }
                }
                @Suppress("UNCHECKED_CAST")
                combine(flows) { arr -> arr.filterNotNull() }
                    .onEach { _uiState.value = _uiState.value.copy(simBalances = it) }
                    .launchIn(viewModelScope)
            }
        }

        // Reactive savings balance — same reason
        repository.getLatestSavingsBalance()
            .onEach { _uiState.value = _uiState.value.copy(savingsBalance = it) }
            .launchIn(viewModelScope)

        repository.getUnknownCount()
            .onEach { count -> _uiState.value = _uiState.value.copy(unknownCount = count) }
            .launchIn(viewModelScope)
    }

    private fun loadInitial() {
        viewModelScope.launch {
            val months = repository.getAllMonthKeys()
            val current = Formatters.currentMonthKey()
            allMonths = if (months.contains(current)) months else (months + current).sorted()
            val profiles = simProfileDao.getAll().first()
            val hasGaps = consistencyCheck.observe(profiles).first().isNotEmpty()
            _uiState.value = _uiState.value.copy(
                availableMonths = allMonths,
                currentMonthKey = current,
                hasGaps = hasGaps
            )
            loadMonth(current)
        }
    }

    private fun loadMonth(monthKey: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            coroutineScope {
                val isPastMonth = monthKey != Formatters.currentMonthKey()
                val summaryD               = async { getMonthSummary(monthKey) }
                val spendersD              = async { getRankedSpenders(monthKey) }
                val receiversD             = async { loadReceivers(monthKey) }
                val closingBalanceD        = if (isPastMonth) async { loadClosingBalance(monthKey) } else async { null }
                val closingSavingsBalanceD = if (isPastMonth) async { repository.getLastSavingsBalanceForMonth(monthKey) } else async { null }
                val savingsNetD            = async { loadMonthSavingsNet(monthKey) }
                val idx = allMonths.indexOf(monthKey)
                _uiState.value = _uiState.value.copy(
                    isLoading              = false,
                    summary                = summaryD.await(),
                    rankedSpenders         = spendersD.await(),
                    topReceivers           = receiversD.await(),
                    // simBalances and savingsBalance are kept out of loadMonth() — they are
                    // observed reactively in init{} and persist across month swipes.
                    closingBalance         = closingBalanceD.await(),
                    closingSavingsBalance  = closingSavingsBalanceD.await(),
                    monthSavingsNet        = savingsNetD.await(),
                    currentMonthKey        = monthKey,
                    canGoBack              = idx > 0,
                    canGoForward           = idx < allMonths.lastIndex
                )
            }
        }
    }

    private suspend fun loadClosingBalance(monthKey: String): Long? {
        val profiles = simProfileDao.getAll().first()
        val balances = profiles.mapNotNull { repository.getLastBalanceForMonthAndSlot(monthKey, it.slot) }
        return if (balances.isEmpty()) null else balances.sum()
    }

    private suspend fun loadMonthSavingsNet(monthKey: String): Long? {
        val deposited  = repository.sumByTypeForMonth(monthKey, "SAVINGS_DEPOSIT")
        val withdrawn  = repository.sumByTypeForMonth(monthKey, "SAVINGS_WITHDRAWAL")
        val net = deposited - withdrawn
        return if (net == 0L) null else net
    }

    private suspend fun loadReceivers(monthKey: String): List<RankedReceiver> {
        val people = repository.topReceiversForMonth(monthKey).map { pt ->
            RankedReceiver(personId = pt.personId, name = pt.personName, amount = pt.total)
        }
        val merchants = repository.topMerchantsReceivedForMonth(monthKey).map { mt ->
            RankedReceiver(personId = null, name = mt.displayName, amount = mt.total, merchantId = mt.merchantId)
        }
        val savingsDeposit    = repository.sumByTypeForMonth(monthKey, "SAVINGS_DEPOSIT")
        val savingsWithdrawal = repository.sumByTypeForMonth(monthKey, "SAVINGS_WITHDRAWAL")
        val savingsNet        = savingsWithdrawal - savingsDeposit  // positive = net returned from savings
        val savingsEntry = if (savingsNet > 0)
            listOf(RankedReceiver(personId = null, name = "MoKash Savings", amount = savingsNet, aggregateType = "SAVINGS_WITHDRAWAL"))
        else emptyList()
        return (people + merchants + savingsEntry).sortedByDescending { it.amount }.take(5)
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
