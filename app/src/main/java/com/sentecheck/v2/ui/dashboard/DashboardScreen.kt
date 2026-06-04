package com.sentecheck.v2.ui.dashboard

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.sentecheck.v2.domain.model.RankedReceiver
import com.sentecheck.v2.domain.model.RankedSpender
import com.sentecheck.v2.domain.model.SimBalance
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.theme.DarkSurface
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen

@Composable
fun DashboardScreen(
    navController: NavController,
    vm: DashboardViewModel = viewModel()
) {
    val state by vm.uiState.collectAsStateWithLifecycle()

    if (state.isLoading && state.summary == null) {
        DashboardSkeleton()
        return
    }

    Column(modifier = Modifier.fillMaxSize()) {

        // ── Fixed header ─────────────────────────────────────────────────────
        DashboardHeader(
            monthLabel   = state.summary?.monthLabel
                ?: Formatters.monthLabel(state.currentMonthKey),
            canGoBack    = state.canGoBack,
            canGoForward = state.canGoForward,
            hasGaps      = state.hasGaps,
            onBack       = { vm.goToPreviousMonth() },
            onForward    = { vm.goToNextMonth() },
            onGapWarning = { navController.navigate(Screen.Insights.route) },
            onSettings   = { navController.navigate(Screen.Settings.route) }
        )

        // ── Scrollable content ───────────────────────────────────────────────
        LazyColumn(
            modifier            = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // Unknown count warning chip — shown when there are unrecognised SMS
            if (state.unknownCount > 0) {
                item {
                    UnknownWarningChip(
                        count = state.unknownCount,
                        onClick = {
                            navController.navigate(
                                Screen.Transactions.deepLink(type = "UNKNOWN")
                            )
                        }
                    )
                }
            }

            // SIM balances + savings card
            if (state.simBalances.isNotEmpty() || state.savingsBalance != null) {
                item {
                    BalanceRow(
                        balances              = state.simBalances,
                        savingsBalance        = state.savingsBalance,
                        monthSavingsNet       = state.monthSavingsNet,
                        closingSavingsBalance = state.closingSavingsBalance
                    )
                }
            }

            // Summary cards
            item {
                state.summary?.let {
                    SummarySection(
                        summary         = it,
                        monthKey        = state.currentMonthKey,
                        closingBalance  = state.closingBalance,
                        navController   = navController
                    )
                }
            }

            // Top this month — side by side
            val receivers = state.topReceivers.take(5)
            val spenders  = state.rankedSpenders.take(5)
            if (receivers.isNotEmpty() || spenders.isNotEmpty()) {
                item {
                    TopThisMonth(
                        receivers     = receivers,
                        spenders      = spenders,
                        monthKey      = state.currentMonthKey,
                        navController = navController
                    )
                }
            } else {
                item { EmptySpenders() }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ── Header bar ────────────────────────────────────────────────────────────────

@Composable
private fun DashboardHeader(
    monthLabel:   String,
    canGoBack:    Boolean,
    canGoForward: Boolean,
    hasGaps:      Boolean,
    onBack:       () -> Unit,
    onForward:    () -> Unit,
    onGapWarning: () -> Unit,
    onSettings:   () -> Unit
) {
    Row(
        modifier              = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, enabled = canGoBack) {
            Icon(
                Icons.Filled.KeyboardArrowLeft,
                contentDescription = "Previous month",
                tint = if (canGoBack) MaterialTheme.colorScheme.onSurface else Color.Transparent
            )
        }

        Text(
            text     = monthLabel,
            style    = MaterialTheme.typography.titleLarge,
            color    = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.clickable { /* TODO: month picker */ }
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            if (hasGaps) {
                IconButton(onClick = onGapWarning) {
                    Icon(
                        Icons.Filled.Warning,
                        contentDescription = "Balance gaps detected",
                        tint = Color(0xFFFFA000)
                    )
                }
            }
            if (canGoForward) {
                IconButton(onClick = onForward) {
                    Icon(
                        Icons.Filled.KeyboardArrowRight,
                        contentDescription = "Next month",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            } else {
                Spacer(Modifier.width(48.dp))
            }
            IconButton(onClick = onSettings) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ── Balance row ───────────────────────────────────────────────────────────────

@Composable
private fun BalanceRow(
    balances: List<SimBalance>,
    savingsBalance: Long?,
    monthSavingsNet: Long?,
    closingSavingsBalance: Long?
) {
    var savingsRevealed by remember { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (balances.isNotEmpty()) {
            Row(
                modifier              = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                balances.forEach { sb ->
                    val subText = when {
                        sb.advanceAvailable != null && sb.advanceAvailable > 0 ->
                            "advance: ${Formatters.formatCompact(sb.advanceAvailable)} left"
                        sb.cardBalance != null && sb.cardBalance > 0 ->
                            "card: ${Formatters.formatCompact(sb.cardBalance)}"
                        else -> null
                    }
                    SummaryCard(
                        label    = sb.simLabel.uppercase(),
                        amount   = Formatters.formatAmount(sb.balance),
                        color    = GoldAccent,
                        subText  = subText,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
            if (balances.size >= 2) {
                SummaryCard(
                    label    = "TOTAL BALANCE",
                    amount   = Formatters.formatAmount(balances.sumOf { it.balance }),
                    color    = GoldAccent,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (savingsBalance != null) {
            // Past months: main value = closing balance for that month; subtext = net movement.
            // Current month: main value = latest balance; subtext = net movement so far.
            val displayAmount = if (savingsRevealed) {
                Formatters.formatAmount(closingSavingsBalance ?: savingsBalance)
            } else "••••••"
            val savingsSubText = monthSavingsNet?.let { net ->
                val sign = if (net > 0) "+" else "−"
                val abs  = if (net > 0) net else -net
                "net: $sign${Formatters.formatCompact(abs)}"
            }
            SummaryCard(
                label    = "MOKASH SAVINGS",
                amount   = displayAmount,
                color    = GoldAccent,
                subText  = savingsSubText,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { savingsRevealed = !savingsRevealed }
            )
        }
    }
}

// ── Summary section ───────────────────────────────────────────────────────────

@Composable
private fun SummarySection(
    summary:        com.sentecheck.v2.domain.model.MonthSummary,
    monthKey:       String,
    closingBalance: Long?,
    navController:  NavController
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryCard(
                label    = "MONEY IN",
                amount   = Formatters.formatCompact(summary.totalIn),
                color    = PositiveGreen,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        navController.navigate(
                            Screen.Transactions.deepLink(monthKey, "IN")
                        )
                    }
            )
            SummaryCard(
                label    = "MONEY OUT",
                amount   = Formatters.formatCompact(summary.totalOut),
                color    = NegativeRed,
                modifier = Modifier
                    .weight(1f)
                    .clickable {
                        navController.navigate(
                            Screen.Transactions.deepLink(monthKey, "OUT")
                        )
                    }
            )
        }
        SummaryCard(
            label    = "NET",
            amount   = Formatters.formatCompact(summary.net),
            color    = if (summary.net >= 0) GoldAccent else NegativeRed,
            modifier = Modifier.fillMaxWidth(),
            heroSize = true,
            subText  = closingBalance?.let { "closing bal. ${Formatters.formatCompact(it)}" }
        )
    }
}

@Composable
private fun SummaryCard(
    label:    String,
    amount:   String,
    color:    Color,
    modifier: Modifier = Modifier,
    heroSize: Boolean  = false,
    subText:  String?  = null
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
            AutoSizeText(
                text       = amount,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                maxFontSize = if (heroSize) 26.sp else 20.sp,
                color      = color,
            )
            if (subText != null) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text  = subText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AutoSizeText(
    text: String,
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    maxFontSize: TextUnit,
    color: Color,
) {
    var fontSize by remember(text) { mutableStateOf(maxFontSize) }
    Text(
        text            = text,
        fontFamily      = fontFamily,
        fontWeight      = fontWeight,
        fontSize        = fontSize,
        color           = color,
        maxLines        = 1,
        softWrap        = false,
        overflow        = TextOverflow.Visible,
        onTextLayout    = { result ->
            if (result.hasVisualOverflow && fontSize > 10.sp) {
                fontSize *= 0.9f
            }
        }
    )
}

// ── Top this month — side by side ─────────────────────────────────────────────

@Composable
private fun TopThisMonth(
    receivers:     List<RankedReceiver>,
    spenders:      List<RankedSpender>,
    monthKey:      String,
    navController: NavController
) {
    Column {
        Text(
            text       = "Top this month",
            style      = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color      = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        Row(
            modifier              = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment     = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text  = "Received",
                    style = MaterialTheme.typography.labelMedium,
                    color = PositiveGreen,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                if (receivers.isEmpty()) {
                    Text(
                        text  = "None this month",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    receivers.forEach { r ->
                        CompactTopRow(
                            name    = r.name,
                            amount  = Formatters.formatCompact(r.amount),
                            color   = PositiveGreen,
                            onClick = {
                                when {
                                    r.aggregateType != null -> navController.navigate(Screen.Transactions.deepLink(monthKey, type = r.aggregateType))
                                    r.merchantId    != null -> navController.navigate(Screen.MerchantDetail.route(r.merchantId))
                                    r.personId      != null -> navController.navigate(Screen.PersonDetail.route(r.personId))
                                }
                            }
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text  = "Sent",
                    style = MaterialTheme.typography.labelMedium,
                    color = NegativeRed,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(6.dp))
                if (spenders.isEmpty()) {
                    Text(
                        text  = "None this month",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    spenders.forEach { s ->
                        CompactTopRow(
                            name    = s.name,
                            amount  = Formatters.formatCompact(s.amount),
                            color   = NegativeRed,
                            onClick = {
                                when {
                                    s.personId != null      -> navController.navigate(Screen.PersonDetail.route(s.personId))
                                    s.aggregateType != null -> navController.navigate(Screen.Transactions.deepLink(monthKey, type = s.aggregateType))
                                    else                    -> navController.navigate(Screen.MerchantDetail.route(s.merchantId))
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactTopRow(
    name:    String,
    amount:  String,
    color:   Color,
    onClick: () -> Unit
) {
    Row(
        modifier          = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text     = name,
            style    = MaterialTheme.typography.bodySmall,
            color    = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text       = amount,
            style      = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color      = color
        )
    }
}

@Composable
private fun EmptySpenders() {
    Box(
        modifier         = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text  = "No transactions yet.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text  = "Receive a MoMo SMS and it will appear here automatically.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UnknownWarningChip(count: Int, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = Color(0xFFFFF8E1),
        shape = RoundedCornerShape(8.dp),
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                Icons.Filled.Warning,
                contentDescription = null,
                tint = Color(0xFFFFA000),
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "$count unrecognised message${if (count == 1) "" else "s"} — some transactions may be missing",
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF5D4037),
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Review",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color(0xFFFFA000)
            )
        }
    }
}

@Composable
private fun DashboardSkeleton() {
    Column(
        modifier            = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(DarkSurface)
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(2) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(76.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(DarkSurface)
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(DarkSurface)
        )
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(DarkSurface)
            )
        }
    }
}
