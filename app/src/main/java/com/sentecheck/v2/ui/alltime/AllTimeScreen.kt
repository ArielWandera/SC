package com.sentecheck.v2.ui.alltime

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.sentecheck.v2.data.db.dao.MonthSummaryRow
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.theme.DarkSurface
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen

@Composable
fun AllTimeScreen(navController: NavController, vm: AllTimeViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {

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
            Text(
                text       = "All-time summary",
                style      = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }

        if (state.isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return
        }

        // ── Content ────────────────────────────────────────────────────────────
        LazyColumn(
            modifier       = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // Total stat cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier              = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AllTimeSummaryCard(
                            label    = "TOTAL IN",
                            amount   = Formatters.formatCompact(state.totalIn),
                            color    = PositiveGreen,
                            modifier = Modifier.weight(1f)
                        )
                        AllTimeSummaryCard(
                            label    = "TOTAL OUT",
                            amount   = Formatters.formatCompact(state.totalOut),
                            color    = NegativeRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    AllTimeSummaryCard(
                        label    = "NET",
                        amount   = Formatters.formatCompact(state.net),
                        color    = if (state.net >= 0) GoldAccent else NegativeRed,
                        modifier = Modifier.fillMaxWidth(),
                        heroSize = true
                    )
                    Text(
                        text  = "${state.transactionCount} transactions recorded",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Top merchants
            if (state.topMerchants.isNotEmpty()) {
                item {
                    SectionTitle("Where your money went")
                }
                items(state.topMerchants) { (name, amount) ->
                    RankedRow(
                        rank   = state.topMerchants.indexOfFirst { it.first == name } + 1,
                        label  = name,
                        amount = amount,
                        color  = NegativeRed
                    )
                }
            }

            // Top people
            if (state.topPeople.isNotEmpty()) {
                item {
                    SectionTitle("Who sent you the most")
                }
                items(state.topPeople) { (name, amount) ->
                    RankedRow(
                        rank   = state.topPeople.indexOfFirst { it.first == name } + 1,
                        label  = name,
                        amount = amount,
                        color  = PositiveGreen
                    )
                }
            }

            // Monthly history
            if (state.monthSummaries.isNotEmpty()) {
                item {
                    SectionTitle("Monthly history")
                    Spacer(Modifier.height(4.dp))
                    MonthHistoryHeader()
                }
                items(state.monthSummaries, key = { it.monthKey }) { row ->
                    MonthHistoryRow(row)
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun AllTimeSummaryCard(
    label:    String,
    amount:   String,
    color:    androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    heroSize: Boolean  = false
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(DarkSurface)
            .padding(horizontal = 16.dp, vertical = if (heroSize) 20.dp else 14.dp)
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
                fontSize   = if (heroSize) 26.sp else 20.sp,
                color      = color,
                lineHeight = if (heroSize) 32.sp else 26.sp
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text       = text,
        style      = MaterialTheme.typography.titleMedium,
        color      = MaterialTheme.colorScheme.onSurface,
        fontWeight = FontWeight.SemiBold
    )
}

@Composable
private fun RankedRow(rank: Int, label: String, amount: Long, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier          = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text     = "%02d".format(rank),
            style    = MaterialTheme.typography.labelSmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(24.dp)
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text     = label,
            style    = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )
        Text(
            text       = Formatters.formatCompact(amount),
            style      = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color      = color
        )
    }
}

@Composable
private fun MonthHistoryHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text("Month", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
        Text("In", style = MaterialTheme.typography.labelMedium,
            color = PositiveGreen, modifier = Modifier.width(80.dp))
        Text("Out", style = MaterialTheme.typography.labelMedium,
            color = NegativeRed, modifier = Modifier.width(80.dp))
    }
}

@Composable
private fun MonthHistoryRow(row: MonthSummaryRow) {
    val net = row.totalIn - row.totalOut
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text  = Formatters.monthLabel(row.monthKey),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium
            )
            Text(
                text  = "Net: ${Formatters.formatCompact(net)}",
                style = MaterialTheme.typography.labelSmall,
                color = if (net >= 0) PositiveGreen else NegativeRed
            )
        }
        Text(
            text  = Formatters.formatCompact(row.totalIn),
            style = MaterialTheme.typography.bodySmall,
            color = PositiveGreen,
            modifier = Modifier.width(80.dp)
        )
        Text(
            text  = Formatters.formatCompact(row.totalOut),
            style = MaterialTheme.typography.bodySmall,
            color = NegativeRed,
            modifier = Modifier.width(80.dp)
        )
    }
}
