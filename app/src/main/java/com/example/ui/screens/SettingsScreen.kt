package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.data.database.AvailableBundledPack
import com.example.data.database.entities.DownloadedDictionaryPackEntity
import com.example.data.preferences.LanguageDirection
import com.example.data.preferences.UserSettings
import com.example.data.repository.GoogleSignInHelper
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.CloudflareGatewayConfig
import com.example.domain.pronunciation.PronunciationState
import com.example.ui.theme.FontSizeOption
import com.example.ui.theme.LocalLinguaSemanticColors
import com.example.ui.theme.ThemeMode
import com.google.firebase.auth.FirebaseUser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: UserSettings,
    pronunciationState: PronunciationState,
    installedPacks: List<DownloadedDictionaryPackEntity>,
    availableBundledPacks: List<AvailableBundledPack>,
    currentUser: FirebaseUser?,
    syncInProgress: Boolean,
    onLoadBundledPacks: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onFontSizeChange: (FontSizeOption) -> Unit,
    onDefaultDirectionChange: (LanguageDirection) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onInstallBundledPack: (String) -> Unit,
    onImportPackJson: (String) -> Unit,
    onRemovePack: (String) -> Unit,
    onClearCache: () -> Unit,
    onSyncNow: () -> Unit,
    onOpenAppCheckSetup: () -> Unit = {},
    isGatewayConfigured: Boolean = CloudflareGatewayConfig().isGatewayEnabled,
    gatewayValidationError: String? = null,
    onAiProviderChange: (AiProviderSelection) -> Unit = {},
    signInInProgress: Boolean = false,
    signInError: String? = null,
    onGoogleSignIn: (() -> Unit)? = null,
    onGoogleSignOut: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val semantic = LocalLinguaSemanticColors.current

    var localSigningIn by remember { mutableStateOf(false) }
    var localAuthError by remember { mutableStateOf<String?>(null) }
    val isSigningIn = if (onGoogleSignIn != null) signInInProgress else localSigningIn
    val authError = if (onGoogleSignIn != null) signInError else localAuthError
    var fileReadError by remember { mutableStateOf<String?>(null) }

    val openPackDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            fileReadError = null
            val result = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }
            val json = result.getOrNull()
            if (json != null) {
                onImportPackJson(json)
            } else {
                fileReadError = "Unable to read the selected dictionary pack file."
            }
        }
    }

    LaunchedEffect(Unit) {
        onLoadBundledPacks()
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("settings_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Settings & Offline Lexicon",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Appearance: Theme & Font Size
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Appearance & Typography", style = MaterialTheme.typography.titleMedium)

                        Text("Theme Mode", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = settings.themeMode == mode,
                                    onClick = { onThemeModeChange(mode) },
                                    label = { Text(mode.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name.lowercase()}")
                                )
                            }
                        }

                        HorizontalDivider(color = semantic.divider)

                        Text("Reading Font Size", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FontSizeOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = settings.fontSizeOption == opt,
                                    onClick = { onFontSizeChange(opt) },
                                    label = { Text(opt.label) },
                                    modifier = Modifier.testTag("font_chip_${opt.name.lowercase()}")
                                )
                            }
                        }
                        Text(
                            text = "Preview: \"Malasakit\" — Deep empathy and selfless concern.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Language & Pronunciation
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Default Direction & Pronunciation", style = MaterialTheme.typography.titleMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LanguageDirection.entries.forEach { dir ->
                                FilterChip(
                                    selected = settings.defaultDirection == dir,
                                    onClick = { onDefaultDirectionChange(dir) },
                                    label = { Text(dir.label) }
                                )
                            }
                        }
                        HorizontalDivider(color = semantic.divider)
                        Text("Speech Playback Speed", style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0.75f to "Slow", 1.0f to "Normal", 1.25f to "Brisk").forEach { (rate, label) ->
                                FilterChip(
                                    selected = kotlin.math.abs(settings.ttsSpeechRate - rate) < 0.05f,
                                    onClick = { onSpeechRateChange(rate) },
                                    label = { Text("$label (${rate}x)") }
                                )
                            }
                        }
                        Text(
                            text = "Device Voices: English ${if (pronunciationState.englishVoiceAvailable) "Ready" else "Unavailable"} • Filipino/Tagalog ${if (pronunciationState.filipinoVoiceAvailable) "Ready" else "Unavailable"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // AI Provider Routing (Automatic vs Manual Gemini / Groq / OpenRouter)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("AI Translation Provider", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Automatic uses Gemini Firebase AI Logic first and falls back to Cloudflare AI Gateway (Groq → OpenRouter free routes) on eligible quota or transient errors.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AiProviderSelection.entries.forEach { option ->
                                FilterChip(
                                    selected = settings.aiProvider == option,
                                    onClick = { onAiProviderChange(option) },
                                    label = { Text(option.label) },
                                    modifier = Modifier.testTag("settings_ai_provider_chip_${option.id}")
                                )
                            }
                        }
                        Text(
                            text = "Active route: ${settings.aiProvider.shortDescription}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        val effectiveGatewayError = gatewayValidationError ?: if (!isGatewayConfigured) {
                            "Cloudflare AI Gateway URL is missing or invalid."
                        } else {
                            null
                        }
                        Text(
                            text = if (effectiveGatewayError == null) {
                                "Cloudflare AI Gateway: Ready via ${settings.cloudflareGatewayBaseUrl} (requires Google Sign-In + App Check)."
                            } else {
                                "Cloudflare AI Gateway error: $effectiveGatewayError"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (effectiveGatewayError == null) {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.testTag("settings_gateway_status")
                        )
                    }
                }
            }

            // Cloud Firestore Synchronization (Google Sign-In via Credential Manager)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.CloudDone, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Cloud Firestore Sync", style = MaterialTheme.typography.titleMedium)
                        }

                        if (currentUser == null) {
                            Text(
                                text = "Sign in with Google to synchronize your Favorites and Vocabulary Mastery Progress across devices. Offline dictionary lookup works without an account.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    if (onGoogleSignIn != null) {
                                        onGoogleSignIn()
                                    } else {
                                        localSigningIn = true
                                        localAuthError = null
                                        GoogleSignInHelper.onGoogleSignInClicked(
                                            context = context,
                                            credentialManager = credentialManager,
                                            onAuthSuccess = {
                                                localSigningIn = false
                                                onSyncNow()
                                            },
                                            onAuthError = { msg ->
                                                localSigningIn = false
                                                localAuthError = msg
                                            },
                                            scope = scope,
                                            onAuthCancelled = { msg ->
                                                localSigningIn = false
                                                localAuthError = msg
                                            }
                                        )
                                    }
                                },
                                enabled = !isSigningIn,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("google_sign_in_button")
                            ) {
                                if (isSigningIn) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Signing in...")
                                } else {
                                    Text("Sign in with Google")
                                }
                            }
                            authError?.let { err ->
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.testTag("google_sign_in_error")
                                )
                            }
                        } else {
                            Text(
                                text = "Signed in as ${currentUser.email ?: currentUser.displayName ?: currentUser.uid}",
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.testTag("signed_in_account_label")
                            )
                            if (settings.lastCloudSyncAt > 0L) {
                                val dateStr = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
                                    .format(Date(settings.lastCloudSyncAt))
                                Text(
                                    text = "Last synced: $dateStr",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onSyncNow,
                                    enabled = !syncInProgress,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (syncInProgress) "Syncing..." else "Sync Now")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (onGoogleSignOut != null) {
                                            onGoogleSignOut()
                                        } else {
                                            GoogleSignInHelper.signOut(credentialManager, scope)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("google_sign_out_button")
                                ) {
                                    Text("Sign Out")
                                }
                            }
                        }
                    }
                }
            }

            // Offline Dictionary Packs Management
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Offline Dictionary Packs",
                            style = MaterialTheme.typography.titleLarge,
                            modifier = Modifier.weight(1f).padding(end = 8.dp)
                        )
                        OutlinedButton(
                            onClick = { openPackDocumentLauncher.launch(arrayOf("application/json", "text/plain")) },
                            modifier = Modifier.testTag("import_pack_file_btn")
                        ) {
                            Icon(Icons.Filled.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Import JSON")
                        }
                    }
                    fileReadError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            items(installedPacks, key = { it.packId }) { pack ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${pack.name} (v${pack.version})",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Surface(color = semantic.verifiedContainer, shape = MaterialTheme.shapes.extraSmall) {
                                Text(
                                    text = "${pack.entryCount} entries",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = semantic.verifiedText,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${pack.languageDirection} • ${pack.sourceAttribution}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = "License: ${pack.licenseInfo} • SHA-256: ${pack.checksumSha256.take(12)}…",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!pack.isBundled) {
                            OutlinedButton(
                                onClick = { onRemovePack(pack.packId) },
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text("Remove Pack")
                            }
                        }
                    }
                }
            }

            val notYetInstalled = availableBundledPacks.filter { avail ->
                installedPacks.none { it.packId == avail.packId && it.version == avail.version }
            }
            if (notYetInstalled.isNotEmpty()) {
                item {
                    Text(
                        text = "Available Expansion Packs (Ready Offline)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                items(notYetInstalled, key = { it.packId }) { pack ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, semantic.divider)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "${pack.name} v${pack.version}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "${pack.sourceAttribution} • ${pack.entryCount} entries • ${pack.licenseInfo}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = { onInstallBundledPack(pack.assetFileName) },
                                modifier = Modifier.testTag("install_pack_${pack.packId}")
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Install Pack")
                            }
                        }
                    }
                }
            }

            // Cache, Privacy & App Info
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider),
                    modifier = Modifier.testTag("privacy_security_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = onClearCache,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("clear_cache_btn")
                        ) {
                            Icon(Icons.Filled.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Clear Search History & AI Cache")
                        }

                        HorizontalDivider(color = semantic.divider)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Privacy & Security", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "Offline dictionary entries, favorites, history, and study progress are stored locally on your device in Room. Online AI requests use Firebase AI Logic protected by Firebase App Check without embedded API keys. Cloud sync is strictly opt-in via Google Sign-In.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (BuildConfig.DEBUG) {
                                    OutlinedButton(
                                        onClick = onOpenAppCheckSetup,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 6.dp)
                                            .testTag("open_app_check_setup_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Security,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text("Firebase App Check Diagnostics")
                                    }
                                } else {
                                    Text(
                                        text = "App Check Verification: Release build protection active (debug token tools disabled).",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = semantic.divider)

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text("LinguaMaster v1.0", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "English–Tagalog Master Dictionary • Orthography and lexical references aligned with Komisyon sa Wikang Filipino (KWF) standards.",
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
