package com.sentecheck.v2.ui.onboarding.screens

import android.app.Activity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.sentecheck.v2.R
import com.sentecheck.v2.navigation.Screen
import com.sentecheck.v2.ui.onboarding.OnboardingSection
import com.sentecheck.v2.ui.onboarding.OnboardingTopBar
import com.sentecheck.v2.ui.onboarding.OnboardingViewModel

@Composable
fun WelcomeScreen(
    navController: NavController,
    viewModel: OnboardingViewModel
) {
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {

        OnboardingTopBar(currentStep = 1, onBack = null)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // App name + tagline
            Column {
                Text(
                    text  = stringResource(R.string.welcome_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text  = stringResource(R.string.welcome_subtitle),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()

            Text(
                text  = stringResource(R.string.consent_heading),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )

            OnboardingSection(
                title = stringResource(R.string.consent_reads_title),
                body  = stringResource(R.string.consent_reads_body)
            )
            OnboardingSection(
                title = stringResource(R.string.consent_stores_title),
                body  = stringResource(R.string.consent_stores_body)
            )
            OnboardingSection(
                title = stringResource(R.string.consent_no_title),
                body  = stringResource(R.string.consent_no_body)
            )
            OnboardingSection(
                title = stringResource(R.string.consent_rights_title),
                body  = stringResource(R.string.consent_rights_body)
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Fixed bottom buttons
        Column(
            modifier = Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    viewModel.recordConsent()
                    navController.navigate(Screen.Permission.route)
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.consent_continue))
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick = { (context as? Activity)?.finish() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.consent_exit))
            }
        }
    }
}
