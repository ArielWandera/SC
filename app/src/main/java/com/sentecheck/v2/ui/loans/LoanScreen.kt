package com.sentecheck.v2.ui.loans

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import com.sentecheck.v2.domain.loan.AmortisationRow
import com.sentecheck.v2.domain.loan.LoanCalculator
import com.sentecheck.v2.domain.loan.LoanSchedule

@Composable
fun LoanScreen(
    navController: NavController,
    vm: LoanViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { vm.onAddClicked() }) {
                Icon(Icons.Filled.Add, contentDescription = "Add loan")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Text(
                text = "Loans",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )

            if (state.loans.isEmpty()) {
                EmptyLoans()
            } else {
                LazyColumn(
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        horizontal = 16.dp, vertical = 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.loans, key = { it.id }) { loan ->
                        LoanCard(
                            loan = loan,
                            onMarkPayment = { amount, note ->
                                vm.markPayment(loan.id, amount, note)
                            },
                            onDelete = { vm.deleteLoan(loan.id) }
                        )
                    }
                    item { Spacer(Modifier.height(80.dp)) }
                }
            }
        }

        if (state.showAddDialog) {
            AddLoanDialog(
                onDismiss = { vm.dismissAddDialog() },
                onConfirm = { draft -> vm.addLoan(draft) }
            )
        }
    }
}

@Composable
private fun LoanCard(
    loan: LoanUiModel,
    onMarkPayment: (amount: Long, note: String?) -> Unit,
    onDelete: () -> Unit
) {
    var scheduleExpanded by remember { mutableStateOf(false) }
    var showPaymentDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {

            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = loan.label,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (loan.sourceLabel != null) {
                            Text(
                                text = loan.sourceLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = "${loan.principal} · ${loan.rateLabel} ${loan.rateType} · ${loan.termLabel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loan.dueDateLabel != null) {
                        Text(
                            text = loan.dueDateLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (loan.isDueOverdue) MaterialTheme.colorScheme.error
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Key figures grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LoanFigure("Monthly", loan.monthlyPayment)
                LoanFigure("Interest", loan.totalInterest)
                LoanFigure("Total", loan.totalRepayable)
            }

            Spacer(Modifier.height(12.dp))
            Divider()
            Spacer(Modifier.height(8.dp))

            // Next 3 upcoming payments (always visible)
            val upcomingRows = loan.schedule.rows.take(3)
            Text(
                text = "Next payments",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            upcomingRows.forEach { row -> AmortisationRowItem(row) }

            // Full schedule (expandable)
            if (loan.schedule.rows.size > 3) {
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = { scheduleExpanded = !scheduleExpanded },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Icon(
                        imageVector = if (scheduleExpanded) Icons.Filled.KeyboardArrowUp
                                      else Icons.Filled.KeyboardArrowDown,
                        contentDescription = null
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (scheduleExpanded) "Hide full schedule"
                         else "Show full schedule (${loan.schedule.rows.size} months)")
                }

                AnimatedVisibility(visible = scheduleExpanded) {
                    Column {
                        // Header row
                        AmortisationHeader()
                        loan.schedule.rows.forEach { row -> AmortisationRowItem(row) }
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Divider()
            Spacer(Modifier.height(8.dp))

            // Action buttons
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = { showPaymentDialog = true }) {
                    Text("Mark payment")
                }
                TextButton(
                    onClick = { showDeleteDialog = true }
                ) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }

    if (showPaymentDialog) {
        MarkPaymentDialog(
            monthlyPayment = loan.schedule.monthlyPayment,
            onDismiss = { showPaymentDialog = false },
            onConfirm = { amount, note ->
                onMarkPayment(amount, note)
                showPaymentDialog = false
            }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Delete loan?") },
            text = {
                Text("\"${loan.label}\" and all its payment records will be permanently deleted.")
            },
            confirmButton = {
                TextButton(onClick = { onDelete(); showDeleteDialog = false }) {
                    Text("Delete", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LoanFigure(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun AmortisationHeader() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 4.dp, vertical = 4.dp)
    ) {
        Text("Mo", Modifier.width(28.dp), style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
        Text("Payment", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
        Text("Principal", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
        Text("Interest", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
        Text("Balance", Modifier.weight(1f), style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun AmortisationRowItem(row: AmortisationRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            "${row.month}",
            Modifier.width(28.dp),
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            formatK(row.payment),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            formatK(row.principal),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall
        )
        Text(
            formatK(row.interest),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            formatK(row.remaining),
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall
        )
    }
}

/** Compact UGX format for table cells: values ≥ 1000 shown as "1.2K" */
private fun formatK(amount: Long): String {
    return if (amount >= 1_000) "${"%.0f".format(amount / 1_000.0)}K"
    else "$amount"
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddLoanDialog(
    onDismiss: () -> Unit,
    onConfirm: (LoanDraft) -> Unit
) {
    var draft by remember { mutableStateOf(LoanDraft()) }
    var rateTypeExpanded by remember { mutableStateOf(false) }

    // Live preview schedule
    val preview: LoanSchedule? = remember(draft) {
        if (!draft.isValid) null
        else {
            val p = draft.principalRaw.filter { it.isDigit() }.toLong()
            val r = draft.ratePercent.toDouble() / 100.0
            val t = draft.termMonths.toInt()
            try {
                if (draft.rateType == "FLAT") LoanCalculator.flat(p, r, t)
                else LoanCalculator.reducing(p, r, t)
            } catch (_: Exception) { null }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add loan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {

                OutlinedTextField(
                    value = draft.label,
                    onValueChange = { draft = draft.copy(label = it) },
                    label = { Text("Label") },
                    placeholder = { Text("e.g. SACCO loan March") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = draft.principalRaw,
                    onValueChange = {
                        val digits = it.filter { c -> c.isDigit() }
                        draft = draft.copy(principalRaw = digits)
                    },
                    label = { Text("Principal") },
                    prefix = { Text("UGX ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = draft.ratePercent,
                        onValueChange = { draft = draft.copy(ratePercent = it) },
                        label = { Text("Rate %") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = draft.termMonths,
                        onValueChange = { draft = draft.copy(termMonths = it.filter { c -> c.isDigit() }) },
                        label = { Text("Months") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                ExposedDropdownMenuBox(
                    expanded = rateTypeExpanded,
                    onExpandedChange = { rateTypeExpanded = !rateTypeExpanded }
                ) {
                    OutlinedTextField(
                        value = draft.rateType.lowercase().replaceFirstChar { it.uppercase() },
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Rate type") },
                        trailingIcon = {
                            ExposedDropdownMenuDefaults.TrailingIcon(expanded = rateTypeExpanded)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor()
                    )
                    ExposedDropdownMenu(
                        expanded = rateTypeExpanded,
                        onDismissRequest = { rateTypeExpanded = false }
                    ) {
                        listOf("REDUCING", "FLAT").forEach { type ->
                            DropdownMenuItem(
                                text = { Text(type.lowercase().replaceFirstChar { it.uppercase() }) },
                                onClick = { draft = draft.copy(rateType = type); rateTypeExpanded = false }
                            )
                        }
                    }
                }

                // Live preview card
                if (preview != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer)
                            .padding(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PreviewRow("Monthly payment",
                                com.sentecheck.v2.ui.common.Formatters.formatAmount(preview.monthlyPayment))
                            PreviewRow("Total interest",
                                com.sentecheck.v2.ui.common.Formatters.formatAmount(preview.totalInterest))
                            PreviewRow("Total repayable",
                                com.sentecheck.v2.ui.common.Formatters.formatAmount(preview.totalRepayable))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(draft) },
                enabled = draft.isValid
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun PreviewRow(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f))
        Text(value, style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer)
    }
}

@Composable
private fun MarkPaymentDialog(
    monthlyPayment: Long,
    onDismiss: () -> Unit,
    onConfirm: (amount: Long, note: String?) -> Unit
) {
    var amountRaw by remember {
        mutableStateOf(monthlyPayment.toString())
    }
    var note by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mark payment made") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { amountRaw = it.filter { c -> c.isDigit() } },
                    label = { Text("Amount paid") },
                    prefix = { Text("UGX ") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    placeholder = { Text("e.g. partial, early payoff") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = amountRaw.toLongOrNull() ?: return@TextButton
                    if (amount > 0) onConfirm(amount, note.ifBlank { null })
                }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun EmptyLoans() {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "No loans tracked.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Tap + to add one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
