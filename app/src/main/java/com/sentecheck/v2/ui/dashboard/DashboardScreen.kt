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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.sentecheck.v2.domain.model.MonthSummary
import com.sentecheck.v2.domain.model.RankedSpender
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.theme.CategoryBetting
import com.sentecheck.v2.ui.theme.CategoryBusiness
import com.sentecheck.v2.ui.theme.CategoryEntertainment
import com.sentecheck.v2.ui.theme.CategoryFood
import com.sentecheck.v2.ui.theme.CategoryOther
import com.sentecheck.v2.ui.theme.CategoryShopping
import com.sentecheck.v2.ui.theme.CategoryTransport
import com.sentecheck.v2.ui.theme.CategoryUtilities
import com.sentecheck.v2.ui.theme.DarkSurface
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen
import com.sentecheck.v2.ui.theme.TextSecondaryDark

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

        // ── Fixed header: month nav + settings icon ──────────────────────────
        DashboardHeader(
            monthLabel   = state.summary?.monthLabel
                ?: Formatters.monthLabel(state.currentMonthKey),
            canGoBack    = state.canGoBack,
            canGoForward = state.canGoForward,
            onBack       = { vm.goToPreviousMonth() },
            onForward    = { vm.goToNextMonth() },
            onSettings   = { navController.navigate(Screen.Settings.route) }
        )

        // ── Scrollable content ────────────────────────────────────────────────
        LazyColumn(
            modifier            = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding      = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                state.summary?.let { SummarySection(it) }
            }

            val spenders = when (state.filter) {
                DashboardFilter.IN -> emptyList()
                else               -> state.rankedSpenders.take(5)
            }

            if (spenders.isEmpty()) {
                item { EmptySpenders() }
            } else {
                item {
                    Text(
                        text  = "Where your money went",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                items(
                    items = spenders,
                    key   = { it.merchantId }
                ) { spender ->
                    RankedSpenderRow(
                        spender      = spender,
                        rank         = spenders.indexOf(spender) + 1,
                        totalOut     = state.summary?.totalOut ?: 0L,
                        onClick      = {
                            if (spender.aggregateType == null) {
                                navController.navigate(Screen.MerchantDetail.route(spender.merchantId))
                            }
                        }
                    )
                }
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
    onBack:       () -> Unit,
    onForward:    () -> Unit,
    onSettings:   () -> Unit
) {
    Row(
        modifier            = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment   = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Back arrow — hidden (not just disabled) when at earliest month
        IconButton(onClick = onBack, enabled = canGoBack) {
            Icon(
                Icons.Filled.KeyboardArrowLeft,
                contentDescription = "Previous month",
                tint = if (canGoBack) MaterialTheme.colorScheme.onSurface
                       else Color.Transparent
            )
        }

        Text(
            text       = monthLabel,
            style      = MaterialTheme.typography.titleLarge,
            color      = MaterialTheme.colorScheme.onSurface,
            modifier   = Modifier.clickable { /* TODO: open month picker */ }
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            // Forward arrow — remove completely when on current month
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

// ── Summary section ───────────────────────────────────────────────────────────

@Composable
private fun SummarySection(summary: MonthSummary) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // Row 1: IN + OUT equal width
        Row(
            modifier            = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SummaryCard(
                label  = "MONEY IN",
                amount = Formatters.formatCompact(summary.totalIn),
                color  = PositiveGreen,
                modifier = Modifier.weight(1f)
            )
            SummaryCard(
                label  = "MONEY OUT",
                amount = Formatters.formatCompact(summary.totalOut),
                color  = NegativeRed,
                modifier = Modifier.weight(1f)
            )
        }
        // Row 2: NET full width, larger
        SummaryCard(
            label    = "NET",
            amount   = Formatters.formatCompact(summary.net),
            color    = if (summary.net >= 0) GoldAccent else NegativeRed,
            modifier = Modifier.fillMaxWidth(),
            heroSize = true
        )
    }
}

@Composable
private fun SummaryCard(
    label:    String,
    amount:   String,
    color:    Color,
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

// ── Ranked spenders ───────────────────────────────────────────────────────────

@Composable
private fun RankedSpenderRow(
    spender:  RankedSpender,
    rank:     Int,
    totalOut: Long,
    onClick:  () -> Unit
) {
    val catColor = categoryColor(spender.category)
    val pct = if (totalOut > 0) (spender.amount * 100L / totalOut).toInt() else 0

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(6.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rank number: 01, 02…
        Text(
            text     = "%02d".format(rank),
            style    = MaterialTheme.typography.labelSmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(24.dp)
        )

        Spacer(Modifier.width(8.dp))

        // Category colour dot
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(catColor)
        )

        Spacer(Modifier.width(10.dp))

        // Merchant name
        Text(
            text     = spender.name,
            style    = MaterialTheme.typography.bodyMedium,
            color    = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1
        )

        Spacer(Modifier.width(8.dp))

        // Amount + percentage
        Column(horizontalAlignment = Alignment.End) {
            Text(
                text       = Formatters.formatCompact(spender.amount),
                style      = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color      = NegativeRed
            )
            Text(
                text  = "$pct%",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

// ── Shared utilities ──────────────────────────────────────────────────────────

@Composable
fun CategoryPill(category: String) {
    val color = categoryColor(category)
    Surface(
        shape    = RoundedCornerShape(50),
        color    = color.copy(alpha = 0.15f),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Text(
            text     = category.lowercase().replaceFirstChar { it.uppercase() },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style    = MaterialTheme.typography.labelSmall,
            color    = color
        )
    }
}

fun categoryColor(category: String): Color = when (category.uppercase()) {
    "BETTING"       -> CategoryBetting
    "FOOD"          -> CategoryFood
    "TRANSPORT"     -> CategoryTransport
    "UTILITIES"     -> CategoryUtilities
    "SHOPPING"      -> CategoryShopping
    "ENTERTAINMENT" -> CategoryEntertainment
    "BUSINESS"      -> CategoryBusiness
    else            -> CategoryOther
}

@Composable
private fun EmptySpenders() {
    Box(
        modifier = Modifier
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
private fun DashboardSkeleton() {
    Column(
        modifier            = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header skeleton
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(DarkSurface)
        )
        // IN + OUT row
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
        // NET
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(DarkSurface)
        )
        // List rows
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
