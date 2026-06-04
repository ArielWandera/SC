package com.sentecheck.v2.ui.insights

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import com.sentecheck.v2.data.bundle.BundleOffer
import com.sentecheck.v2.data.db.dao.CategoryTotal
import com.sentecheck.v2.domain.bundle.BundleInsightItem
import com.sentecheck.v2.domain.bundle.BundleInsights
import com.sentecheck.v2.domain.bundle.PaymentMethod
import com.sentecheck.v2.domain.fee.MonthInsights
import com.sentecheck.v2.domain.fee.SpendingBreakdownItem
import com.sentecheck.v2.domain.fee.WithdrawalInsight
import com.sentecheck.v2.domain.model.BalanceGap
import com.sentecheck.v2.domain.pattern.PatternInsights
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen
import com.sentecheck.v2.ui.theme.categoryColor
import com.sentecheck.v2.ui.theme.categoryLabel

@Composable
fun InsightsScreen(navController: NavController, vm: InsightsViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {

        // ── Fixed header ───────────────────────────────────────────────────────
        Spacer(Modifier.height(16.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Insights",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(4.dp))
        MonthNavigator(
            label        = state.monthLabel,
            canGoBack    = state.canGoBack,
            canGoForward = state.canGoForward,
            onBack       = { vm.goToPreviousMonth() },
            onForward    = { vm.goToNextMonth() }
        )

        // ── Tab row ────────────────────────────────────────────────────────────
        TabRow(selectedTabIndex = state.selectedTab) {
            listOf("Fees", "Bundles", "Spending", "Gaps").forEachIndexed { idx, label ->
                Tab(
                    selected = state.selectedTab == idx,
                    onClick  = { vm.selectTab(idx) },
                    text     = { Text(label, style = MaterialTheme.typography.labelLarge) }
                )
            }
        }

        // ── Tab content ────────────────────────────────────────────────────────
        if (state.isLoading) {
            InsightsSkeleton()
        } else {
            when (state.selectedTab) {
                0 -> FeesTab(state.insights)
                1 -> BundlesTab(state.bundleInsights)
                2 -> SpendingTab(
                    categorySpending  = state.categorySpending,
                    spendingBreakdown = state.insights?.spendingBreakdown ?: emptyList(),
                    patternInsights   = state.patternInsights,
                    onViewAllTime     = { navController.navigate(Screen.AllTime.route) }
                )
                3 -> GapsTab(state.gaps)
            }
        }
    }
}

// ── Month navigator ────────────────────────────────────────────────────────────

@Composable
private fun MonthNavigator(
    label: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit
) {
    Row(
        modifier              = Modifier.fillMaxWidth(),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        IconButton(onClick = onBack, enabled = canGoBack) {
            Icon(
                Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous month",
                tint = if (canGoBack) GoldAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        }
        Text(
            text      = label,
            style     = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier  = Modifier.width(160.dp),
            textAlign = TextAlign.Center
        )
        IconButton(onClick = onForward, enabled = canGoForward) {
            Icon(
                Icons.Filled.KeyboardArrowRight, contentDescription = "Next month",
                tint = if (canGoForward) GoldAccent else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )
        }
    }
}

// ── Fees tab ───────────────────────────────────────────────────────────────────

@Composable
private fun FeesTab(insights: MonthInsights?) {
    if (insights == null || insights.withdrawalCount == 0) {
        EmptyTab("No withdrawals this month", "Fee insights appear here once you make a withdrawal.")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                modifier   = Modifier.weight(1f),
                label      = "Fees paid",
                value      = Formatters.formatAmount(insights.totalFeesPaid),
                sub        = "${insights.withdrawalCount} withdrawal${if (insights.withdrawalCount != 1) "s" else ""}",
                valueColor = NegativeRed
            )
            StatCard(
                modifier   = Modifier.weight(1f),
                label      = "Left on table",
                value      = Formatters.formatAmount(insights.totalLeftOnTable),
                sub        = "bracket ceiling gap",
                valueColor = GoldAccent
            )
        }

        EfficiencyCard(insights.withdrawalEfficiency)

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                modifier   = Modifier.weight(1f),
                label      = "Your fee rate",
                value      = "${"%.1f".format(insights.feeRatePct)}%",
                sub        = "of total withdrawn",
                valueColor = MaterialTheme.colorScheme.onSurface
            )
            StatCard(
                modifier   = Modifier.weight(1f),
                label      = "Bracket ceiling rate",
                value      = "${"%.1f".format(insights.optimalFeeRatePct)}%",
                sub        = "at bracket tops",
                valueColor = PositiveGreen
            )
        }

        if (insights.consolidationGroups > 0) {
            ConsolidationCard(insights.consolidationGroups, insights.consolidationSavings)
        }

        if (insights.typicalAmount != null && insights.suggestedAmount != null) {
            PatternCard(insights.typicalAmount, insights.suggestedAmount)
        }

        if (insights.withdrawals.isNotEmpty()) {
            Text(
                text  = "Withdrawal breakdown",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            insights.withdrawals.forEachIndexed { i, w ->
                WithdrawalRow(w)
                if (i < insights.withdrawals.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp), thickness = 0.5.dp)
                }
            }
        }
    }
}

// ── Bundles tab ────────────────────────────────────────────────────────────────

@Composable
private fun BundlesTab(bundleInsights: BundleInsights?) {
    if (bundleInsights == null || bundleInsights.purchaseCount == 0) {
        EmptyTab("No bundle purchases this month", "Bundle and airtime purchases appear here.")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                modifier   = Modifier.weight(1f),
                label      = "From MoMo wallet",
                value      = Formatters.formatAmount(bundleInsights.totalMoMoSpend),
                sub        = "${bundleInsights.purchaseCount - bundleInsights.airtimeFundedCount} purchases",
                valueColor = NegativeRed
            )
            StatCard(
                modifier   = Modifier.weight(1f),
                label      = "Airtime-funded",
                value      = "${bundleInsights.airtimeFundedCount}",
                sub        = "from airtime balance",
                valueColor = GoldAccent
            )
        }

        Text(
            text  = "This month's purchases",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        bundleInsights.items.forEachIndexed { i, item ->
            BundleInsightRow(item)
            if (i < bundleInsights.items.lastIndex) {
                HorizontalDivider(thickness = 0.5.dp)
            }
        }

        Text(
            text  = bundleInsights.disclaimer,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun BundleInsightRow(item: BundleInsightItem) {
    Row(
        modifier          = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = bundleDisplayName(item),
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            if (item.needsVerification) {
                Text(
                    text  = "Price may have changed — verify before buying",
                    style = MaterialTheme.typography.labelSmall,
                    color = GoldAccent
                )
            }
            Text(
                text  = Formatters.formatDate(item.timestamp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.End) {
            if (item.paymentMethod == PaymentMethod.MOMO) {
                Text(
                    text       = Formatters.formatAmount(item.amount),
                    style      = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color      = NegativeRed
                )
                Text("MoMo", style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Text("Airtime", style = MaterialTheme.typography.labelSmall, color = GoldAccent,
                    fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun bundleDisplayName(item: BundleInsightItem): String {
    val bundle = item.matchedBundle
    if (item.transactionType == "AIRTIME") return "Airtime top-up"
    if (bundle == null) {
        return when (item.transactionType) {
            "DATA_BUNDLE"  -> "Data bundle"
            "VOICE_BUNDLE" -> "Voice bundle"
            else           -> "Bundle purchase"
        }
    }
    val details = buildList {
        bundle.sizeMb?.let  { add(if (it >= 1000) "${it / 1000}GB" else "${it}MB") }
        bundle.minutes?.let { add("${it}min") }
        if (bundle.validityDays > 0) add("${bundle.validityDays}d")
    }.joinToString("/")
    return "${bundle.series} ${details}".trim()
}

// ── Spending tab ───────────────────────────────────────────────────────────────

@Composable
private fun SpendingTab(
    categorySpending: List<CategoryTotal>,
    spendingBreakdown: List<SpendingBreakdownItem>,
    patternInsights: PatternInsights?,
    onViewAllTime: () -> Unit
) {
    if (categorySpending.isEmpty() && spendingBreakdown.isEmpty() && patternInsights == null) {
        EmptyTab("No spending this month", "Spending breakdown appears here once you make payments.")
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (categorySpending.isNotEmpty()) {
            val totalSpend = categorySpending.sumOf { it.total }.coerceAtLeast(1L)

            Text(
                text       = "By category",
                style      = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier          = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                DonutChart(
                    segments = categorySpending.map {
                        categoryColor(it.category) to (it.total.toFloat() / totalSpend.toFloat())
                    },
                    modifier = Modifier.size(130.dp)
                )
                Spacer(Modifier.width(20.dp))
                Column(
                    modifier            = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categorySpending.forEach { item ->
                        CategoryLegendRow(
                            color   = categoryColor(item.category),
                            label   = categoryLabel(item.category),
                            amount  = item.total,
                            percent = (item.total * 100L / totalSpend).toInt()
                        )
                    }
                }
            }
        }

        if (spendingBreakdown.isNotEmpty()) {
            Text(
                text       = "By transaction type",
                style      = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SpendingBreakdownSection(spendingBreakdown)
        }

        if (patternInsights != null) {
            PatternInsightsSection(patternInsights)
        }

        OutlinedButton(
            onClick  = onViewAllTime,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("All-time summary")
        }
    }
}

@Composable
private fun DonutChart(
    segments: List<Pair<Color, Float>>,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokeWidth = size.minDimension * 0.24f
        val inset       = strokeWidth / 2f
        val arcSize     = Size(size.width - strokeWidth, size.height - strokeWidth)
        var startAngle  = -90f

        segments.forEach { (color, fraction) ->
            val sweep = (fraction * 360f - 1.5f).coerceAtLeast(0.5f)
            drawArc(
                color       = color,
                startAngle  = startAngle,
                sweepAngle  = sweep,
                useCenter   = false,
                topLeft     = Offset(inset, inset),
                size        = arcSize,
                style       = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
            startAngle += fraction * 360f
        }
    }
}

@Composable
private fun CategoryLegendRow(color: Color, label: String, amount: Long, percent: Int) {
    Row(
        modifier          = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
            Text(
                text  = Formatters.formatCompact(amount),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text  = "$percent%",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ── Shared composables ─────────────────────────────────────────────────────────

@Composable
private fun StatCard(
    modifier:   Modifier = Modifier,
    label:      String,
    value:      String,
    sub:        String,
    valueColor: Color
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
private fun EfficiencyCard(efficiency: Int) {
    val barColor = when {
        efficiency >= 80 -> PositiveGreen
        efficiency >= 60 -> GoldAccent
        else             -> NegativeRed
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(14.dp)
    ) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment     = Alignment.CenterVertically
        ) {
            Text(
                text       = "Bracket efficiency",
                style      = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text       = "$efficiency%",
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color      = barColor
            )
        }
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(efficiency / 100f)
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(barColor)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text  = "Average portion of each bracket ceiling used",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ConsolidationCard(groups: Int, savings: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
            .padding(14.dp)
    ) {
        Text(
            text       = "Same-day withdrawals",
            style      = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text  = "$groups day${if (groups != 1) "s" else ""} had multiple withdrawals. " +
                    "Combined fee would have been ${Formatters.formatAmount(savings)} less.",
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun PatternCard(typicalAmount: Long, suggestedAmount: Long) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(GoldAccent.copy(alpha = 0.10f))
            .padding(16.dp)
    ) {
        Text(
            text       = "Bracket ceiling",
            style      = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            color      = GoldAccent
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text  = "You typically withdraw around ${Formatters.formatAmount(typicalAmount)}.",
            style = MaterialTheme.typography.bodyMedium
        )
        if (suggestedAmount > typicalAmount) {
            Text(
                text     = "This bracket's ceiling is ${Formatters.formatAmount(suggestedAmount)}.",
                style    = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        } else {
            Text(
                text     = "You're already at the top of your fee bracket.",
                style    = MaterialTheme.typography.bodyMedium,
                color    = PositiveGreen,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
    }
}

@Composable
private fun WithdrawalRow(w: WithdrawalInsight) {
    Row(
        modifier          = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = Formatters.formatAmount(w.amount),
                style      = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            Text(
                text  = "Fee paid: ${Formatters.formatAmount(w.feePaid)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (w.leftOnTable > 0) {
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text       = Formatters.formatAmount(w.bracketTop),
                    style      = MaterialTheme.typography.labelMedium,
                    color      = GoldAccent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text  = "bracket ceiling",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text("At bracket top", style = MaterialTheme.typography.labelMedium, color = PositiveGreen)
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
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment     = Alignment.CenterVertically
                ) {
                    Text(text = item.label, style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text     = "${item.percent}%",
                            style    = MaterialTheme.typography.labelMedium,
                            color    = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.width(36.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text       = Formatters.formatAmount(item.amount),
                            style      = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color      = NegativeRed
                        )
                    }
                }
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
    }
}

@Composable
private fun PatternInsightsSection(p: PatternInsights) {
    val incomeLabels = mapOf(
        "RECEIVED"      to "From people",
        "LOAN_RECEIVED" to "Loan disbursement"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text       = "Activity",
            style      = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color      = MaterialTheme.colorScheme.onSurfaceVariant
        )

        // Active days stat
        androidx.compose.material3.Card(
            modifier = Modifier.fillMaxWidth(),
            colors   = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Row(
                modifier            = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment     = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text  = "Active days",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text  = "days with outgoing transactions",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Text(
                    text       = "${p.activeDays} / ${p.daysInMonth}",
                    style      = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color      = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Income sources
        if (p.incomeBySource.isNotEmpty()) {
            Text(
                text       = "Income sources",
                style      = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.material3.Card(
                modifier = Modifier.fillMaxWidth(),
                colors   = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    p.incomeBySource.entries.forEachIndexed { idx, (type, amount) ->
                        if (idx > 0) HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Text(
                                text  = incomeLabels[type] ?: type,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text       = Formatters.formatCompact(amount),
                                style      = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color      = PositiveGreen
                            )
                        }
                    }
                }
            }
        }

        // Biggest transactions
        val hasBiggest = p.biggestOutgoingAmount != null || p.biggestIncomingAmount != null
        if (hasBiggest) {
            Text(
                text       = "Biggest transactions",
                style      = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.onSurfaceVariant
            )
            androidx.compose.material3.Card(
                modifier = Modifier.fillMaxWidth(),
                colors   = androidx.compose.material3.CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    if (p.biggestOutgoingAmount != null) {
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text  = "Largest outgoing",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val typeLabel = p.biggestOutgoingType?.replace("_", " ")?.lowercase()
                                    ?.replaceFirstChar { it.uppercase() } ?: ""
                                val dateStr = p.biggestOutgoingDate?.let { Formatters.formatDate(it) } ?: ""
                                Text(
                                    text  = if (typeLabel.isNotBlank() && dateStr.isNotBlank()) "$typeLabel · $dateStr" else typeLabel + dateStr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text       = Formatters.formatCompact(p.biggestOutgoingAmount),
                                style      = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color      = NegativeRed
                            )
                        }
                    }
                    if (p.biggestOutgoingAmount != null && p.biggestIncomingAmount != null) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))
                    }
                    if (p.biggestIncomingAmount != null) {
                        Row(
                            modifier              = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text  = "Largest incoming",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val typeLabel = p.biggestIncomingType?.replace("_", " ")?.lowercase()
                                    ?.replaceFirstChar { it.uppercase() } ?: ""
                                val dateStr = p.biggestIncomingDate?.let { Formatters.formatDate(it) } ?: ""
                                Text(
                                    text  = if (typeLabel.isNotBlank() && dateStr.isNotBlank()) "$typeLabel · $dateStr" else typeLabel + dateStr,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text       = Formatters.formatCompact(p.biggestIncomingAmount),
                                style      = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color      = PositiveGreen
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyTab(title: String, subtitle: String) {
    Box(
        modifier         = Modifier
            .fillMaxWidth()
            .padding(top = 64.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 32.dp))
        }
    }
}

@Composable
private fun InsightsSkeleton() {
    Column(
        modifier            = Modifier.padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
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

// ── Gaps tab ───────────────────────────────────────────────────────────────────

@Composable
private fun GapsTab(gaps: List<BalanceGap>) {
    if (gaps.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text  = "No gaps detected",
                    style = MaterialTheme.typography.titleMedium,
                    color = PositiveGreen,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text  = "All recorded balances are consistent with transaction amounts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    LazyColumn(
        modifier       = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text(
                text  = "${gaps.size} balance gap${if (gaps.size == 1) "" else "s"} detected",
                style = MaterialTheme.typography.labelMedium,
                color = Color(0xFFFFA000),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text  = "A gap means the balance change between two consecutive transactions doesn't match. This usually means a transaction was missed or deleted.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
        }
        items(gaps, key = { "${it.simSlot}_${it.afterTimestamp}" }) { gap ->
            GapRow(gap)
        }
    }
}

@Composable
private fun GapRow(gap: BalanceGap) {
    val isPositive = gap.delta > 0
    val hint = if (isPositive) "Possible missed incoming transaction" else "Possible missed expense"
    val amountColor = if (isPositive) PositiveGreen else NegativeRed

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(4.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text  = gap.simLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text  = "${Formatters.formatDate(gap.afterTimestamp)} → ${Formatters.formatDate(gap.beforeTimestamp)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text  = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text       = Formatters.formatCompact(kotlin.math.abs(gap.delta)),
            style      = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color      = amountColor
        )
    }
}
