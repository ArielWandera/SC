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
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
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

@Composable
fun DashboardScreen(
    navController: NavController,
    vm: DashboardViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()

    if (state.isLoading && state.summary == null) {
        DashboardSkeleton()
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            MonthSelector(
                label = state.summary?.monthLabel
                    ?: Formatters.monthLabel(state.currentMonthKey),
                canGoBack = state.canGoBack,
                canGoForward = state.canGoForward,
                onBack = { vm.goToPreviousMonth() },
                onForward = { vm.goToNextMonth() }
            )
        }

        item {
            state.summary?.let { SummaryCard(it) }
        }

        item {
            FilterRow(
                selected = state.filter,
                onSelect = { vm.setFilter(it) }
            )
        }

        if (state.rankedSpenders.isEmpty()) {
            item {
                EmptySpenders()
            }
        } else {
            val spenders = when (state.filter) {
                DashboardFilter.IN  -> emptyList()
                else                -> state.rankedSpenders
            }
            if (spenders.isEmpty() && state.filter == DashboardFilter.IN) {
                item { EmptySpenders() }
            } else {
                item {
                    Text(
                        text = "Top spending",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                items(
                    items = spenders,
                    key = { it.merchantId }
                ) { spender ->
                    RankedSpenderRow(
                        spender = spender,
                        rank = spenders.indexOf(spender) + 1,
                        onClick = {
                            navController.navigate(Screen.MerchantDetail.route(spender.merchantId))
                        }
                    )
                }
            }
        }

        item { Spacer(Modifier.height(80.dp)) } // bottom nav clearance
    }
}

@Composable
private fun MonthSelector(
    label: String,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        IconButton(onClick = onBack, enabled = canGoBack) {
            Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
        }
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        IconButton(onClick = onForward, enabled = canGoForward) {
            Icon(Icons.Filled.KeyboardArrowRight, contentDescription = "Next month")
        }
    }
}

@Composable
private fun SummaryCard(summary: MonthSummary) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            SummaryItem(
                label = "IN",
                amount = Formatters.formatCompact(summary.totalIn),
                color = Color(0xFF2E7D32)
            )
            SummaryItem(
                label = "OUT",
                amount = Formatters.formatCompact(summary.totalOut),
                color = MaterialTheme.colorScheme.error
            )
            SummaryItem(
                label = "NET",
                amount = Formatters.formatCompact(summary.net),
                color = if (summary.net >= 0) Color(0xFF2E7D32)
                        else MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun SummaryItem(label: String, amount: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = amount,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun FilterRow(
    selected: DashboardFilter,
    onSelect: (DashboardFilter) -> Unit
) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        DashboardFilter.entries.forEach { filter ->
            FilterChip(
                selected = selected == filter,
                onClick = { onSelect(filter) },
                label = { Text(filter.name) }
            )
        }
    }
}

@Composable
private fun RankedSpenderRow(
    spender: RankedSpender,
    rank: Int,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Rank badge
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(categoryColor(spender.category).copy(alpha = 0.2f)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "$rank",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = categoryColor(spender.category)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = spender.name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium
            )
            CategoryPill(spender.category)
        }

        Text(
            text = Formatters.formatCompact(spender.amount),
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Composable
fun CategoryPill(category: String) {
    val color = categoryColor(category)
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.15f),
        modifier = Modifier.padding(top = 2.dp)
    ) {
        Text(
            text = category.lowercase().replaceFirstChar { it.uppercase() },
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            style = MaterialTheme.typography.labelSmall,
            color = color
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
        Text(
            text = "No spending data for this month yet.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun DashboardSkeleton() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        repeat(4) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (it == 1) 100.dp else 56.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            )
        }
    }
}
