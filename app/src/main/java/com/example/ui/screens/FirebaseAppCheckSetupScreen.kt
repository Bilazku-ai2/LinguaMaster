package com.example.ui.screens

import android.content.ClipData
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.ai.AppCheckSetupSnapshot
import com.example.domain.ai.DebugProviderInitStatus
import com.example.domain.ai.DebugTokenReadState
import com.example.domain.ai.DeviceRegistrationStatus
import com.example.ui.theme.LocalLinguaSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FirebaseAppCheckSetupScreen(
    snapshot: AppCheckSetupSnapshot,
    onRefreshToken: () -> Unit,
    onCopySuccessMessage: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val semantic = LocalLinguaSemanticColors.current

    var tokenRevealed by remember(snapshot.isDebugBuild, snapshot.debugToken) {
        mutableStateOf(false)
    }
    var copiedThisSession by remember(snapshot.debugToken) { mutableStateOf(false) }

    BackHandler(onBack = onBack)

    LaunchedEffect(Unit) {
        onRefreshToken()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header with Back button
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("app_check_setup_back")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Settings",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Firebase App Check Setup",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Personal Debug APK • ${snapshot.applicationId}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Confidentiality Warning (always prominent)
            item {
                Surface(
                    color = semantic.warningContainer,
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.warningText.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_check_confidential_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = "Confidentiality warning",
                            tint = semantic.warningText,
                            modifier = Modifier.size(22.dp)
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Confidential Debug Secret",
                                style = MaterialTheme.typography.titleSmall,
                                color = semantic.warningText
                            )
                            Text(
                                text = "This Firebase App Check Debug Token is sensitive like an API credential. " +
                                    "Do not share screenshots publicly, commit it to GitHub, include it in ZIP/APK files, " +
                                    "or expose it in release builds.",
                                style = MaterialTheme.typography.bodySmall,
                                color = semantic.warningText
                            )
                        }
                    }
                }
            }

            // Status Overview Card
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_check_status_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Security,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text("App Check & Provider Status", style = MaterialTheme.typography.titleMedium)
                        }

                        StatusRow(
                            label = "Firebase App Check",
                            value = snapshot.appCheckStatusLabel,
                            tag = "app_check_overall_status"
                        )

                        val debugInitText = when (snapshot.debugProviderStatus) {
                            DebugProviderInitStatus.INITIALIZED -> "Initialized (${snapshot.providerName})"
                            DebugProviderInitStatus.NOT_INITIALIZED -> "Not Initialized"
                            DebugProviderInitStatus.DISABLED_IN_RELEASE -> "Disabled in Release Build"
                            DebugProviderInitStatus.ERROR -> "Initialization Error"
                        }
                        StatusRow(
                            label = "Debug Provider",
                            value = debugInitText,
                            tag = "app_check_provider_status"
                        )

                        HorizontalDivider(color = semantic.divider)

                        val (regBadgeText, regContainer, regContent) = when (snapshot.registrationStatus) {
                            DeviceRegistrationStatus.CHECKING -> Triple(
                                "Checking Firebase registration...",
                                MaterialTheme.colorScheme.secondaryContainer,
                                MaterialTheme.colorScheme.onSecondaryContainer
                            )
                            DeviceRegistrationStatus.REGISTERED_VERIFIED -> Triple(
                                "Registered & Verified in Firebase Console",
                                semantic.verifiedContainer,
                                semantic.verifiedText
                            )
                            DeviceRegistrationStatus.NOT_REGISTERED -> Triple(
                                "Not Yet Registered in Firebase Console",
                                semantic.warningContainer,
                                semantic.warningText
                            )
                            DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED -> Triple(
                                "Unverified (Offline or Network Error)",
                                MaterialTheme.colorScheme.errorContainer,
                                MaterialTheme.colorScheme.onErrorContainer
                            )
                            DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE -> Triple(
                                "Unavailable in Release Build",
                                MaterialTheme.colorScheme.surfaceVariant,
                                MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Text("Device Registration Status", style = MaterialTheme.typography.labelLarge)
                        Surface(
                            color = regContainer,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_check_registration_status")
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = when (snapshot.registrationStatus) {
                                        DeviceRegistrationStatus.REGISTERED_VERIFIED -> Icons.Filled.CheckCircle
                                        DeviceRegistrationStatus.OFFLINE_OR_UNVERIFIED -> Icons.Filled.ErrorOutline
                                        DeviceRegistrationStatus.UNAVAILABLE_IN_RELEASE -> Icons.Filled.Lock
                                        else -> Icons.Filled.Warning
                                    },
                                    contentDescription = null,
                                    tint = regContent,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = regBadgeText,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = regContent
                                )
                            }
                        }

                        if (snapshot.registrationDetail.isNotBlank()) {
                            Text(
                                text = snapshot.registrationDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        HorizontalDivider(color = semantic.divider)

                        Text(
                            text = "Project: ${snapshot.projectId} • Package: ${snapshot.applicationId}\n" +
                                "Play Integrity Mandatory: No (Direct Debug APK Workflow)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Debug Secret Token Card (Strictly Debug-Only)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("app_check_token_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Firebase SDK Debug Token", style = MaterialTheme.typography.titleMedium)

                        Text(
                            text = snapshot.sdkMechanismExplanation,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        if (!snapshot.isDebugBuild ||
                            snapshot.tokenReadState == DebugTokenReadState.UNAVAILABLE_IN_RELEASE
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("release_mode_locked_notice")
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Locked in release build",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "Debug Provider and Debug Tokens are strictly disabled in release builds and cannot be viewed or copied.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            val tokenValue = snapshot.debugToken
                            when {
                                snapshot.tokenReadState == DebugTokenReadState.AVAILABLE &&
                                    !tokenValue.isNullOrBlank() -> {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                        shape = MaterialTheme.shapes.medium,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = if (tokenRevealed) {
                                                    "SDK-Persisted Debug Secret (Never share publicly):"
                                                } else {
                                                    "SDK-Persisted Debug Secret is ready (masked for privacy):"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )

                                            if (tokenRevealed) {
                                                SelectionContainer {
                                                    Text(
                                                        text = tokenValue,
                                                        style = MaterialTheme.typography.bodyMedium.copy(
                                                            fontFamily = FontFamily.Monospace,
                                                            fontWeight = FontWeight.SemiBold
                                                        ),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.testTag("debug_token_value")
                                                    )
                                                }
                                            } else {
                                                Text(
                                                    text = "••••••••-••••-••••-••••-••••••••••••",
                                                    style = MaterialTheme.typography.bodyMedium.copy(
                                                        fontFamily = FontFamily.Monospace
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.testTag("debug_token_masked")
                                                )
                                            }

                                            OutlinedButton(
                                                onClick = { tokenRevealed = !tokenRevealed },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .heightIn(min = 48.dp)
                                                    .testTag("reveal_debug_token_btn")
                                            ) {
                                                Icon(
                                                    imageVector = if (tokenRevealed) {
                                                        Icons.Filled.VisibilityOff
                                                    } else {
                                                        Icons.Filled.Visibility
                                                    },
                                                    contentDescription = null,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Spacer(Modifier.width(8.dp))
                                                Text(
                                                    if (tokenRevealed) {
                                                        "Hide Debug Token"
                                                    } else {
                                                        "I Understand Warning — Reveal Token"
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }

                                else -> {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        shape = MaterialTheme.shapes.medium,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("debug_token_error_state")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.ErrorOutline,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Text(
                                                text = snapshot.errorMessage
                                                    ?: "Debug token is not yet available from the SDK store. Tap Refresh / Retrieve Token.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer
                                            )
                                        }
                                    }
                                }
                            }

                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val canCopy = !tokenValue.isNullOrBlank() &&
                                    snapshot.tokenReadState == DebugTokenReadState.AVAILABLE &&
                                    !snapshot.isLoading

                                Button(
                                    onClick = {
                                        if (!tokenValue.isNullOrBlank()) {
                                            copySensitiveTokenToClipboard(context, tokenValue)
                                            copiedThisSession = true
                                            onCopySuccessMessage(
                                                "Debug token copied securely to clipboard."
                                            )
                                        }
                                    },
                                    enabled = canCopy,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("copy_debug_token_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (copiedThisSession) "Copied Token" else "Copy Debug Token")
                                }

                                OutlinedButton(
                                    onClick = onRefreshToken,
                                    enabled = !snapshot.isLoading,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("refresh_debug_token_btn")
                                ) {
                                    if (snapshot.isLoading) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(18.dp),
                                            strokeWidth = 2.dp
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Checking...")
                                    } else {
                                        Icon(
                                            imageVector = Icons.Filled.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Refresh / Retrieve Token")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Step-by-Step Firebase Console Instructions
            if (snapshot.isDebugBuild) {
                item {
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
                                text = "Registering This Device in Firebase Console",
                                style = MaterialTheme.typography.titleMedium
                            )
                            val steps = listOf(
                                "1. Tap Refresh / Retrieve Token above so Firebase's Debug Provider generates/loads its real device secret and tests server verification.",
                                "2. Tap Copy Debug Token (copies only the secret token; do not register any App Check JWT).",
                                "3. On your phone's browser, open Firebase Console → Project '${snapshot.projectId}' → Build → App Check → Apps.",
                                "4. Select the Android app '${snapshot.applicationId}', open ⋮ (More) → Manage debug tokens → Add debug token.",
                                "5. Paste your copied debug token, label the device (e.g. 'Personal Phone Debug'), and tap Save.",
                                "6. Return to LinguaMaster and tap Refresh / Retrieve Token. Registration stays 'Not Yet Registered' until you complete Firebase Console registration above (propagation can take up to 30 seconds)."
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
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun StatusRow(
    label: String,
    value: String,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(0.58f)
        )
    }
}

internal fun copySensitiveTokenToClipboard(context: Context, rawToken: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    val clip = ClipData.newPlainText("Firebase App Check Debug Token", rawToken)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        clip.description.extras = PersistableBundle().apply {
            putBoolean(ClipDescription.EXTRA_IS_SENSITIVE, true)
        }
    }
    clipboard.setPrimaryClip(clip)
}
