package com.example.ui.screens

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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.OfflineBolt
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.CloudflareGatewayConfig
import com.example.domain.grammar.GrammarCheckResult
import com.example.domain.grammar.GrammarLanguage
import com.example.domain.grammar.IssueSeverity
import com.example.ui.AsyncUiState
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.AiProviderModeCard
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SourceProvenanceBadge
import com.example.ui.theme.LocalLinguaSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GrammarScreen(
    language: GrammarLanguage,
    inputSentence: String,
    grammarState: AsyncUiState<GrammarCheckResult>,
    isOnline: Boolean,
    onLanguageChange: (GrammarLanguage) -> Unit,
    onInputChange: (String) -> Unit,
    onInspectWithAi: () -> Unit,
    onRunOfflineCheck: () -> Unit,
    onSpeak: (String, String) -> Unit,
    aiProvider: AiProviderSelection = AiProviderSelection.AUTOMATIC,
    isGatewayConfigured: Boolean = CloudflareGatewayConfig().isGatewayEnabled,
    gatewayValidationError: String? = null,
    onAiProviderChange: (AiProviderSelection) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("grammar_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "grammar_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "Grammar Checker",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Separate English & Filipino rule inspection",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OnlineStatusBadge(isOnline = isOnline)
                }
            }

            item(key = "grammar_language") {
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    GrammarLanguage.entries.forEachIndexed { idx, lang ->
                        SegmentedButton(
                            selected = language == lang,
                            onClick = { onLanguageChange(lang) },
                            shape = SegmentedButtonDefaults.itemShape(
                                index = idx,
                                count = GrammarLanguage.entries.size
                            ),
                            modifier = Modifier.testTag("grammar_lang_${lang.code}")
                        ) {
                            Text(lang.label)
                        }
                    }
                }
            }

            item(key = "grammar_rules_info") {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = if (language == GrammarLanguage.ENGLISH) {
                            "Checks: subject-verb agreement, verb tenses, articles, pronouns, prepositions, sentence construction, singular/plural forms, punctuation, and spelling."
                        } else {
                            "Sinusuri: pangngalan, panghalip, pandiwa at aspekto, panlapi, pang-uri, pang-abay, pang-ukol, pangatnig, ayos ng pangungusap, wastong gamit ng salita (ng/nang, din/rin), at bantas. Pinapahalagahan ang lehitimong rehiyonal at kolokyal na Filipino."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            item(key = "grammar_input") {
                OutlinedTextField(
                    value = inputSentence,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grammar_input"),
                    label = {
                        Text(
                            if (language == GrammarLanguage.ENGLISH)
                                "Enter an English sentence to inspect"
                            else
                                "Ilagay ang pangungusap sa Filipino/Tagalog"
                        )
                    },
                    minLines = 3,
                    maxLines = 6,
                    trailingIcon = {
                        if (inputSentence.isNotBlank()) {
                            IconButton(onClick = { onInputChange("") }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear text")
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium
                )
            }

            item(key = "grammar_ai_provider") {
                AiProviderModeCard(
                    aiProvider = aiProvider,
                    isGatewayConfigured = isGatewayConfigured,
                    gatewayValidationError = gatewayValidationError,
                    onAiProviderChange = onAiProviderChange,
                    cardTestTag = "grammar_ai_provider_card",
                    gatewayErrorTestTag = "grammar_gateway_error"
                )
            }

            item(key = "grammar_actions") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onInspectWithAi,
                        enabled = grammarState !is AsyncUiState.Loading,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("grammar_ai_check_btn")
                    ) {
                        if (grammarState is AsyncUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Analyzing...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "AI Grammar Check",
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onRunOfflineCheck,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("grammar_offline_check_btn")
                    ) {
                        Icon(Icons.Filled.OfflineBolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Offline Rules",
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            when (grammarState) {
                is AsyncUiState.Error -> {
                    item(key = "grammar_error") {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = grammarState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is AsyncUiState.Success -> {
                    item(key = "grammar_success") {
                        GrammarResultCard(
                            result = grammarState.data,
                            note = grammarState.note,
                            onSpeak = onSpeak
                        )
                    }
                }

                else -> Unit
            }

            item(key = "grammar_disclaimer") {
                AccuracyDisclaimerBanner()
            }
            item(key = "grammar_bottom_spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GrammarResultCard(
    result: GrammarCheckResult,
    note: String?,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(
            1.dp,
            if (result.isGrammaticallyCorrect) semantic.verifiedText.copy(alpha = 0.5f)
            else semantic.accentGold.copy(alpha = 0.6f)
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourceProvenanceBadge(
                    isVerifiedDictionary = result.isOfflineHeuristicOnly,
                    label = if (result.isOfflineHeuristicOnly) "Offline Rule Engine" else "AI Grammar Inspector"
                )
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = result.registerLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // Original vs Corrected
            Column {
                Text(
                    text = "Original Sentence",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = result.originalSentence,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = semantic.divider)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Corrected Sentence",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (result.isGrammaticallyCorrect) semantic.verifiedText else MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = result.correctedSentence,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("grammar_corrected_sentence")
                    )
                }
                IconButton(
                    onClick = { onSpeak(result.correctedSentence, result.language.code) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Speak corrected sentence",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Findings distinguishing Grammar Error vs Stylistic Improvement vs Regional/Colloquial
            if (result.findings.isEmpty()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = null,
                        tint = semantic.verifiedText,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "No grammar errors found.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = semantic.verifiedText
                    )
                }
            } else {
                Text(
                    text = "Identified Findings (${result.findings.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                result.findings.forEach { finding ->
                    val badgeBg = when (finding.severity) {
                        IssueSeverity.GRAMMAR_ERROR -> MaterialTheme.colorScheme.errorContainer
                        IssueSeverity.STYLISTIC_IMPROVEMENT -> semantic.goldContainer
                        IssueSeverity.REGIONAL_OR_COLLOQUIAL -> semantic.verifiedContainer
                    }
                    val badgeFg = when (finding.severity) {
                        IssueSeverity.GRAMMAR_ERROR -> MaterialTheme.colorScheme.onErrorContainer
                        IssueSeverity.STYLISTIC_IMPROVEMENT -> semantic.onGoldContainer
                        IssueSeverity.REGIONAL_OR_COLLOQUIAL -> semantic.verifiedText
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = finding.category,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Surface(color = badgeBg, shape = MaterialTheme.shapes.extraSmall) {
                                    Text(
                                        text = finding.severity.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = badgeFg,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            if (finding.problematicSegment.isNotBlank()) {
                                Text(
                                    text = "Segment: \"${finding.problematicSegment}\"",
                                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = finding.explanation,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (finding.suggestion.isNotBlank()) {
                                Text(
                                    text = "Suggested: ${finding.suggestion}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = semantic.verifiedText
                                )
                            }
                        }
                    }
                }
            }

            if (result.suggestedImprovement.isNotBlank()) {
                Column {
                    Text(
                        text = "Suggested Natural Phrasing",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = result.suggestedImprovement,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Column {
                Text(
                    text = if (result.language == GrammarLanguage.ENGLISH) "Filipino / Tagalog Translation" else "English Translation",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = result.translationToOtherLanguage,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (result.referenceSources.isNotEmpty()) {
                Text(
                    text = "References: ${result.referenceSources.joinToString("; ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!note.isNullOrBlank()) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
