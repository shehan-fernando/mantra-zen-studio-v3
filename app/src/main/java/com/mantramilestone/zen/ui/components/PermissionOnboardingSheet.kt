package com.mantramilestone.zen.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mantramilestone.zen.ui.theme.EmeraldSafe
import com.mantramilestone.zen.zen.ZenPermissionStatus

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PermissionOnboardingSheet(
    permissions: ZenPermissionStatus,
    onDismiss: () -> Unit,
    onRequestDnd: () -> Unit,
    onRequestNotificationListener: () -> Unit,
    onRequestPhonePermissions: () -> Unit,
    onRequestNotificationPostPermission: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Set Up Zen Protection",
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = "Grant these 3 permissions once so Zen Mode can silence distractions while keeping Truecaller as your default Call Screening app.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            PermissionRowCard(
                title = "1. Do Not Disturb Access",
                description = "Silences all rings, vibrations, and popups during Zen Mode and restores your settings on exit.",
                granted = permissions.dndAccess,
                actionLabel = "Grant DND",
                onAction = onRequestDnd
            )

            PermissionRowCard(
                title = "2. Notification Access (WhatsApp)",
                description = "Allows WhatsApp calls from your chosen contact to ring while muting all other WhatsApp calls and alerts.",
                granted = permissions.notificationListener,
                actionLabel = "Enable Access",
                onAction = onRequestNotificationListener
            )

            PermissionRowCard(
                title = "3. Phone State & Call Log",
                description = "Detects when your allowed contact calls on the normal cellular line so DND lifts only for them.",
                granted = permissions.phoneAndCallLog,
                actionLabel = "Allow",
                onAction = onRequestPhonePermissions
            )

            if (!permissions.postNotifications) {
                PermissionRowCard(
                    title = "4. Zen Status Notification (Optional)",
                    description = "Shows a quiet notification with a quick Exit Zen Mode button while chanting.",
                    granted = false,
                    actionLabel = "Allow",
                    onAction = onRequestNotificationPostPermission
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(if (permissions.allCoreGranted) "Close" else "Skip for Now")
                }

                if (permissions.allCoreGranted) {
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Done")
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PermissionRowCard(
    title: String,
    description: String,
    granted: Boolean,
    actionLabel: String,
    onAction: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = if (granted) {
                        Icons.Outlined.CheckCircle
                    } else {
                        Icons.Outlined.RadioButtonUnchecked
                    },
                    contentDescription = if (granted) "Granted" else "Not granted",
                    tint = if (granted) EmeraldSafe else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = if (granted) "Granted" else "Required",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) EmeraldSafe else MaterialTheme.colorScheme.primary
                )
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (!granted) {
                FilledTonalButton(
                    onClick = onAction,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
