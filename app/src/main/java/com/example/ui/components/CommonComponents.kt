package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.preferences.LanguageDirection
import com.example.domain.ai.AiProviderSelection
import com.example.domain.pronunciation.PronunciationState
import com.example.ui.theme.LocalLinguaSemanticColors

@Composable
fun OnlineStatusBadge(
    isOnline: Boolean,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    val container = if (isOnline) semantic.verifiedContainer else MaterialTheme.colorScheme.surfaceVariant
    val content = if (isOnline) semantic.verifiedText else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        modifier = modifier,
        color = container,
        shape = MaterialTheme.shapes.small
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (isOnline) Icons.Filled.CloudDone else Icons.Filled.CloudOff,
                contentDescription = if (isOnline) "Online" else "Offline",
                tint = content,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (isOnline) "Online • AI Ready" else "Offline Mode",
                style = MaterialTheme.typography.labelMedium,
                color = content
            )
        }
    }
}

@Composable
fun SourceProvenanceBadge(
    isVerifiedDictionary: Boolean,
    label: String = if (isVerifiedDictionary) "Verified Offline Dictionary" else "AI-Generated Assistance",
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    val bg = if (isVerifiedDictionary) semantic.verifiedContainer else semantic.goldContainer
    val fg = if (isVerifiedDictionary) semantic.verifiedText else semantic.onGoldContainer
    val icon = if (isVerifiedDictionary) Icons.Filled.Verified else Icons.Filled.AutoAwesome

    Surface(
        modifier = modifier,
        color = bg,
        shape = MaterialTheme.shapes.extraSmall
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg
            )
        }
    }
}

@Composable
fun DirectionSwitchBar(
    direction: LanguageDirection,
    onFlip: () -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "direction_switch_button"
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, LocalLinguaSemanticColors.current.divider)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "SOURCE",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (direction == LanguageDirection.EN_TO_TL) "English" else "Filipino / Tagalog",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FilledTonalIconButton(
                onClick = onFlip,
                modifier = Modifier
                    .size(48.dp)
                    .testTag(testTag)
            ) {
                Icon(
                    imageVector = Icons.Filled.SwapHoriz,
                    contentDescription = "Switch language direction",
                    tint = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.End
            ) {
                Text(
                    text = "TARGET",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = if (direction == LanguageDirection.EN_TO_TL) "Filipino / Tagalog" else "English",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PronunciationControlBar(
    textToSpeak: String,
    languageCode: String,
    pronunciationState: PronunciationState,
    onPlay: (String, String) -> Unit,
    onStop: () -> Unit,
    onRepeat: () -> Unit,
    onSpeedSelected: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val isFilipino = languageCode.lowercase() in listOf("tl", "fil")
    val voiceAvailable = if (isFilipino) pronunciationState.filipinoVoiceAvailable else pronunciationState.englishVoiceAvailable
    val isCurrentlySpeakingThis = pronunciationState.isSpeaking && pronunciationState.activeText == textToSpeak

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, LocalLinguaSemanticColors.current.divider)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            if (isCurrentlySpeakingThis) onStop() else onPlay(textToSpeak, languageCode)
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tts_play_stop_button")
                    ) {
                        Icon(
                            imageVector = if (isCurrentlySpeakingThis) Icons.Filled.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isCurrentlySpeakingThis) "Stop pronunciation" else "Play pronunciation",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onRepeat,
                        enabled = pronunciationState.lastSpokenText.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tts_repeat_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Replay,
                            contentDescription = "Repeat pronunciation",
                            tint = MaterialTheme.colorScheme.secondary
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    Column {
                        Text(
                            text = if (isFilipino) "Filipino Pronunciation" else "English Pronunciation",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (voiceAvailable) "Voice ready • ${pronunciationState.speechRate}x"
                            else "Voice pack unavailable on device",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (voiceAvailable) MaterialTheme.colorScheme.onSurfaceVariant
                            else LocalLinguaSemanticColors.current.warningText
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0.75f to "Slow", 1.0f to "Normal", 1.25f to "Brisk").forEach { (rate, label) ->
                    val selected = kotlin.math.abs(pronunciationState.speechRate - rate) < 0.05f
                    FilterChip(
                        selected = selected,
                        onClick = { onSpeedSelected(rate) },
                        label = { Text("$label (${rate}x)") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                }
            }

            pronunciationState.statusMessage?.let { msg ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = LocalLinguaSemanticColors.current.warningText
                )
            }
        }
    }
}

@Composable
fun AccuracyDisclaimerBanner(
    text: String = "AI translations and grammar notes assist learning and reflect contextual probability—never treat automated scores as a 100% guarantee.",
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = semantic.goldContainer.copy(alpha = 0.65f),
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, semantic.accentGold.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Info,
                contentDescription = "Accuracy notice",
                tint = semantic.onGoldContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = semantic.onGoldContainer
            )
        }
    }
}

@Composable
fun EditorialEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
            shape = MaterialTheme.shapes.large
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .padding(16.dp)
                    .size(36.dp)
            )
        }
        Spacer(Modifier.height(14.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiProviderModeCard(
    aiProvider: AiProviderSelection,
    isGatewayConfigured: Boolean,
    gatewayValidationError: String?,
    onAiProviderChange: (AiProviderSelection) -> Unit,
    modifier: Modifier = Modifier,
    cardTestTag: String = "ai_provider_mode_card",
    gatewayErrorTestTag: String = "gateway_validation_error"
) {
    val semantic = LocalLinguaSemanticColors.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .testTag(cardTestTag),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, semantic.divider)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "AI Provider Mode",
                style = MaterialTheme.typography.titleSmall
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AiProviderSelection.entries.forEach { option ->
                    FilterChip(
                        selected = aiProvider == option,
                        onClick = { onAiProviderChange(option) },
                        label = { Text(option.label) },
                        modifier = Modifier.testTag("ai_provider_chip_${option.id}")
                    )
                }
            }
            Text(
                text = aiProvider.shortDescription,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            val effectiveGatewayError = gatewayValidationError ?: if (!isGatewayConfigured) {
                "Cloudflare AI Gateway URL is missing or invalid."
            } else {
                null
            }
            if (aiProvider.requiresCloudflareGateway && effectiveGatewayError != null) {
                Text(
                    text = effectiveGatewayError,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(gatewayErrorTestTag)
                )
            }
        }
    }
}
