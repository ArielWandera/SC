package com.sentecheck.v2.ui.merchants

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import androidx.paging.LoadState
import androidx.paging.compose.collectAsLazyPagingItems
import com.sentecheck.v2.ui.common.CategoryPill
import com.sentecheck.v2.ui.transactions.TransactionRow

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MerchantDetailScreen(
    navController: NavController,
    vm: MerchantDetailViewModel
) {
    val state        by vm.uiState.collectAsStateWithLifecycle()
    val transactions = vm.transactions.collectAsLazyPagingItems()
    val direction    by vm.direction.collectAsStateWithLifecycle()
    val simSlot      by vm.simSlot.collectAsStateWithLifecycle()
    val amountQuery  by vm.amountQuery.collectAsStateWithLifecycle()
    val simLabels    by vm.simLabels.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        TopAppBar(
            title = {
                Text(
                    text = state.merchant?.displayName ?: "Merchant",
                    fontWeight = FontWeight.SemiBold
                )
            },
            navigationIcon = {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                }
            }
        )

        if (state.isLoading) {
            MerchantDetailSkeleton()
        } else {
        LazyColumn(
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                // Summary header card
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        state.merchant?.category?.let { cat ->
                            CategoryPill(cat)
                            Spacer(Modifier.height(8.dp))
                        }
                        Text(
                            text = "Total spent",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
                        )
                        Text(
                            text = state.totalSpent,
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            if (state.monthlyTotals.isNotEmpty()) {
                item {
                    Text(
                        text = "Monthly breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        state.monthlyTotals.forEach { monthly ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = try {
                                        val (y, m) = monthly.month_key.split("-")
                                            .map { it.toInt() }
                                        java.time.YearMonth.of(y, m)
                                            .format(java.time.format.DateTimeFormatter
                                                .ofPattern("MMM yyyy"))
                                    } catch (_: Exception) { monthly.month_key },
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    text = com.sentecheck.v2.ui.common.Formatters
                                        .formatAmount(monthly.total),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Transactions",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            item {
                Column {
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
            }

            if (transactions.loadState.refresh is LoadState.Loading) {
                item {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(200.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Loading…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                items(
                    count = transactions.itemCount,
                    key   = { index -> transactions.peek(index)?.id ?: index }
                ) { index ->
                    transactions[index]?.let { TransactionRow(it) }
                }
            }

            item { Spacer(Modifier.height(80.dp)) }
        }
        }
    }
}

@Composable
private fun MerchantDetailSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (it == 0) 120.dp else 60.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}
