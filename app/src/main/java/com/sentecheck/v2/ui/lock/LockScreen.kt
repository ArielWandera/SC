package com.sentecheck.v2.ui.lock

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sentecheck.v2.ui.theme.DarkSurface
import com.sentecheck.v2.ui.theme.GoldAccent
import com.sentecheck.v2.ui.theme.NearBlack
import com.sentecheck.v2.ui.theme.TextSecondaryDark

@Composable
fun LockScreen(onUnlockClicked: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "lockBg")
    val animX by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(9000, easing = LinearEasing), RepeatMode.Reverse
        ),
        label = "bgX"
    )
    val animY by transition.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(
            tween(7000, easing = LinearEasing), RepeatMode.Reverse
        ),
        label = "bgY"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(DarkSurface, NearBlack),
                    center = Offset(200f + 600f * animX, 100f + 800f * animY),
                    radius = 1400f
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top third — wordmark
            Spacer(Modifier.weight(1f))
            Text(
                text = "sente·check",
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Normal,
                fontSize = 22.sp,
                letterSpacing = 1.sp,
                color = GoldAccent
            )
            Spacer(Modifier.weight(1f))

            // Centre — unlock button
            Button(
                onClick = onUnlockClicked,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(28.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = GoldAccent,
                    contentColor   = NearBlack
                )
            ) {
                Text(
                    text       = "Unlock with Biometrics",
                    fontWeight = FontWeight.SemiBold,
                    fontSize   = 15.sp
                )
            }

            Spacer(Modifier.height(32.dp))

            // Bottom — privacy reminder
            Text(
                text      = "All data stays on your device",
                textAlign = TextAlign.Center,
                style     = MaterialTheme.typography.labelSmall,
                color     = TextSecondaryDark
            )
            Spacer(Modifier.height(48.dp))
        }
    }
}

@Composable
fun NoLockScreenWarning(onDismiss: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NearBlack),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.height(48.dp),
                tint = MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(24.dp))
            Text(
                text      = "No screen lock set",
                style     = MaterialTheme.typography.titleLarge,
                color     = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Your phone has no PIN, pattern, or fingerprint.\n" +
                       "Your financial data is unprotected.\n" +
                       "Set a lock screen in phone Settings.",
                style     = MaterialTheme.typography.bodyMedium,
                color     = TextSecondaryDark,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(32.dp))
            Button(
                onClick = onDismiss,
                shape   = RoundedCornerShape(28.dp),
                colors  = ButtonDefaults.buttonColors(
                    containerColor = GoldAccent,
                    contentColor   = NearBlack
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Continue anyway", fontWeight = FontWeight.SemiBold)
            }
        }
    }
}
