package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.domain.ai.AppCheckDebugTokenManager
import com.example.domain.ai.AppCheckSetupSnapshot
import com.example.domain.ai.DeviceRegistrationStatus
import com.example.domain.ai.SavedTokenComparison
import com.example.ui.theme.LocalLinguaSemanticColors
import java.text.DateFormat
import java.util.Date

@Composable
internal fun RestoreExistingDebugTokenCard(
    snapshot: AppCheckSetupSnapshot,
    savedTokenInput: String,
    onSavedTokenInputChange: (String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    var inputVisible by remember { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.divider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_check_restore_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Restore Existing Debug Token",
                style = MaterialTheme.typography.titleMedium
            )

            Surface(
                color = semantic.warningContainer,
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, semantic.warningText.copy(alpha = 0.4f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restore_not_supported_notice")
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        tint = semantic.warningText,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "SDK Limitation: Runtime Restore Not Supported",
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.warningText
                        )
                        Text(
                            text = snapshot.restoreSupportExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.warningText
                        )
                    }
                }
            }

            OutlinedTextField(
                value = savedTokenInput,
                onValueChange = onSavedTokenInputChange,
                label = { Text("Saved Debug Token (UUID Check / Compare)") },
                placeholder = { Text("xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx") },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                visualTransformation = if (inputVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                trailingIcon = {
                    IconButton(
                        onClick = { inputVisible = !inputVisible },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("toggle_restore_token_visibility_btn")
                    ) {
                        Icon(
                            imageVector = if (inputVisible) {
                                Icons.Filled.VisibilityOff
                            } else {
                                Icons.Filled.Visibility
                            },
                            contentDescription = if (inputVisible) {
                                "Hide entered debug token"
                            } else {
                                "Show entered debug token"
                            }
                        )
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("restore_debug_token_input")
            )

            val comparison = AppCheckDebugTokenManager.compareSavedTokenWithActive(
                savedTokenInput = savedTokenInput,
                activeToken = snapshot.debugToken
            )
            if (comparison != SavedTokenComparison.Blank) {
                val (statusText, containerColor, contentColor) = when (comparison) {
                    SavedTokenComparison.MatchesActiveToken -> Triple(
                        "Matches the active SDK Debug Token on this installation. You do not need to re-register it.",
                        semantic.verifiedContainer,
                        semantic.verifiedText
                    )
                    SavedTokenComparison.DiffersFromActiveToken -> Triple(
                        "Valid UUID, but differs from this installation's active SDK token. " +
                            "Because ${snapshot.sdkVersionLabel} does not expose a supported public runtime restore API, " +
                            "register the active token shown above in Firebase Console instead.",
                        semantic.warningContainer,
                        semantic.warningText
                    )
                    SavedTokenComparison.InvalidUuidFormat -> Triple(
                        "Invalid format: Firebase App Check Debug Tokens use standard UUID format (8-4-4-4-12 hex characters).",
                        MaterialTheme.colorScheme.errorContainer,
                        MaterialTheme.colorScheme.onErrorContainer
                    )
                    SavedTokenComparison.ActiveTokenUnavailable -> Triple(
                        "Valid UUID format. Tap 'Retrieve Current Token' above to compare it against this installation's active token.",
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SavedTokenComparison.Blank -> Triple(
                        "",
                        MaterialTheme.colorScheme.surfaceVariant,
                        MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    color = containerColor,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restore_token_comparison_status")
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppCheckConnectionTestCard(
    snapshot: AppCheckSetupSnapshot,
    onTestConnection: () -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.divider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_check_connection_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Test Firebase App Check Connection",
                style = MaterialTheme.typography.titleMedium
            )
            Text(
                text = "Verifies whether Firebase App Check servers accept the current installation's active token. " +
                    "This tests exchange only and does not regenerate your Debug Token.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = onTestConnection,
                enabled = !snapshot.isLoading,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("test_app_check_connection_btn")
            ) {
                if (snapshot.isLoading && snapshot.isTestingConnection) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Testing Connection...")
                } else {
                    Icon(
                        imageVector = Icons.Filled.NetworkCheck,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Test Firebase App Check Connection")
                }
            }

            if (snapshot.lastCheckedAtMillis != null) {
                val formattedTime = remember(snapshot.lastCheckedAtMillis) {
                    DateFormat.getTimeInstance(DateFormat.MEDIUM)
                        .format(Date(snapshot.lastCheckedAtMillis))
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.testTag("app_check_last_checked")
                ) {
                    Icon(
                        imageVector = if (snapshot.registrationStatus == DeviceRegistrationStatus.REGISTERED_VERIFIED) {
                            Icons.Filled.CheckCircle
                        } else {
                            Icons.Filled.ErrorOutline
                        },
                        contentDescription = null,
                        tint = if (snapshot.registrationStatus == DeviceRegistrationStatus.REGISTERED_VERIFIED) {
                            semantic.verifiedText
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Last checked at $formattedTime",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
internal fun AppCheckDiagnosticsInstructionsCard(snapshot: AppCheckSetupSnapshot) {
    val semantic = LocalLinguaSemanticColors.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.divider),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("app_check_instructions_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Token Lifecycle & Registration Guide",
                style = MaterialTheme.typography.titleMedium
            )

            val activeSummary = when (snapshot.registrationStatus) {
                DeviceRegistrationStatus.REGISTERED_VERIFIED ->
                    "Current state: Active SDK token is present (not restored) and registered & verified in Firebase Console."
                DeviceRegistrationStatus.NOT_REGISTERED ->
                    "Current state: Active SDK token is present (not restored), but NOT yet registered in Firebase Console."
                DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED ->
                    "Current state: Active SDK token registration could not be verified online."
                DeviceRegistrationStatus.CHECKING ->
                    "Current state: Waiting for token retrieval or connection test."
                DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE ->
                    "Current state: Debug tokens are disabled in release builds."
            }
            Text(
                text = activeSummary,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )

            val steps = listOf(
                "1. Tap 'Retrieve Current Token' to inspect this installation's active SDK Debug Token (this never regenerates the token).",
                "2. Tap 'Copy Debug Token' to copy the secret using sensitive-clipboard protection and save it in a password manager.",
                "3. Register in Firebase Console → Project '${snapshot.projectId}' → Build → App Check → Apps → '${snapshot.applicationId}' → Manage debug tokens → Add debug token.",
                "4. Tap 'Test Firebase App Check Connection' to verify Firebase accepts the token (propagation may take up to 30 seconds).",
                "5. Reinstall tip: Update the APK in place without uninstalling when possible to keep this token. After a full uninstall/reinstall, Firebase SDK 20.0.0 generates a new installation token because runtime restore is not supported by the public Android Debug SDK—retrieve and register the new token in Firebase Console."
            )
            steps.forEach { step ->
                Text(
                    text = step,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
