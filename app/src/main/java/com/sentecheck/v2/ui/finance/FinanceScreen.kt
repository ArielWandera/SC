package com.sentecheck.v2.ui.finance

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.theme.GoldAccent

@Composable
fun FinanceScreen(navController: NavController) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Text(
            text       = "Finance",
            style      = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(24.dp))

        FinanceCard(
            icon        = Icons.Filled.BarChart,
            title       = "Spending",
            description = "Where your money goes each month — categories, patterns and top days",
            onClick     = { navController.navigate(Screen.Insights.deepLink(tab = 2)) }
        )
        Spacer(Modifier.height(12.dp))
        FinanceCard(
            icon        = Icons.Filled.CreditCard,
            title       = "Loans",
            description = "Active loans, repayment tracking and loan calculator",
            onClick     = { navController.navigate(Screen.Loans.route) }
        )
        Spacer(Modifier.height(12.dp))
        FinanceCard(
            icon        = Icons.Filled.Savings,
            title       = "Budget",
            description = "Set a monthly spending limit and track how close you are",
            onClick     = { navController.navigate(Screen.Budget.route) }
        )
        Spacer(Modifier.height(12.dp))
        FinanceCard(
            icon        = Icons.Filled.Lightbulb,
            title       = "Insights",
            description = "Fee optimiser, bundle efficiency and balance gap detection",
            onClick     = { navController.navigate(Screen.Insights.deepLink(tab = 0)) }
        )
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun FinanceCard(
    icon:        ImageVector,
    title:       String,
    description: String,
    onClick:     () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = null,
            tint               = GoldAccent,
            modifier           = Modifier.size(36.dp)
        )
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text       = title,
                style      = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text  = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector        = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint               = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier           = Modifier.size(20.dp)
        )
    }
}
