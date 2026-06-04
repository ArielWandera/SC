package com.sentecheck.v2.ui.onboarding.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import com.sentecheck.v2.ui.onboarding.OnboardingTopBar
import com.sentecheck.v2.ui.onboarding.OnboardingViewModel

@Composable
fun BatteryScreen(
    navController: NavController,
    viewModel: OnboardingViewModel
) {
    val context      = LocalContext.current
    val manufacturer = Build.MANUFACTURER.lowercase()

    val oemInstructions: String? = when {
        manufacturer.contains("samsung") -> stringResource(R.string.battery_samsung)
        manufacturer.contains("xiaomi") || manufacturer.contains("redmi") ->
            stringResource(R.string.battery_xiaomi)
        manufacturer.contains("tecno") || manufacturer.contains("infinix") ->
            stringResource(R.string.battery_tecno)
        else -> null
    }

    fun finish() {
        viewModel.completeOnboarding()
        navController.navigate(Screen.Home.route) {
            popUpTo(Screen.Welcome.route) { inclusive = true }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {

        OnboardingTopBar(
            currentStep = 5,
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
                text       = stringResource(R.string.battery_title),
                style      = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color      = MaterialTheme.colorScheme.primary
            )
            Text(
                text  = stringResource(R.string.battery_body),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // OEM-specific instructions if available
            if (oemInstructions != null) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Text(
                        text     = oemInstructions,
                        style    = MaterialTheme.typography.bodyMedium,
                        color    = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        }

        Column(
            modifier            = Modifier.navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS).apply {
                        data = Uri.parse("package:${context.packageName}")
                    }
                    context.startActivity(intent)
                    finish()
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.battery_action))
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(
                onClick  = { finish() },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(stringResource(R.string.skip))
            }
        }
    }
}
