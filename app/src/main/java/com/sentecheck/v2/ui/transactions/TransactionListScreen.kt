package com.sentecheck.v2.ui.transactions

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import com.sentecheck.v2.ui.theme.CategoryBetting
import com.sentecheck.v2.ui.theme.CategoryBusiness
import com.sentecheck.v2.ui.theme.CategoryEntertainment
import com.sentecheck.v2.ui.theme.CategoryFood
import com.sentecheck.v2.ui.theme.CategoryOther
import com.sentecheck.v2.ui.theme.CategoryShopping
import com.sentecheck.v2.ui.theme.CategoryTransport
import com.sentecheck.v2.ui.theme.CategoryUtilities
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen

private val CLASSIFIABLE_TYPES = setOf(
    "UNKNOWN", "MERCHANT_PAYMENT", "SENT", "AIRTIME",
    "DATA_BUNDLE", "VOICE_BUNDLE", "WITHDRAWAL", "LOAN_REPAYMENT"
)

private val CLASSIFY_TYPE_OPTIONS = listOf(
    "MERCHANT_PAYMENT" to "Merchant payment",
    "AIRTIME"          to "Airtime",
    "DATA_BUNDLE"      to "Data bundle",
    "VOICE_BUNDLE"     to "Voice bundle",
    "WITHDRAWAL"       to "Cash withdrawal"
)

private val CATEGORIES = listOf(
    "BETTING"       to "Betting",
    "FOOD"          to "Food",
    "TRANSPORT"     to "Transport",
    "UTILITIES"     to "Utilities",
    "SHOPPING"      to "Shopping",
    "ENTERTAINMENT" to "Entertainment",
    "BUSINESS"      to "Business",
    "OTHER"         to "Other"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TransactionListScreen(
    navController: NavController,
    vm: TransactionListViewModel
) {
    val state          by vm.uiState.collectAsStateWithLifecycle()
    val unknownCount   by vm.unknownCount.collectAsStateWithLifecycle(initialValue = 0)
    val classifyState  by vm.classifyState.collectAsStateWithLifecycle()
    val transactions   = vm.transactions.collectAsLazyPagingItems()

    var searchVisible  by remember { mutableStateOf(false) }
    var selectedTxn    by remember { mutableStateOf<TransactionUiModel?>(null) }
    val snackbarHost   = remember { SnackbarHostState() }
    val detailSheet    = rememberModalBottomSheetState()
    val classifySheet  = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    // Undo snackbar
    LaunchedEffect(Unit) {
        vm.undoEvents.collect { undo ->
            val result = snackbarHost.showSnackbar(
                message     = undo.message,
                actionLabel = "Undo",
                duration    = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) vm.undoClassify()
        }
    }

    // Detail sheet
    if (selectedTxn != null) {
        ModalBottomSheet(onDismissRequest = { selectedTxn = null }, sheetState = detailSheet) {
            TransactionDetailSheet(
                txn          = selectedTxn!!,
                onDismiss    = { selectedTxn = null },
                onClassify   = { txn ->
                    selectedTxn = null
                    vm.openClassifySheet(txn)
                },
                onViewMerchant = { merchantId ->
                    selectedTxn = null
                    navController.navigate(Screen.MerchantDetail.route(merchantId))
                },
                onViewPerson = { /* TODO: person detail screen */ }
            )
        }
    }

    // Classify sheet
    if (classifyState != null) {
        ModalBottomSheet(onDismissRequest = { vm.dismissClassifySheet() }, sheetState = classifySheet) {
            ClassifySheet(
                data      = classifyState!!,
                onSave    = { displayName, category, type -> vm.saveClassify(displayName, category, type) },
                onDismiss = { vm.dismissClassifySheet() }
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (state.selectedMonthKey != null) {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (state.direction) {
                            "IN"  -> "Money In"
                            "OUT" -> "Money Out"
                            else  -> "Transactions"
                        },
                        style      = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (state.selectedMonthKey != null) {
                        Text(
                            text  = formatMonthKey(state.selectedMonthKey!!),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                BadgedBox(badge = {
                    if (unknownCount > 0) Badge { Text("$unknownCount") }
                }) {
                    IconButton(onClick = { searchVisible = !searchVisible }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search")
                    }
                }
            }

            if (searchVisible) {
                OutlinedTextField(
                    value         = state.searchQuery,
                    onValueChange = { vm.setSearchQuery(it) },
                    modifier      = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    placeholder   = { Text("Search transactions…") },
                    leadingIcon   = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon  = {
                        if (state.searchQuery.isNotEmpty()) {
                            IconButton(onClick = { vm.clearSearch() }) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine    = true,
                    shape         = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(8.dp))
            }

            if (unknownCount > 0 && state.searchQuery.isEmpty()) {
                UnknownBanner(count = unknownCount)
            }

            TransactionPagingList(
                transactions        = transactions,
                onTransactionClick  = { selectedTxn = it }
            )
        }

        SnackbarHost(
            hostState = snackbarHost,
            modifier  = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 80.dp)   // clear the bottom nav bar
        )
    }
}

@Composable
private fun UnknownBanner(count: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.errorContainer)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Text(
            text  = "$count transaction${if (count > 1) "s" else ""} need labelling",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer
        )
    }
}

@Composable
private fun TransactionPagingList(
    transactions: LazyPagingItems<TransactionUiModel>,
    onTransactionClick: (TransactionUiModel) -> Unit
) {
    when {
        transactions.loadState.refresh is LoadState.Loading -> TransactionListSkeleton()
        transactions.itemCount == 0 &&
                transactions.loadState.refresh is LoadState.NotLoading -> EmptyTransactions()
        else -> {
            LazyColumn(
                contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(count = transactions.itemCount) { index ->
                    transactions[index]?.let { txn ->
                        TransactionRow(txn, onClick = { onTransactionClick(txn) })
                    }
                }
            }
        }
    }
}

@Composable
fun TransactionRow(txn: TransactionUiModel, onClick: () -> Unit = {}) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Row(
            modifier          = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text       = txn.counterparty,
                style      = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                modifier   = Modifier.weight(1f),
                maxLines   = 1,
                overflow   = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text       = if (txn.amountPositive) txn.amount else "− ${txn.amount}",
                style      = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.SemiBold,
                color      = if (txn.amountPositive) MaterialTheme.colorScheme.primary
                             else MaterialTheme.colorScheme.error
            )
        }
        Spacer(Modifier.height(2.dp))
        Row(
            modifier          = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text     = txn.dateLabel,
                style    = MaterialTheme.typography.bodySmall,
                color    = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (txn.isInternalTransfer) {
                Spacer(Modifier.width(4.dp))
                Text(
                    text  = "SIM transfer",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            txn.category?.let { cat ->
                Spacer(Modifier.width(4.dp))
                CategoryPill(cat)
            }
            if (txn.rawType == "UNKNOWN") {
                Spacer(Modifier.width(4.dp))
                UnknownBadge()
            }
        }
        txn.contextNote?.let { note ->
            Spacer(Modifier.height(2.dp))
            Text(
                text     = note,
                style    = MaterialTheme.typography.bodySmall,
                color    = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun UnknownBadge() {
    Box(
        modifier = Modifier
            .size(16.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.error.copy(alpha = 0.15f)),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text  = "?",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun CategoryPill(category: String) {
    val color = when (category) {
        "BETTING"       -> CategoryBetting
        "FOOD"          -> CategoryFood
        "TRANSPORT"     -> CategoryTransport
        "UTILITIES"     -> CategoryUtilities
        "SHOPPING"      -> CategoryShopping
        "ENTERTAINMENT" -> CategoryEntertainment
        "BUSINESS"      -> CategoryBusiness
        else            -> CategoryOther
    }
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(4.dp))
            .background(color.copy(alpha = 0.15f))
            .padding(horizontal = 5.dp, vertical = 1.dp)
    ) {
        Text(
            text     = category.lowercase().replaceFirstChar { it.uppercase() },
            style    = MaterialTheme.typography.labelSmall,
            color    = color,
            maxLines = 1
        )
    }
}

@Composable
private fun EmptyTransactions() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text  = "No transactions found.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text  = "Make sure the app has SMS permission and a MoMo SMS has arrived.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ── Detail sheet ──────────────────────────────────────────────────────────────

@Composable
private fun TransactionDetailSheet(
    txn: TransactionUiModel,
    onDismiss: () -> Unit,
    onClassify: (TransactionUiModel) -> Unit,
    onViewMerchant: (Long) -> Unit,
    onViewPerson: (Long) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text       = if (txn.amountPositive) txn.amount else "− ${txn.amount}",
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.Bold,
            fontSize   = 32.sp,
            color      = if (txn.amountPositive) PositiveGreen else NegativeRed
        )
        Text(
            text  = txn.typeLabel,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))

        DetailRow("From / To", txn.counterparty)
        DetailRow("Date", txn.dateLabel)
        if (txn.feeAndTax != null) DetailRow("Fee + Tax", Formatters.formatAmount(txn.feeAndTax))
        if (txn.isInternalTransfer) DetailRow("Type", "Transfer between your SIMs")
        if (!txn.contextNote.isNullOrBlank()) DetailRow("Details", txn.contextNote)
        if (!txn.note.isNullOrBlank()) DetailRow("Note", txn.note)

        Spacer(Modifier.height(16.dp))

        // Navigation links
        if (txn.merchantId != null) {
            TextButton(
                onClick  = { onViewMerchant(txn.merchantId) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("View merchant →") }
        }
        if (txn.personId != null) {
            TextButton(
                onClick  = { onViewPerson(txn.personId) },
                modifier = Modifier.fillMaxWidth()
            ) { Text("View person →") }
        }

        if (txn.rawType in CLASSIFIABLE_TYPES) {
            OutlinedButton(
                onClick  = { onClassify(txn) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (txn.merchantId != null) "Re-classify" else "Classify")
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier              = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment     = Alignment.Top
    ) {
        Text(
            text     = label,
            style    = MaterialTheme.typography.bodyMedium,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.4f)
        )
        Text(
            text       = value,
            style      = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier   = Modifier.weight(0.6f)
        )
    }
}

// ── Classify sheet ─────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassifySheet(
    data: ClassifySheetData,
    onSave: (displayName: String, category: String, type: String) -> Unit,
    onDismiss: () -> Unit
) {
    var displayName  by remember(data.txnId) { mutableStateOf(data.initialDisplayName) }
    var category     by remember(data.txnId) { mutableStateOf(data.initialCategory) }
    var type         by remember(data.txnId) { mutableStateOf(data.initialType) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text       = if (data.isNewMerchant) "Who is this?" else "Edit merchant",
            style      = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )

        // Raw body hint for UNKNOWN transactions
        if (data.isNewMerchant && data.rawBodyHint != null) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(12.dp)
            ) {
                Text(
                    text  = data.rawBodyHint,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Display name
        OutlinedTextField(
            value         = displayName,
            onValueChange = { displayName = it },
            label         = { Text("Display name") },
            placeholder   = { Text("e.g. Betway Uganda") },
            singleLine    = true,
            modifier      = Modifier.fillMaxWidth()
        )

        // Type picker — only for new merchant classification
        if (data.isNewMerchant) {
            ClassifyDropdown(
                label    = "Transaction type",
                selected = type,
                options  = CLASSIFY_TYPE_OPTIONS,
                onSelect = { type = it }
            )
        }

        // Category picker
        ClassifyDropdown(
            label    = "Category",
            selected = category,
            options  = CATEGORIES,
            onSelect = { category = it }
        )

        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text("Cancel")
            }
            Button(
                onClick  = { onSave(displayName.trim(), category, type) },
                enabled  = displayName.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Save")
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ClassifyDropdown(
    label: String,
    selected: String,
    options: List<Pair<String, String>>,   // (key, display label)
    onSelect: (String) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val displayLabel = options.firstOrNull { it.first == selected }?.second ?: selected

    ExposedDropdownMenuBox(
        expanded        = expanded,
        onExpandedChange = { expanded = !expanded }
    ) {
        OutlinedTextField(
            value          = displayLabel,
            onValueChange  = {},
            readOnly       = true,
            label          = { Text(label) },
            trailingIcon   = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            modifier       = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(
            expanded        = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { (key, display) ->
                DropdownMenuItem(
                    text    = { Text(display) },
                    onClick = { onSelect(key); expanded = false }
                )
            }
        }
    }
}

// ── Skeleton ──────────────────────────────────────────────────────────────────

@Composable
private fun TransactionListSkeleton() {
    Column(
        modifier            = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        repeat(8) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}

// ── Helpers ───────────────────────────────────────────────────────────────────

private fun formatMonthKey(monthKey: String): String = try {
    val (y, m) = monthKey.split("-").map { it.toInt() }
    java.time.YearMonth.of(y, m)
        .format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy"))
} catch (_: Exception) { monthKey }
