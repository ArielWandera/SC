package com.sentecheck.v2.ui.insights

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sentecheck.v2.domain.fee.MonthInsights
import com.sentecheck.v2.domain.fee.SpendingBreakdownItem
import com.sentecheck.v2.domain.fee.WithdrawalInsight
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen

@Composable
fun InsightsScreen(vm: InsightsViewModel) {
    val state by vm.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(16.dp))

        // Header + month navigator
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Fee Insights",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.height(4.dp))

        MonthNavigator(
            label       = state.monthLabel,
            canGoBack   = state.canGoBack,
            canGoForward = state.canGoForward,
            onBack      = { vm.goToPreviousMonth() },
            onForward   = { vm.goToNextMonth() }
        )

        Spacer(Modifier.height(20.dp))

        if (state.isLoading) {
            InsightsSkeleton()
        } else {
            val insights = state.insights
            if (insights == null || insights.withdrawalCount == 0) {
                EmptyInsights()
            } else {
                InsightsContent(insights)
            }
        }

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MonthNavigator(
    label: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        IconButton(onClick = onBack, enabled = canGoBack) {
            Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous month",
                tint = if (canGoBack) GoldAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.width(160.dp),
            textAlign = TextAlign.Center
        )
        IconButton(onClick = onForward, enabled = canGoForward) {
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Next month",
                tint = if (canGoForward) GoldAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f))
        }
    }
}

@Composable
private fun InsightsContent(insights: MonthInsights) {
    // Top summary cards
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        StatCard(
            modifier = Modifier.weight(1f),
            label  = "Fees paid",
            value  = Formatters.formatAmount(insights.totalFeesPaid),
            sub    = "${insights.withdrawalCount} withdrawal${if (insights.withdrawalCount != 1) "s" else ""}",
            valueColor = NegativeRed
        )
        StatCard(
            modifier = Modifier.weight(1f),
            label  = "Left on table",
            value  = Formatters.formatAmount(insights.totalLeftOnTable),
            sub    = "cash you could have had free",
            valueColor = GoldAccent
        )
    }

    // Pattern suggestion
    if (insights.typicalAmount != null && insights.suggestedAmount != null) {
        Spacer(Modifier.height(16.dp))
        PatternCard(
            typicalAmount   = insights.typicalAmount,
            suggestedAmount = insights.suggestedAmount
        )
    }

    // Spending breakdown
    if (insights.spendingBreakdown.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Spending breakdown",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        SpendingBreakdownSection(insights.spendingBreakdown)
    }

    // Per-withdrawal breakdown
    if (insights.withdrawals.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Text(
            text = "Withdrawal breakdown",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        insights.withdrawals.forEachIndexed { i, w ->
            WithdrawalRow(w)
            if (i < insights.withdrawals.lastIndex) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
            }
        }
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    label: String,
    value: String,
    sub: String,
    valueColor: androidx.compose.ui.graphics.Color
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(14.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(text = value, style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold, color = valueColor)
        Spacer(Modifier.height(4.dp))
        Text(text = sub, style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun PatternCard(typicalAmount: Long, suggestedAmount: Long) {
    val extra = suggestedAmount - typicalAmount
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GoldAccent.copy(alpha = 0.10f))
            .padding(16.dp)
    ) {
        Text(
            text = "Smarter withdrawal amount",
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color = GoldAccent
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "You typically withdraw around ${Formatters.formatAmount(typicalAmount)}.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (extra > 0) {
            Text(
                text = "Withdrawing ${Formatters.formatAmount(suggestedAmount)} costs the same fee" +
                        " — that's ${Formatters.formatAmount(extra)} extra for free.",
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Text(
                text = "You're already at the top of your fee bracket. Good timing.",
                style = MaterialTheme.typography.bodyMedium,
                color = PositiveGreen,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun WithdrawalRow(w: WithdrawalInsight) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = Formatters.formatAmount(w.amount),
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Fee paid: ${Formatters.formatAmount(w.feePaid)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (w.leftOnTable > 0) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+ ${Formatters.formatAmount(w.leftOnTable)} left",
                    style = MaterialTheme.typography.labelMedium,
                    color = GoldAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "could've taken ${Formatters.formatAmount(w.bracketTop)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = "At bracket top",
                style = MaterialTheme.typography.labelMedium,
                color = PositiveGreen
            )
        }
    }
}

@Composable
private fun SpendingBreakdownSection(items: List<SpendingBreakdownItem>) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items.forEach { item ->
            SpendingBreakdownRow(item)
        }
    }
}

@Composable
private fun SpendingBreakdownRow(item: SpendingBreakdownItem) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "${item.percent}%",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(36.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = Formatters.formatAmount(item.amount),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = NegativeRed
                )
            }
        }
        // Progress bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(item.percent / 100f)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(GoldAccent)
            )
        }
    }
}

@Composable
private fun EmptyInsights() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No withdrawals this month",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Fee insights appear here once you make a withdrawal.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun InsightsSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(90.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        )
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}
