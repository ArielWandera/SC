package com.sentecheck.v2.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.sentecheck.v2.data.db.dao.CategoryDao
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.db.dao.TransactionWithName
import com.sentecheck.v2.data.db.entity.Category
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.db.entity.TransactionCategory
import com.sentecheck.v2.data.repository.FilterParams
import com.sentecheck.v2.data.repository.SortOrder
import com.sentecheck.v2.data.repository.TransactionRepository
import com.sentecheck.v2.data.bundle.BundleCatalog
import com.sentecheck.v2.data.bundle.BundleOffer
import com.sentecheck.v2.data.bundle.BundleType
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionListUiState(
    val searchQuery: String = "",
    val selectedMonthKey: String? = null,
    val direction: String? = null,
    val type: String? = null,
    val categories: Set<String> = emptySet(),
    val sortOrder: SortOrder = SortOrder.NEWEST,
    val internalTransfersOnly: Boolean = false,
    val simSlot: Int? = null
) {
    val activeFilterCount: Int get() = listOfNotNull(
        direction,
        type,
        if (categories.isNotEmpty()) "" else null,
        if (sortOrder != SortOrder.NEWEST) "" else null,
        if (internalTransfersOnly) "" else null,
        if (simSlot != null) "" else null
    ).size
}

data class ClassifySheetData(
    val txnId: Long,
    val isNewMerchant: Boolean,
    val rawBodyHint: String?,
    val initialDisplayName: String,
    val initialCategory: String,
    val initialType: String,
    val merchantId: Long?,
    val prevType: String
)

data class UndoData(
    val txnId: Long,
    val message: String,
    val prevType: String,
    val prevMerchantId: Long?,
    val newMerchantId: Long?,
    val prevMerchantSnapshot: Merchant?
)

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class TransactionListViewModel(
    private val repository: TransactionRepository,
    private val simProfileDao: SimProfileDao,
    private val initialMonthKey: String? = null,
    private val initialDirection: String? = null,
    private val initialType: String? = null,
    private val categoryDao: CategoryDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TransactionListUiState(
            selectedMonthKey = initialMonthKey,
            direction = initialDirection,
            type = initialType
        )
    )
    val uiState: StateFlow<TransactionListUiState> = _uiState.asStateFlow()

    private val searchQuery = MutableStateFlow("")
    private val filterState = _uiState

    val simLabels: StateFlow<Map<Int, String>> = simProfileDao.getAll()
        .map { profiles -> profiles.associate { it.slot to it.label } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val transactions: Flow<PagingData<TransactionUiModel>> =
        combine(
            searchQuery.debounce(300).distinctUntilChanged(),
            filterState,
            simLabels
        ) { query, state, labels -> Triple(query, state, labels) }
        .flatMapLatest { (query, state, labels) ->
            val params = FilterParams(
                query                 = query,
                monthKey              = state.selectedMonthKey,
                direction             = state.direction,
                type                  = state.type,
                categories            = state.categories,
                sortOrder             = state.sortOrder,
                internalTransfersOnly = state.internalTransfersOnly,
                simSlot               = state.simSlot
            )
            repository.getFilteredPaged(params)
                .map { pagingData -> pagingData.map { it.toUiModel(labels) } }
        }
        .cachedIn(viewModelScope)

    val unknownCount: Flow<Int> = repository.getUnknownCount()

    // --- Per-transaction category state ---

    private val _selectedTxnId = MutableStateFlow<Long?>(null)
    private val _txnCategories = MutableStateFlow<List<Category>>(emptyList())
    private val _allCategories = MutableStateFlow<List<Category>>(emptyList())
    private val _showTxnCategoryPicker = MutableStateFlow(false)
    val txnCategories: StateFlow<List<Category>> = _txnCategories.asStateFlow()
    val allCategories: StateFlow<List<Category>> = _allCategories.asStateFlow()
    val showTxnCategoryPicker: StateFlow<Boolean> = _showTxnCategoryPicker.asStateFlow()

    init {
        viewModelScope.launch { _allCategories.value = categoryDao.getAllList() }
        _selectedTxnId
            .filterNotNull()
            .flatMapLatest { id -> categoryDao.getCategoriesForTransaction(id) }
            .onEach { _txnCategories.value = it }
            .launchIn(viewModelScope)
    }

    fun setSelectedTransaction(txnId: Long?) {
        _selectedTxnId.value = txnId
        if (txnId == null) {
            _txnCategories.value = emptyList()
            _showTxnCategoryPicker.value = false
        }
    }

    fun addCategoryToTransaction(catId: Long) {
        val txnId = _selectedTxnId.value ?: return
        viewModelScope.launch { categoryDao.addCategoryToTransaction(TransactionCategory(txnId, catId)) }
    }

    fun removeCategoryFromTransaction(catId: Long) {
        val txnId = _selectedTxnId.value ?: return
        viewModelScope.launch { categoryDao.removeCategoryFromTransaction(txnId, catId) }
    }

    fun openTxnCategoryPicker() { _showTxnCategoryPicker.value = true }
    fun closeTxnCategoryPicker() { _showTxnCategoryPicker.value = false }

    // --- Classify sheet ---

    private val _classifyState = MutableStateFlow<ClassifySheetData?>(null)
    val classifyState: StateFlow<ClassifySheetData?> = _classifyState.asStateFlow()

    fun openClassifySheet(txn: TransactionUiModel) {
        viewModelScope.launch {
            val merchant = txn.merchantId?.let { repository.getMerchantById(it) }
            _classifyState.value = ClassifySheetData(
                txnId              = txn.id,
                isNewMerchant      = txn.merchantId == null,
                rawBodyHint        = txn.rawBody?.take(120)?.let { s ->
                    if (txn.rawBody.length > 120) "$s…" else s
                },
                initialDisplayName = merchant?.displayName ?: "",
                initialCategory    = merchant?.category ?: "OTHER",
                initialType        = "MERCHANT_PAYMENT",
                merchantId         = txn.merchantId,
                prevType           = txn.rawType
            )
        }
    }

    fun dismissClassifySheet() { _classifyState.value = null }

    // --- Undo ---

    private val _undoChannel = Channel<UndoData>(Channel.BUFFERED)
    val undoEvents: Flow<UndoData> = _undoChannel.receiveAsFlow()
    private var pendingUndo: UndoData? = null

    fun saveClassify(displayName: String, category: String, type: String) {
        val sheet = _classifyState.value ?: return
        _classifyState.value = null
        viewModelScope.launch {
            val result = repository.classifyTransaction(
                txnId              = sheet.txnId,
                displayName        = displayName,
                category           = category,
                newType            = type,
                existingMerchantId = sheet.merchantId
            )
            val undo = UndoData(
                txnId                = sheet.txnId,
                message              = "Labelled as $displayName",
                prevType             = sheet.prevType,
                prevMerchantId       = sheet.merchantId,
                newMerchantId        = result.newMerchantId,
                prevMerchantSnapshot = result.prevMerchantSnapshot
            )
            pendingUndo = undo
            _undoChannel.send(undo)
        }
    }

    fun undoClassify() {
        val undo = pendingUndo ?: return
        pendingUndo = null
        viewModelScope.launch {
            repository.undoClassify(
                txnId                = undo.txnId,
                prevType             = undo.prevType,
                prevMerchantId       = undo.prevMerchantId,
                newMerchantId        = undo.newMerchantId,
                prevMerchantSnapshot = undo.prevMerchantSnapshot
            )
        }
    }

    // --- Filter actions ---

    fun setSearchQuery(q: String) {
        searchQuery.value = q
        _uiState.value = _uiState.value.copy(searchQuery = q)
    }

    fun clearSearch() = setSearchQuery("")

    fun setDirection(dir: String?) {
        _uiState.value = _uiState.value.copy(direction = dir, type = null)
    }

    fun setType(type: String?) {
        _uiState.value = _uiState.value.copy(type = type, direction = null)
    }

    fun toggleCategory(cat: String) {
        val current = _uiState.value.categories
        _uiState.value = _uiState.value.copy(
            categories = if (cat in current) current - cat else current + cat
        )
    }

    fun setSortOrder(sort: SortOrder) {
        _uiState.value = _uiState.value.copy(sortOrder = sort)
    }

    fun setInternalTransfersOnly(v: Boolean) {
        _uiState.value = _uiState.value.copy(
            internalTransfersOnly = v,
            direction  = null,
            type       = null
        )
    }

    fun setSimSlot(slot: Int?) {
        _uiState.value = _uiState.value.copy(simSlot = slot)
    }

    fun clearFilters() {
        _uiState.value = _uiState.value.copy(
            direction             = null,
            type                  = null,
            categories            = emptySet(),
            sortOrder             = SortOrder.NEWEST,
            internalTransfersOnly = false,
            simSlot               = null
        )
    }

    override fun onCleared() {
        super.onCleared()
        _uiState.value = TransactionListUiState()
    }
}

private data class QueryParams(
    val query: String,
    val month: String?,
    val dir: String?,
    val type: String?,
    val labels: Map<Int, String>
)

// Types linked to "Me" person for grouping — must not surface "Me" as the counterparty display name.
private val SELF_LINKED_TYPES = setOf(
    "WITHDRAWAL", "INTERNAL_TRANSFER", "SAVINGS_DEPOSIT", "SAVINGS_WITHDRAWAL"
)

internal fun TransactionWithName.toUiModel(simLabels: Map<Int, String>) = TransactionUiModel(
    id                 = transaction.id,
    amount             = Formatters.formatAmount(transaction.amount),
    rawAmount          = transaction.amount,
    amountPositive     = transaction.type in listOf("RECEIVED", "LOAN_RECEIVED", "SAVINGS_WITHDRAWAL"),
    counterparty       = merchantDisplayName
        ?: (personName?.takeIf { transaction.type !in SELF_LINKED_TYPES })
        ?: bundleCounterparty(transaction.type, transaction.amount, simLabels[transaction.simSlot], transaction.rawBody)
        ?: extractPersonNameFromBody(transaction.type, transaction.rawBody)
        ?: fallbackLabel(transaction.type),
    dateLabel          = Formatters.formatDate(transaction.timestamp),
    typeLabel          = transaction.type.lowercase().replace('_', ' ')
                             .replaceFirstChar { it.uppercase() },
    rawType            = transaction.type,
    simSlot            = transaction.simSlot,
    simLabel           = simLabels[transaction.simSlot],
    isInternalTransfer = transaction.isInternalTransfer,
    category           = merchantCategory?.takeIf { it != "OTHER" },
    merchantCategory   = merchantCategory,
    merchantId         = transaction.merchantId,
    personId           = transaction.personId,
    rawBody            = transaction.rawBody,
    feeAndTax          = transaction.feeAndTax,
    note               = transaction.note,
    contextNote        = buildContextNote(transaction.type, transaction.rawBody, transaction.amount, simLabels[transaction.simSlot]),
    isPendingAmount    = transaction.amount == 0L && transaction.type in listOf("DATA_BUNDLE", "VOICE_BUNDLE"),
    toSimLabel         = if (transaction.isInternalTransfer) simLabels[1 - transaction.simSlot] else null
)

private val RX_MTN_SENT_NAME_NEW     = Regex("""sent\s+UGX[\s\d,]+to\s+([A-Z][A-Z ]{2,}?),\s+\d""", RegexOption.IGNORE_CASE)
private val RX_MTN_SENT_NAME_OLD     = Regex("""sent\s+UGX[\s\d,]+to\s+\d+[,\s]+([A-Z][A-Z,\s]{2,})""", RegexOption.IGNORE_CASE)
private val RX_AIRTEL_SENT_NAME      = Regex("""\bto\s+([A-Z][A-Za-z ]{2,}?)\s+on\s+\d""")
private val RX_MTN_RECEIVED_NAME     = Regex("""received\s+UGX[\s\d,]+from\s+([A-Z][A-Z ]{2,}?),\s+\d""", RegexOption.IGNORE_CASE)
private val RX_RECEIVED_NAME         = Regex("""[Rr]eason:\s*([A-Za-z ]{3,}?)\s*,\s*\d""")
private val RX_AGENT_ID              = Regex("""Agent\s*ID:\s*(\d+)""", RegexOption.IGNORE_CASE)
private val RX_CROSS_NETWORK_SRC     = Regex("""from\s+(Airtel\s+Money|MTN\s+Mobile\s+Money[^.]*)\s+on""", RegexOption.IGNORE_CASE)
private val RX_GIFTED                = Regex("""gifted\s+(\d+)""", RegexOption.IGNORE_CASE)
private val RX_BUNDLE_FOR            = Regex("""for\s+(256\d{9}|\d{10})""", RegexOption.IGNORE_CASE)
private val RX_SENT_PHONE_MTN_NEW    = Regex("""sent\s+UGX[\s\d,]+to\s+[A-Z][A-Z ]+,\s+(\d{9,12})\s+on""", RegexOption.IGNORE_CASE)
private val RX_SENT_PHONE_MTN        = Regex("""sent\s+UGX[\s\d,.]+to\s+(\d{9,12}),""", RegexOption.IGNORE_CASE)
private val RX_SENT_PHONE_AIRTEL     = Regex("""\bon\s+(\d{9,12})[.\s]""", RegexOption.IGNORE_CASE)
private val RX_CASH_DEPOSIT_SRC      = Regex("""CASH\s+DEPOSIT\s+of\s+UGX[\s\d,]+from\s+(.+?)\.""", RegexOption.IGNORE_CASE)
private val RX_MERCHANT_MESSAGE      = Regex("""[Mm]essage:\s*(.+?)(?:\.|New balance|$)""", RegexOption.IGNORE_CASE)
private val RX_REASON                = Regex("""[Rr]eason:\s*(.+?)(?:\.|New balance|ID\s*:|$)""", RegexOption.IGNORE_CASE)
private val RX_AIRTEL_GIFT_DETAIL    = Regex("""gifted\s+(\d+)\s+(.+?)\s+and charged""", RegexOption.IGNORE_CASE)
private val RX_AIRTEL_SUBSCRIBE_NAME = Regex("""subscribed to\s+(.+?)\s+and charged""", RegexOption.IGNORE_CASE)
private val RX_BUNDLE_SIZE_GB        = Regex("""(\d+(?:\.\d+)?)\s*GB""", RegexOption.IGNORE_CASE)
private val RX_BUNDLE_SIZE_MB        = Regex("""(\d+(?:\.\d+)?)\s*MB""", RegexOption.IGNORE_CASE)
private val RX_BUNDLE_MINUTES        = Regex("""(\d+)\s*min(?:utes?)?""", RegexOption.IGNORE_CASE)
private val RX_BUNDLE_VALIDITY       = Regex("""(?:valid(?:\s+for)?|in|expires?\s+in)\s+(\d+)\s*days?""", RegexOption.IGNORE_CASE)

private fun extractPersonNameFromBody(type: String, rawBody: String?): String? {
    if (rawBody == null) return null
    return when (type) {
        "SENT" ->
            RX_MTN_SENT_NAME_NEW.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
            ?: RX_MTN_SENT_NAME_OLD.find(rawBody)?.groupValues?.getOrNull(1)
                ?.replace(",", " ")?.trim()?.takeIf { it.length > 2 }
            ?: RX_AIRTEL_SENT_NAME.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
        "RECEIVED" ->
            RX_MTN_RECEIVED_NAME.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
            ?: RX_RECEIVED_NAME.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
        else -> null
    }
}

private fun buildContextNote(type: String, rawBody: String?, amount: Long = 0L, simLabel: String? = null): String? {
    if (rawBody == null) return null
    return when (type) {
        "WITHDRAWAL" ->
            RX_AGENT_ID.find(rawBody)?.let { "Agent: ${it.groupValues[1]}" }
        "MERCHANT_PAYMENT" ->
            RX_MERCHANT_MESSAGE.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { it.isNotEmpty() }
        "SENT" -> {
            val reason = RX_REASON.find(rawBody)
                ?.groupValues?.getOrNull(1)?.trim()
                ?.takeIf { r -> r.isNotEmpty() && !r.contains(Regex(""",\s*\d{7,}""")) }
            val phone = (RX_SENT_PHONE_MTN_NEW.find(rawBody)
                ?: RX_SENT_PHONE_MTN.find(rawBody)
                ?: RX_SENT_PHONE_AIRTEL.find(rawBody))
                ?.groupValues?.getOrNull(1)?.takeIf { it.isNotEmpty() }
                ?.let { normalizePhoneShort(it) }
            listOfNotNull(reason, phone).joinToString(" · ").takeIf { it.isNotEmpty() }
        }
        "RECEIVED" ->
            if (rawBody.contains("CASH DEPOSIT", ignoreCase = true)) {
                RX_CASH_DEPOSIT_SRC.find(rawBody)?.let { m ->
                    "from ${abbreviateCarrier(m.groupValues[1].trim())}"
                }
            } else {
                RX_CROSS_NETWORK_SRC.find(rawBody)?.let { "via ${it.groupValues[1].trim()}" }
                    ?: RX_REASON.find(rawBody)?.groupValues?.getOrNull(1)?.trim()
                        ?.takeIf { r -> r.isNotEmpty() && !r.contains(Regex(""",\s*\d{7,}""")) }
            }
        "DATA_BUNDLE", "VOICE_BUNDLE", "COMBO_BUNDLE" ->
            // Secondary info only — counterparty already has the catalog name.
            RX_AIRTEL_GIFT_DETAIL.find(rawBody)?.let { m ->
                "For: ${m.groupValues[1]} — ${m.groupValues[2]}"
            }
            ?: RX_AIRTEL_SUBSCRIBE_NAME.find(rawBody)?.let { "Bundle: ${it.groupValues[1]}" }
            ?: RX_BUNDLE_FOR.find(rawBody)?.let { "For: ${it.groupValues[1]}" }
            ?: RX_GIFTED.find(rawBody)?.let { "For: ${it.groupValues[1]}" }
        "LOAN_RECEIVED" -> "Loan received"
        else -> null
    }
}

private fun buildBundleDescription(rawBody: String): String? {
    val sizeMb = RX_BUNDLE_SIZE_GB.find(rawBody)?.groupValues?.get(1)
        ?.toDoubleOrNull()?.let { (it * 1000).toInt() }
        ?: RX_BUNDLE_SIZE_MB.find(rawBody)?.groupValues?.get(1)?.toDoubleOrNull()?.toInt()
    val minutes = RX_BUNDLE_MINUTES.find(rawBody)?.groupValues?.get(1)?.toIntOrNull()
    val days = RX_BUNDLE_VALIDITY.find(rawBody)?.groupValues?.get(1)?.toIntOrNull()

    val sizeLabel = when {
        sizeMb == null -> null
        sizeMb >= 1000 -> "${sizeMb / 1000}GB"
        else -> "${sizeMb}MB"
    }
    val minLabel = minutes?.let { "$it min" }
    val dayLabel = days?.let { "$it day${if (it == 1) "" else "s"}" }

    val parts = listOfNotNull(sizeLabel, minLabel, dayLabel)
    return if (parts.isEmpty()) null else parts.joinToString(" · ")
}

// Returns e.g. "GagaNite · 2GB · 1 day" for bundle transactions, null for non-bundles.
private fun bundleCounterparty(type: String, amount: Long, simLabel: String?, rawBody: String?): String? {
    if (type !in setOf("DATA_BUNDLE", "VOICE_BUNDLE", "COMBO_BUNDLE")) return null
    val network = if (simLabel?.contains("MTN", ignoreCase = true) == true) "MTN" else "AIRTEL"
    val bundleTypeName = type.removeSuffix("_BUNDLE")
    val catalogEntry = BundleCatalog.all.firstOrNull { offer ->
        offer.network == network && offer.type.name == bundleTypeName && offer.price == amount
    }
    val desc = rawBody?.let { buildBundleDescription(it) }
    return when {
        catalogEntry != null && desc != null -> "${catalogEntry.series} · $desc"
        catalogEntry != null                 -> catalogEntry.series
        desc != null                         -> desc
        else                                 -> null
    }
}

private fun abbreviateCarrier(name: String) = when {
    name.contains("MTN", ignoreCase = true) -> "MTN"
    name.contains("Airtel", ignoreCase = true) -> "Airtel"
    else -> name.take(30)
}

private fun normalizePhoneShort(digits: String): String {
    val d = digits.filter { it.isDigit() }
    return when {
        d.startsWith("256") && d.length == 12 -> "+$d"
        d.startsWith("0") && d.length == 10   -> "+256${d.drop(1)}"
        d.length == 9                          -> "+256$d"
        else -> digits
    }
}

internal fun fallbackLabel(type: String) = when (type) {
    "WITHDRAWAL"         -> "Cash Withdrawal"
    "AIRTIME"            -> "Airtime"
    "DATA_BUNDLE"        -> "Data Bundle"
    "VOICE_BUNDLE"       -> "Voice Bundle"
    "LOAN_RECEIVED"      -> "Loan"
    "LOAN_REPAYMENT"     -> "Loan Repayment"
    "RECEIVED"           -> "Received"
    "SENT"               -> "Sent"
    "MERCHANT_PAYMENT"   -> "Merchant Payment"
    "INTERNAL_TRANSFER"  -> "SIM Transfer"
    "SAVINGS_DEPOSIT"    -> "MoKash Savings"
    "SAVINGS_WITHDRAWAL" -> "From Savings"
    else                 -> "Transaction"
}
