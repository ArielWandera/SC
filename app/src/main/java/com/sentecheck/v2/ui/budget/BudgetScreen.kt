package com.sentecheck.v2.ui.budget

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.sentecheck.v2.ui.common.Formatters
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NegativeRed
import com.sentecheck.v2.ui.theme.PositiveGreen

@Composable
fun BudgetScreen(navController: NavController, vm: BudgetViewModel) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    var limitInput by remember { mutableStateOf(if (state.limit > 0) state.limit.toString() else "") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { navController.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(
                text       = "Budget",
                style      = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text  = state.monthLabel,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(24.dp))

        // Spending summary card
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(20.dp)
        ) {
            Text("Spent this month", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text(
                text       = Formatters.formatAmount(state.totalSpent),
                style      = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color      = NegativeRed
            )

            if (state.limit > 0) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier              = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Limit: ${Formatters.formatAmount(state.limit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                    val remaining = state.limit - state.totalSpent
                    val remainColor = if (remaining >= 0) PositiveGreen else NegativeRed
                    Text(
                        text  = if (remaining >= 0) "${Formatters.formatAmount(remaining)} left"
                                else "${Formatters.formatAmount(-remaining)} over",
                        style = MaterialTheme.typography.bodySmall,
                        color = remainColor
                    )
                }
                Spacer(Modifier.height(8.dp))
                // Progress bar
                val barColor = when {
                    state.percentUsed >= 100 -> NegativeRed
                    state.percentUsed >= 80  -> GoldAccent
                    else                     -> PositiveGreen
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(state.percentUsed / 100f)
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text("${state.percentUsed}% of limit used",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Spacer(Modifier.height(24.dp))
        Text(
            text       = if (state.limit > 0) "Change monthly limit" else "Set a monthly limit",
            style      = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value         = limitInput,
            onValueChange = { limitInput = it.filter { c -> c.isDigit() } },
            modifier      = Modifier.fillMaxWidth(),
            label         = { Text("Monthly limit (UGX)") },
            keyboardOptions = KeyboardOptions(
                keyboardType = KeyboardType.Number,
                imeAction    = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(
                onDone = {
                    val v = limitInput.toLongOrNull() ?: return@KeyboardActions
                    vm.setLimit(v)
                }
            ),
            singleLine = true,
            shape      = RoundedCornerShape(12.dp)
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick  = { val v = limitInput.toLongOrNull(); if (v != null && v > 0) vm.setLimit(v) },
            modifier = Modifier.fillMaxWidth(),
            enabled  = limitInput.toLongOrNull()?.let { it > 0 } == true
        ) {
            Text(if (state.limit > 0) "Update limit" else "Set limit")
        }

        if (state.limit > 0) {
            Spacer(Modifier.height(8.dp))
            Button(
                onClick  = { vm.setLimit(0); limitInput = "" },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Remove limit")
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}
