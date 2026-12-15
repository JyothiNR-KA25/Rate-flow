package com.rateflow.presentation.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Rule
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.rateflow.presentation.RateFlowUiState
import com.rateflow.theme.RateFlowSpacing

@Composable
fun OnboardingScreen(
    state: RateFlowUiState,
    onOpenNotificationSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    onContinue: () -> Unit,
) {
    Box(Modifier.fillMaxSize().padding(RateFlowSpacing.large), contentAlignment = Alignment.Center) {
        Column(Modifier.widthIn(max = 720.dp)) {
            Surface(
                color = MaterialTheme.colorScheme.primary,
                shape = MaterialTheme.shapes.medium,
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.Rule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(12.dp).size(28.dp),
                )
            }
            Spacer(Modifier.height(RateFlowSpacing.large))
            Text("RateFlow", style = MaterialTheme.typography.displaySmall)
            Text(
                "Local approval workflow for newly generated rate messages",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(RateFlowSpacing.xLarge))
            OnboardingPoint(Icons.Outlined.NotificationsActive, "Observe selected conversations", "Android reads only available WhatsApp notification metadata after you grant access.")
            HorizontalDivider(Modifier.padding(vertical = RateFlowSpacing.medium))
            OnboardingPoint(Icons.Outlined.VerifiedUser, "Review every generated message", "Nothing is approved automatically, and demonstration records can never be handed to WhatsApp.")
            HorizontalDivider(Modifier.padding(vertical = RateFlowSpacing.medium))
            OnboardingPoint(Icons.Outlined.Lock, "Keep processing local", "No backend, cloud synchronization, telemetry, or external AI service is used.")
            Spacer(Modifier.height(RateFlowSpacing.xLarge))

            if (state.platformCapabilities.supportsNotificationAccess) {
                Text(
                    if (state.platformCapabilities.notificationAccessGranted) {
                        "Notification access granted"
                    } else {
                        "Notification access is required for Android monitoring"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(RateFlowSpacing.small))
                Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.small)) {
                    if (!state.platformCapabilities.notificationAccessGranted) {
                        Button(onClick = onOpenNotificationSettings) { Text("Grant notification access") }
                    }
                    OutlinedButton(onClick = onRefreshStatus) { Text("Refresh status") }
                }
                Spacer(Modifier.height(RateFlowSpacing.large))
            } else {
                Text(
                    state.platformCapabilities.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(RateFlowSpacing.large))
            }

            Button(
                onClick = onContinue,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Continue to RateFlow")
            }
        }
    }
}

@Composable
private fun OnboardingPoint(icon: ImageVector, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(RateFlowSpacing.xSmall))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}