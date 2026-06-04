package com.sentecheck.v2.ui.onboarding.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.sentecheck.v2.R
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.onboarding.OnboardingTopBar
import com.sentecheck.v2.ui.onboarding.OnboardingViewModel
import com.sentecheck.v2.ui.onboarding.SimLabel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimSetupScreen(
    navController: NavController,
    viewModel: OnboardingViewModel
) {
    val simLabels by viewModel.simLabels.collectAsState()
    val sims = viewModel.detectedSims

    // Track which dropdown is open
    val expandedMap = remember { mutableStateMapOf<Int, Boolean>() }

    Column(modifier = Modifier.fillMaxSize()) {

        OnboardingTopBar(
            currentStep = 3,
            onBack      = { navController.popBackStack() }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text       = stringResource(R.string.sim_setup_title),
                style      = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color      = MaterialTheme.colorScheme.primary
            )
            Text(
                text  = stringResource(R.string.sim_setup_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            sims.forEach { sim ->
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text  = stringResource(R.string.sim_slot_label, sim.slotIndex + 1),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        if (sim.carrierName.isNotBlank() && !sim.carrierName.startsWith("SIM ")) {
                            Text(
                                text  = sim.carrierName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))

                        val isExpanded = expandedMap[sim.slotIndex] ?: false
                        val currentLabel = simLabels[sim.slotIndex] ?: SimLabel.DATA_ONLY

                        ExposedDropdownMenuBox(
                            expanded        = isExpanded,
                            onExpandedChange = { expandedMap[sim.slotIndex] = it }
                        ) {
                            OutlinedTextField(
                                value           = currentLabel.displayName,
                                onValueChange   = {},
                                readOnly        = true,
                                trailingIcon    = { ExposedDropdownMenuDefaults.TrailingIcon(isExpanded) },
                                modifier        = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor()
                            )
                            ExposedDropdownMenu(
                                expanded        = isExpanded,
                                onDismissRequest = { expandedMap[sim.slotIndex] = false }
                            ) {
                                SimLabel.entries.forEach { label ->
                                    DropdownMenuItem(
                                        text    = { Text(label.displayName) },
                                        onClick = {
                                            viewModel.setSimLabel(sim.slotIndex, label)
                                            expandedMap[sim.slotIndex] = false
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Button(
                onClick = {
                    viewModel.saveSimProfiles()
                    navController.navigate(Screen.Backfill.route)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.continue_label))
            }
        }
    }
}
