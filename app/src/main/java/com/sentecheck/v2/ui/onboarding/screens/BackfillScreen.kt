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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import androidx.work.WorkInfo
import com.sentecheck.v2.R
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.onboarding.BackfillLimit
import com.sentecheck.v2.ui.onboarding.OnboardingTopBar
import com.sentecheck.v2.ui.onboarding.OnboardingViewModel
import com.sentecheck.v2.worker.BackfillWorker

@Composable
fun BackfillScreen(
    navController: NavController,
    viewModel: OnboardingViewModel
) {
    val selectedLimit by viewModel.selectedLimit.collectAsState()
    val workInfo      by viewModel.backfillWorkInfo.collectAsStateWithLifecycle(null)

    val isRunning  = workInfo?.state == WorkInfo.State.RUNNING ||
                     workInfo?.state == WorkInfo.State.ENQUEUED
    val isComplete = workInfo?.state == WorkInfo.State.SUCCEEDED

    val found    = workInfo?.progress?.getInt(BackfillWorker.KEY_FOUND, 0)    ?: 0
    val inserted = workInfo?.progress?.getInt(BackfillWorker.KEY_INSERTED, 0) ?: 0
    val finalInserted = workInfo?.outputData?.getInt(BackfillWorker.KEY_INSERTED, inserted) ?: inserted

    Column(modifier = Modifier.fillMaxSize()) {

        OnboardingTopBar(
            currentStep = 4,
            onBack      = { if (!isRunning) navController.popBackStack() }
        )

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text       = stringResource(R.string.backfill_title),
                style      = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color      = MaterialTheme.colorScheme.primary
            )

            when {
                isComplete -> {
                    Text(
                        text  = stringResource(R.string.backfill_done, finalInserted),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                isRunning -> {
                    Text(
                        text  = stringResource(R.string.backfill_progress, inserted, found),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    if (found > 0) {
                        LinearProgressIndicator(
                            progress    = { inserted.toFloat() / found },
                            modifier    = Modifier.fillMaxWidth()
                        )
                    } else {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }
                }
                else -> {
                    Text(
                        text  = stringResource(R.string.backfill_body),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))

                    BackfillLimit.entries.forEach { limit ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier          = Modifier.fillMaxWidth()
                        ) {
                            RadioButton(
                                selected = selectedLimit == limit,
                                onClick  = { viewModel.selectBackfillLimit(limit) }
                            )
                            Text(
                                text  = limitLabel(limit),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.padding(start = 4.dp)
                            )
                        }
                    }
                }
            }
        }

        Column(modifier = Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
            when {
                isComplete -> {
                    Button(
                        onClick  = { navController.navigate(Screen.Battery.route) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.continue_label))
                    }
                }
                isRunning -> {
                    // No action while importing
                }
                else -> {
                    Button(
                        onClick  = { viewModel.startBackfill() },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(stringResource(R.string.backfill_start))
                    }
                }
            }
        }
    }
}

@Composable
private fun limitLabel(limit: BackfillLimit): String = when (limit) {
    BackfillLimit.LAST_100  -> stringResource(R.string.backfill_100)
    BackfillLimit.LAST_500  -> stringResource(R.string.backfill_500)
    BackfillLimit.LAST_1000 -> stringResource(R.string.backfill_1000)
    BackfillLimit.ALL       -> stringResource(R.string.backfill_all)
}
