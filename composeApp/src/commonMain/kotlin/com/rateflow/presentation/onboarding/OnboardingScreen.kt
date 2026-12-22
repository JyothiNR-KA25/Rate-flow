package com.rateflow.presentation.onboarding

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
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
import com.rateflow.presentation.components.WrappingRow
import com.rateflow.theme.RateFlowSpacing
import com.rateflow.theme.rateFlowPagePadding

@Composable
fun OnboardingScreen(
    state: RateFlowUiState,
    onOpenNotificationSettings: () -> Unit,
    onRefreshStatus: () -> Unit,
    onContinue: () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding()) {
        val pagePadding = rateFlowPagePadding(maxWidth)
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .verticalScroll(rememberScrollState())
                .padding(pagePadding),
        ) {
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
                "Review generated rate messages before sending",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(RateFlowSpacing.xLarge))
            OnboardingPoint(Icons.Outlined.NotificationsActive, "Read selected notifications", "Choose which WhatsApp sources RateFlow may process.")
            HorizontalDivider(Modifier.padding(vertical = RateFlowSpacing.medium))
            OnboardingPoint(Icons.Outlined.VerifiedUser, "Approve every message", "Nothing opens in WhatsApp without your review.")
            HorizontalDivider(Modifier.padding(vertical = RateFlowSpacing.medium))
            OnboardingPoint(Icons.Outlined.Lock, "Keep data local", "No cloud service, analytics, or external AI.")
            Spacer(Modifier.height(RateFlowSpacing.xLarge))

            if (state.platformCapabilities.supportsNotificationAccess) {
                Text(
                    if (state.platformCapabilities.notificationAccessGranted) {
                        "Notification access granted"
                    } else {
                        "Notification access is required"
                    },
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(RateFlowSpacing.small))
                WrappingRow {
                    if (!state.platformCapabilities.notificationAccessGranted) {
                        Button(onClick = onOpenNotificationSettings) { Text("Open access settings") }
                    }
                    OutlinedButton(onClick = onRefreshStatus) { Text("Refresh") }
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
}

@Composable
private fun OnboardingPoint(icon: ImageVector, title: String, detail: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(RateFlowSpacing.medium), verticalAlignment = Alignment.Top) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(24.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(RateFlowSpacing.xSmall))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}