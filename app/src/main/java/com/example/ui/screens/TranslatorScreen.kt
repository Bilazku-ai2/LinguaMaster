package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.preferences.LanguageDirection
import com.example.domain.ai.AiProviderSelection
import com.example.domain.ai.CloudflareGatewayConfig
import com.example.domain.search.DictionaryWordComparison
import com.example.domain.translation.StructuredTranslationResult
import com.example.domain.translation.TranslationRegister
import com.example.ui.AsyncUiState
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.DirectionSwitchBar
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SourceProvenanceBadge
import com.example.ui.theme.LocalLinguaSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TranslatorScreen(
    inputText: String,
    contextHint: String,
    direction: LanguageDirection,
    register: TranslationRegister,
    translationState: AsyncUiState<StructuredTranslationResult>,
    isOnline: Boolean,
    comparisons: List<DictionaryWordComparison> = emptyList(),
    activeHistoryId: Long? = null,
    isActiveSaved: Boolean = false,
    onInputChange: (String) -> Unit,
    onContextHintChange: (String) -> Unit,
    onFlipDirection: () -> Unit,
    onRegisterChange: (TranslationRegister) -> Unit,
    onTranslate: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onToggleSaved: (Long, Boolean) -> Unit = { _, _ -> },
    onOpenDictionaryEntry: (String) -> Unit = {},
    aiProvider: AiProviderSelection = AiProviderSelection.AUTOMATIC,
    isGatewayConfigured: Boolean = CloudflareGatewayConfig().isGatewayEnabled,
    gatewayValidationError: String? = null,
    onAiProviderChange: (AiProviderSelection) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current

    val samplePrompts = remember(direction) {
        if (direction == LanguageDirection.EN_TO_TL) {
            listOf(
                "Could you please explain this calmly so everyone understands?",
                "Break a leg on your presentation tomorrow!",
                "I will visit my grandmother in the province next week."
            )
        } else {
            listOf(
                "Kumakain na po ba kayo ng hapunan kasama ng pamilya?",
                "Bayanihan ang nagpapatibay sa aming komunidad.",
                "Ingat ka sa biyahe at mag-text ka pagdating mo."
            )
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .testTag("translator_lazy_column"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(
                            text = "AI Contextual Translator",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "6-stage meaning, grammar & naturalness engine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OnlineStatusBadge(isOnline = isOnline)
                }
            }

            item {
                DirectionSwitchBar(
                    direction = direction,
                    onFlip = onFlipDirection,
                    testTag = "translator_direction_switch"
                )
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TranslationRegister.entries.forEach { option ->
                        FilterChip(
                            selected = register == option,
                            onClick = { onRegisterChange(option) },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_input"),
                    label = {
                        Text(
                            if (direction == LanguageDirection.EN_TO_TL)
                                "Enter English sentence, paragraph, or idiom"
                            else
                                "Ilagay ang pangungusap o talata sa Filipino"
                        )
                    },
                    minLines = 3,
                    maxLines = 7,
                    trailingIcon = {
                        if (inputText.isNotBlank()) {
                            IconButton(onClick = { onInputChange("") }, modifier = Modifier.size(48.dp)) {
                                Icon(Icons.Filled.Clear, contentDescription = "Clear text")
                            }
                        }
                    },
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                OutlinedTextField(
                    value = contextHint,
                    onValueChange = onContextHintChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Optional context (e.g., speaking to an elder, business email)") },
                    singleLine = true,
                    shape = MaterialTheme.shapes.small
                )
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    samplePrompts.forEach { sample ->
                        AssistChip(
                            onClick = { onInputChange(sample) },
                            label = {
                                Text(
                                    sample.take(36) + if (sample.length > 36) "…" else "",
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                        )
                    }
                }
            }

            item {
                Button(
                    onClick = onTranslate,
                    enabled = translationState !is AsyncUiState.Loading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .testTag("translate_submit_button")
                ) {
                    if (translationState is AsyncUiState.Loading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Running 6-Stage Verification...")
                    } else {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Translate with Context Analysis")
                    }
                }
            }

            when (translationState) {
                is AsyncUiState.Error -> {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = translationState.message,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    }
                }

                is AsyncUiState.Success -> {
                    item {
                        TranslationResultCard(
                            result = translationState.data,
                            modelNote = translationState.note,
                            targetLangCode = direction.targetLang,
                            directionLabel = direction.label,
                            comparisons = comparisons,
                            activeHistoryId = activeHistoryId,
                            isSaved = isActiveSaved,
                            onSpeak = onSpeak,
                            onToggleSaved = onToggleSaved,
                            onOpenDictionaryEntry = onOpenDictionaryEntry
                        )
                    }
                }

                else -> Unit
            }

            item {
                Card(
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
                                modifier = Modifier.testTag("translator_gateway_error")
                            )
                        }
                    }
                }
            }

            item {
                AccuracyDisclaimerBanner()
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranslationResultCard(
    result: StructuredTranslationResult,
    modelNote: String?,
    targetLangCode: String,
    directionLabel: String,
    comparisons: List<DictionaryWordComparison>,
    activeHistoryId: Long?,
    isSaved: Boolean,
    onSpeak: (String, String) -> Unit,
    onToggleSaved: (Long, Boolean) -> Unit,
    onOpenDictionaryEntry: (String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var showPipelineDetails by remember { mutableStateOf(false) }
    var copiedFeedback by remember(result.translatedText) { mutableStateOf(false) }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.accentGold.copy(alpha = 0.6f))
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
                SourceProvenanceBadge(isVerifiedDictionary = false, label = "AI-Generated Translation")
                val isUncertain = !result.confidenceLevel.equals("High", ignoreCase = true)
                Surface(
                    color = if (isUncertain) semantic.warningContainer else MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.extraSmall
                ) {
                    Text(
                        text = if (isUncertain) {
                            "Needs Context • ${result.confidenceLevel}"
                        } else {
                            "Confidence: ${result.confidenceLevel}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isUncertain) semantic.warningText else MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            // 1. Original text
            Column {
                Text(
                    text = "1. Original Text (${result.detectedLanguage})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = result.originalText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            HorizontalDivider(color = semantic.divider)

            // 2. Natural translation
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "2. Natural Translation (${result.targetLanguage})",
                        style = MaterialTheme.typography.labelMedium,
                        color = semantic.accentGold
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = result.translatedText,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.testTag("translation_result_text")
                    )
                }
                IconButton(
                    onClick = { onSpeak(result.translatedText, targetLangCode) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Speak translated text",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(result.translatedText))
                        copiedFeedback = true
                    },
                    modifier = Modifier.testTag("translator_copy_btn")
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (copiedFeedback) "Copied" else "Copy")
                }
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(
                                Intent.EXTRA_TEXT,
                                "${result.originalText}\n\nTranslation ($directionLabel):\n${result.translatedText}"
                            )
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Share Translation"))
                        }
                    },
                    modifier = Modifier.testTag("translator_share_btn")
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                if (activeHistoryId != null) {
                    OutlinedButton(
                        onClick = { onToggleSaved(activeHistoryId, !isSaved) },
                        modifier = Modifier.testTag("translator_save_btn")
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(if (isSaved) "Saved" else "Save")
                    }
                }
            }

            if (comparisons.isNotEmpty()) {
                Surface(
                    color = semantic.verifiedContainer.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.verifiedText.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_dictionary_comparison")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Verified Offline Dictionary Word Comparison",
                            style = MaterialTheme.typography.labelLarge,
                            color = semantic.verifiedText
                        )
                        comparisons.forEach { cmp ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        if (cmp.entryId.isNotBlank()) onOpenDictionaryEntry(cmp.entryId)
                                    }
                                    .padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${cmp.headword} (${cmp.partOfSpeech})",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = cmp.verifiedMeaning,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.End,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Context & ambiguity warning
            val contextWarningText = result.ambiguityWarning ?: if (!result.confidenceLevel.equals("High", ignoreCase = true)) {
                "This translation needs more context; compare alternative translations and register notes below."
            } else {
                null
            }
            if (!contextWarningText.isNullOrBlank()) {
                Surface(
                    color = semantic.warningContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translator_ambiguity_warning")
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Filled.Warning,
                            contentDescription = "Context and ambiguity warning",
                            tint = semantic.warningText,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Context / Ambiguity Note: $contextWarningText",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.warningText
                        )
                    }
                }
            }

            // 3. Literal translation
            if (result.literalTranslation.isNotBlank()) {
                Column {
                    Text(
                        text = "3. Literal Translation",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = result.literalTranslation,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            // 4. Explanation of meaning
            Column {
                Text(
                    text = "4. Explanation of Meaning & Context",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = result.explanationOfMeaning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            // 5. Important vocabulary
            if (result.importantVocabulary.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "5. Important Vocabulary",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    result.importantVocabulary.forEach { v ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = "${v.term} → ${v.equivalent}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (v.note.isNotBlank()) {
                                    Text(
                                        text = v.note,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Grammar notes
            if (result.grammarNotes.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "6. Grammar Notes",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    result.grammarNotes.forEach { note ->
                        Text(text = "• $note", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            // 7. Alternative translations
            if (result.alternativeTranslations.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "7. Alternative Translations",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    result.alternativeTranslations.forEach { alt ->
                        Text(text = "• $alt", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }

            if (result.referenceSources.isNotEmpty()) {
                Text(
                    text = "Linguistic Basis: ${result.referenceSources.joinToString("; ")}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // 6-stage pipeline disclosure
            TextButton(
                onClick = { showPipelineDetails = !showPipelineDetails },
                modifier = Modifier.testTag("toggle_pipeline_checks")
            ) {
                Icon(
                    imageVector = if (showPipelineDetails) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null
                )
                Spacer(Modifier.width(6.dp))
                Text("6-Stage Accuracy Verification Log")
            }

            AnimatedVisibility(visible = showPipelineDetails) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                    shape = MaterialTheme.shapes.small
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val stages = listOf(
                            "A. Language ID" to result.pipelineStages.languageIdentification,
                            "B. Context Analysis" to result.pipelineStages.contextAnalysis,
                            "C. Meaning Preservation" to result.pipelineStages.meaningPreservation,
                            "D. Grammar Validation" to result.pipelineStages.grammarValidation,
                            "E. Naturalness" to result.pipelineStages.naturalnessAssessment,
                            "F. Consistency Check" to result.pipelineStages.consistencyValidation
                        )
                        stages.forEach { (title, desc) ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = semantic.verifiedText,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "$title: $desc",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                        }
                    }
                }
            }

            if (!modelNote.isNullOrBlank()) {
                Text(
                    text = modelNote,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
