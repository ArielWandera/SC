package com.sentecheck.v2.ui.people

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.sentecheck.v2.data.db.entity.Category
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.common.TransactionUiModel
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen
import com.sentecheck.v2.ui.transactions.TransactionRow

private fun parseColor(hex: String): Color = try {
    Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    Color.Gray
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PersonDetailScreen(
    navController: NavController,
    vm: PersonDetailViewModel
) {
    val state             by vm.uiState.collectAsStateWithLifecycle()
    val transactions      = vm.transactions.collectAsLazyPagingItems()
    val selfTransfers     by vm.internalTransfers.collectAsStateWithLifecycle(emptyList())
    val direction         by vm.direction.collectAsStateWithLifecycle()
    val simSlot           by vm.simSlot.collectAsStateWithLifecycle()
    val amountQuery       by vm.amountQuery.collectAsStateWithLifecycle()
    val simLabels         by vm.simLabels.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {

        // ── Top bar ────────────────────────────────────────────────────────────
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text       = if (state.isLoading) "…" else state.name,
                    style      = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                state.phone?.let {
                    Text(
                        text  = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }

        // ── Summary cards ──────────────────────────────────────────────────────
        if (state.isSelf) {
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonStatCard(
                    label    = "TRANSFERS",
                    amount   = "${selfTransfers.size}",
                    positive = true,
                    modifier = Modifier.weight(1f)
                )
                PersonStatCard(
                    label    = "TOTAL MOVED",
                    amount   = Formatters.formatAmount(selfTransfers.sumOf { it.rawAmount }),
                    positive = true,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Row(
                modifier              = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PersonStatCard(
                    label    = "RECEIVED FROM",
                    amount   = state.totalReceivedFormatted,
                    positive = true,
                    modifier = Modifier.weight(1f)
                )
                PersonStatCard(
                    label    = "SENT TO",
                    amount   = state.totalSentFormatted,
                    positive = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // ── Categories ─────────────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Text(
                text  = "Categories",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                state.assignedCategories.forEach { cat ->
                    val color = parseColor(cat.colorHex)
                    FilterChip(
                        selected = true,
                        onClick  = { vm.removeCategory(cat.id) },
                        label    = { Text(cat.name, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(color)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close,
                                contentDescription = "Remove",
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = color.copy(alpha = 0.18f),
                            selectedLabelColor     = color
                        )
                    )
                }
                // "Add" chip
                FilterChip(
                    selected = false,
                    onClick  = { vm.openCategoryPicker() },
                    label    = { Text("Add", style = MaterialTheme.typography.labelMedium) },
                    leadingIcon = {
                        Icon(Icons.Filled.Add, contentDescription = "Add", modifier = Modifier.size(14.dp))
                    }
                )
            }
        }

        // ── Transaction list ───────────────────────────────────────────────────
        if (state.isSelf) {
            if (selfTransfers.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text  = "No SIM transfers recorded yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(
                    contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(selfTransfers, key = { it.id }) { txn ->
                        SimTransferRow(txn)
                    }
                }
            }
        } else {
            // ── Filter bar ────────────────────────────────────────────────────────
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(null to "All", "IN" to "In", "OUT" to "Out").forEach { (value, label) ->
                        FilterChip(
                            selected = direction == value,
                            onClick  = { vm.direction.value = if (direction == value && value != null) null else value },
                            label    = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                    simLabels.entries.sortedBy { it.key }.forEach { (slot, label) ->
                        FilterChip(
                            selected = simSlot == slot,
                            onClick  = { vm.simSlot.value = if (simSlot == slot) null else slot },
                            label    = { Text(label, style = MaterialTheme.typography.labelMedium) }
                        )
                    }
                }
                OutlinedTextField(
                    value         = amountQuery,
                    onValueChange = { vm.amountQuery.value = it },
                    placeholder   = { Text("Search amount…") },
                    singleLine    = true,
                    modifier      = Modifier.fillMaxWidth().padding(top = 4.dp)
                )
            }
            when {
                transactions.loadState.refresh is LoadState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                transactions.itemCount == 0 &&
                        transactions.loadState.refresh is LoadState.NotLoading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text  = "No transactions with ${state.name} yet.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(
                            count = transactions.itemCount,
                            key   = { index -> transactions.peek(index)?.id ?: index }
                        ) { index ->
                            transactions[index]?.let { txn ->
                                TransactionRow(txn)
                            }
                        }
                    }
                }
            }
        }
    }

    // ── Category picker dialog ─────────────────────────────────────────────────
    if (state.showCategoryPicker) {
        val assignedIds = state.assignedCategories.map { it.id }.toSet()
        val available   = state.allCategories.filter { it.id !in assignedIds }

        AlertDialog(
            onDismissRequest = { vm.closeCategoryPicker() },
            title   = { Text("Add category") },
            text    = {
                if (available.isEmpty()) {
                    Text(
                        text  = "All categories are already assigned.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        available.forEach { cat ->
                            CategoryPickerRow(cat, onClick = { vm.addCategory(cat.id) })
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { vm.closeCategoryPicker() }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun CategoryPickerRow(category: Category, onClick: () -> Unit) {
    val color = parseColor(category.colorHex)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(14.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text  = category.name,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Text(
            text  = if (category.direction == "OUT") "Spending" else if (category.direction == "IN") "Income" else "Both",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SimTransferRow(txn: TransactionUiModel) {
    val fromColor = if (txn.simLabel?.contains("MTN", ignoreCase = true) == true) Color(0xFFFFB300) else Color(0xFFE53935)
    val toColor   = if (txn.toSimLabel?.contains("MTN", ignoreCase = true) == true) Color(0xFFFFB300) else Color(0xFFE53935)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(fromColor))
        Text("→", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 4.dp))
        Box(Modifier.size(7.dp).clip(CircleShape).background(toColor))
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text  = txn.dateLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text       = txn.amount,
            style      = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color      = GoldAccent
        )
    }
}

@Composable
private fun PersonStatCard(
    label: String,
    amount: String,
    positive: Boolean,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column {
            Text(
                text  = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text       = amount,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize   = 18.sp,
                color      = if (positive) PositiveGreen else NegativeRed
            )
        }
    }
}
