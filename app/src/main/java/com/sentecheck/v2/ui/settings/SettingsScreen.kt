package com.sentecheck.v2.ui.settings

import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.sentecheck.v2.navigation.Screen
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController

@Composable
fun SettingsScreen(
    navController: NavController,
    vm: SettingsViewModel = viewModel()
) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current

    // Navigate to Welcome (clear back stack) once delete-all is complete
    LaunchedEffect(state.resetComplete) {
        if (state.resetComplete) {
            navController.navigate(Screen.Welcome.route) {
                popUpTo(0) { inclusive = true }
            }
        }
    }

    // Launch share chooser when exportIntent is ready
    val shareLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { vm.exportIntentConsumed() }

    LaunchedEffect(state.exportIntent) {
        state.exportIntent?.let { intent ->
            shareLauncher.launch(Intent.createChooser(intent, "Share CSV export"))
            vm.exportIntentConsumed()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = "Settings",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 8.dp)
        )

        // ---- Tools ----
        SectionHeader("Tools")

        OutlinedButton(
            onClick = { navController.navigate(Screen.Loans.route) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Loan Calculator") }

        Spacer(Modifier.height(4.dp))

        OutlinedButton(
            onClick = { navController.navigate(Screen.Backfill.route) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Import more SMS") }

        Divider(modifier = Modifier.padding(vertical = 12.dp))

        // ---- Organisation ----
        SectionHeader("Organisation")

        OutlinedButton(
            onClick = { navController.navigate(Screen.Categories.route) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Manage categories") }

        Spacer(Modifier.height(4.dp))

        OutlinedButton(
            onClick = { navController.navigate(Screen.MerchantsManage.route) },
            modifier = Modifier.fillMaxWidth()
        ) { Text("Manage merchant categories") }

        Divider(modifier = Modifier.padding(vertical = 12.dp))

        // ---- Data ----
        SectionHeader("Data")

        SettingToggleRow(
            title       = "Store original SMS text",
            subtitle    = "Lets you re-parse if message formats change",
            checked     = state.storeRawSms,
            onCheckedChange = { vm.setStoreRawSms(it) }
        )

        Spacer(Modifier.height(4.dp))
        RetentionDropdown(
            selected  = state.dataRetentionYears,
            onSelect  = { vm.setDataRetentionYears(it) }
        )

        Divider(modifier = Modifier.padding(vertical = 12.dp))

        // ---- Export ----
        SectionHeader("Export")

        Text(
            text = "Export all transactions to a CSV file.\n" +
                   "⚠ The file will be unencrypted. Delete it when done.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))

        if (state.isExporting) {
            CircularProgressIndicator()
        } else {
            OutlinedButton(
                onClick = { vm.onExportClicked() },
                modifier = Modifier.fillMaxWidth()
            ) { Text("Export to CSV") }
        }

        Divider(modifier = Modifier.padding(vertical = 12.dp))

        // ---- Privacy ----
        SectionHeader("Privacy")

        Text(
            text = "SenteCheck reads your SMS messages to detect mobile money " +
                   "transactions. All data is stored encrypted on your device. " +
                   "Nothing is transmitted to any server. SenteCheck has no " +
                   "internet access by design.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Divider(modifier = Modifier.padding(vertical = 12.dp))

        // ---- Danger zone ----
        SectionHeader("Danger zone")

        Text(
            text = "⚠ Uninstalling SenteCheck deletes all your transactions, loans, " +
                   "and data permanently. Export a CSV backup before uninstalling.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error
        )
        Spacer(Modifier.height(8.dp))

        OutlinedButton(
            onClick = { vm.onDeleteAllClicked() },
            modifier = Modifier.fillMaxWidth(),
            border = androidx.compose.foundation.BorderStroke(
                1.dp, MaterialTheme.colorScheme.error
            )
        ) {
            Text("Delete all my data", color = MaterialTheme.colorScheme.error)
        }

        Spacer(Modifier.height(80.dp))
    }

    // Export warning dialog
    if (state.showExportWarning) {
        AlertDialog(
            onDismissRequest = { vm.dismissExportWarning() },
            title = { Text("Export data?") },
            text = {
                Text(
                    "This file will be saved unencrypted and may be readable by " +
                    "other apps. Delete it when you no longer need it. Continue?"
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.confirmExport(context) }) { Text("Export") }
            },
            dismissButton = {
                TextButton(onClick = { vm.dismissExportWarning() }) { Text("Cancel") }
            }
        )
    }

    // Delete all confirm dialog
    if (state.showDeleteConfirm) {
        DeleteAllDialog(
            onDismiss = { vm.dismissDeleteConfirm() },
            onConfirm = { vm.confirmDeleteAll() }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 4.dp)
    )
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RetentionDropdown(selected: Int, onSelect: (Int) -> Unit) {
    val options = listOf(1, 2, 3, -1)  // -1 = Never
    val label = if (selected == -1) "Never" else "$selected year${if (selected > 1) "s" else ""}"
    var expanded by remember { mutableStateOf(false) }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Auto-delete transactions older than",
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.weight(0.7f)
        ) {
            OutlinedTextField(
                value = label,
                onValueChange = {},
                readOnly = true,
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
                modifier = Modifier.menuAnchor(),
                textStyle = MaterialTheme.typography.bodyMedium
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { opt ->
                    val optLabel = if (opt == -1) "Never" else "$opt year${if (opt > 1) "s" else ""}"
                    DropdownMenuItem(
                        text = { Text(optLabel) },
                        onClick = { onSelect(opt); expanded = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun DeleteAllDialog(onDismiss: () -> Unit, onConfirm: () -> Unit) {
    var typedWord by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete everything?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "This permanently removes all transactions, merchants, people, " +
                    "loans, and settings. The app will reset to first launch. " +
                    "This cannot be undone."
                )
                androidx.compose.material3.OutlinedTextField(
                    value = typedWord,
                    onValueChange = { typedWord = it },
                    label = { Text("Type DELETE to confirm") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                enabled = typedWord == "DELETE"
            ) {
                Text("Delete everything", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
