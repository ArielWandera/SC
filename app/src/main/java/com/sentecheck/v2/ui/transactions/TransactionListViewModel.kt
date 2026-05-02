package com.sentecheck.v2.ui.transactions

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import androidx.paging.map
import com.sentecheck.v2.data.db.dao.SimProfileDao
import com.sentecheck.v2.data.db.dao.TransactionWithName
import com.sentecheck.v2.data.db.entity.Merchant
import com.sentecheck.v2.data.repository.TransactionRepository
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
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class TransactionListUiState(
    val searchQuery: String = "",
    val selectedMonthKey: String? = null,
    val direction: String? = null           // "IN", "OUT", or null = all
)

data class ClassifySheetData(
    val txnId: Long,
    val isNewMerchant: Boolean,             // true = UNKNOWN with no merchant (case 1)
    val rawBodyHint: String?,               // first 120 chars of rawBody
    val initialDisplayName: String,
    val initialCategory: String,
    val initialType: String,                // starting value for the type picker (case 1 only)
    val merchantId: Long?,
    val prevType: String                    // original transaction type for undo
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
    private val initialDirection: String? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        TransactionListUiState(selectedMonthKey = initialMonthKey, direction = initialDirection)
    )
    val uiState: StateFlow<TransactionListUiState> = _uiState.asStateFlow()

    private val searchQuery  = MutableStateFlow("")
    private val monthFilter  = MutableStateFlow(initialMonthKey)
    private val dirFilter    = MutableStateFlow(initialDirection)

    private val simLabels: StateFlow<Map<Int, String>> = simProfileDao.getAll()
        .map { profiles -> profiles.associate { it.slot to it.label } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    val transactions: Flow<PagingData<TransactionUiModel>> =
        combine(
            searchQuery.debounce(300).distinctUntilChanged(),
            monthFilter,
            dirFilter,
            simLabels
        ) { query, month, dir, labels -> QueryParams(query, month, dir, labels) }
        .flatMapLatest { p ->
            when {
                p.query.isNotBlank() ->
                    repository.search(p.query)
                p.month != null && p.dir != null ->
                    repository.getByMonthAndDirectionPaged(p.month, p.dir)
                p.month != null ->
                    repository.getByMonthPaged(p.month)
                else ->
                    repository.getTransactionsPaged()
            }.map { pagingData -> pagingData.map { it.toUiModel(p.labels) } }
        }
        .cachedIn(viewModelScope)

    val unknownCount: Flow<Int> = repository.getUnknownCount()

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

    fun dismissClassifySheet() {
        _classifyState.value = null
    }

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
                txnId               = sheet.txnId,
                message             = "Labelled as $displayName",
                prevType            = sheet.prevType,
                prevMerchantId      = sheet.merchantId,
                newMerchantId       = result.newMerchantId,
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
                txnId               = undo.txnId,
                prevType            = undo.prevType,
                prevMerchantId      = undo.prevMerchantId,
                newMerchantId       = undo.newMerchantId,
                prevMerchantSnapshot = undo.prevMerchantSnapshot
            )
        }
    }

    // --- Search / filter ---

    fun setSearchQuery(query: String) {
        searchQuery.value = query
        _uiState.value = _uiState.value.copy(searchQuery = query)
    }

    fun clearSearch() = setSearchQuery("")

    override fun onCleared() {
        super.onCleared()
        _uiState.value = TransactionListUiState()
    }
}

private data class QueryParams(
    val query: String,
    val month: String?,
    val dir: String?,
    val labels: Map<Int, String>
)

internal fun TransactionWithName.toUiModel(simLabels: Map<Int, String>) = TransactionUiModel(
    id                 = transaction.id,
    amount             = Formatters.formatAmount(transaction.amount),
    amountPositive     = transaction.type in listOf("RECEIVED", "LOAN_RECEIVED"),
    counterparty       = merchantDisplayName
        ?: personName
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
    contextNote        = buildContextNote(transaction.type, transaction.rawBody)
)

private fun extractPersonNameFromBody(type: String, rawBody: String?): String? {
    if (rawBody == null) return null
    return when (type) {
        "SENT" -> {
            // MTN: "sent UGX X to 256XXXXXXXXX, FIRST,LAST."
            Regex("""sent\s+UGX[\s\d,]+to\s+\d+[,\s]+([A-Z][A-Z,\s]{2,})""", RegexOption.IGNORE_CASE)
                .find(rawBody)?.groupValues?.getOrNull(1)
                ?.replace(",", " ")?.trim()?.takeIf { it.length > 2 }
            // Airtel: "SENT UGX X to FIRST LAST on 256..."
            ?: Regex("""\bto\s+([A-Z][A-Za-z ]{2,}?)\s+on\s+\d""")
                .find(rawBody)?.groupValues?.getOrNull(1)?.trim()
        }
        "RECEIVED" -> {
            // MTN cross-network: "Reason: FIRST LAST , 0750..."
            Regex("""[Rr]eason:\s*([A-Za-z ]{3,}?)\s*,\s*\d""")
                .find(rawBody)?.groupValues?.getOrNull(1)?.trim()
        }
        else -> null
    }
}

private fun buildContextNote(type: String, rawBody: String?): String? {
    if (rawBody == null) return null
    return when (type) {
        "WITHDRAWAL" ->
            Regex("""Agent\s*ID:\s*(\d+)""", RegexOption.IGNORE_CASE)
                .find(rawBody)?.let { "Agent: ${it.groupValues[1]}" }
        "RECEIVED" ->
            Regex("""[Rr]eason:\s*([A-Za-z ]+?)\s*,\s*\d""")
                .find(rawBody)?.let { "Reason: ${it.groupValues[1].trim()}" }
        "DATA_BUNDLE", "VOICE_BUNDLE" ->
            Regex("""gifted\s+(\d+)""", RegexOption.IGNORE_CASE)
                .find(rawBody)?.let { "For: ${it.groupValues[1]}" }
                ?: Regex("""for\s+(256\d{9}|\d{10})""", RegexOption.IGNORE_CASE)
                    .find(rawBody)?.let { "For: ${it.groupValues[1]}" }
        else -> null
    }
}

private fun fallbackLabel(type: String) = when (type) {
    "WITHDRAWAL"        -> "Cash Withdrawal"
    "AIRTIME"           -> "Airtime"
    "DATA_BUNDLE"       -> "Data Bundle"
    "VOICE_BUNDLE"      -> "Voice Bundle"
    "LOAN_RECEIVED"     -> "Loan"
    "LOAN_REPAYMENT"    -> "Loan Repayment"
    "RECEIVED"          -> "Received"
    "SENT"              -> "Sent"
    "MERCHANT_PAYMENT"  -> "Merchant Payment"
    "INTERNAL_TRANSFER" -> "SIM Transfer"
    else                -> "Transaction"
}
