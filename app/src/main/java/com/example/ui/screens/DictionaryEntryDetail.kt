package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.WordDefinitionEntity
import com.example.domain.ai.OnlineDictionaryAssist
import com.example.domain.pronunciation.PronunciationState
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.PronunciationControlBar
import com.example.ui.components.SourceProvenanceBadge
import com.example.ui.theme.LocalLinguaSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun EntryDetailPane(
    entry: DictionaryEntryWithDetails,
    isFavorite: Boolean,
    savedFolder: String?,
    favoriteEntry: FavoriteWordEntity? = null,
    availableFolders: List<String> = listOf("General", "Core Verbs", "Cultural", "Academic", "Travel"),
    pronunciationState: PronunciationState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onUpdateFolder: (String) -> Unit,
    onUpdateNote: (String) -> Unit = {},
    onUpdateLearningStatus: (String) -> Unit = {},
    onCreateFolder: (String) -> Unit = {},
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    onRepeatSpeak: () -> Unit,
    onSpeechRateChange: (Float) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val pron = entry.pronunciations.firstOrNull()
    val sortedDefs = entry.definitions.sortedBy { it.senseNumber }
    val primarySense = sortedDefs.firstOrNull()
    val secondarySenses = sortedDefs.drop(1)
    var selectedFolder by remember(entry.entry.id, savedFolder) { mutableStateOf(savedFolder ?: "General") }
    var noteDraft by remember(entry.entry.id, favoriteEntry?.personalNote) {
        mutableStateOf(favoriteEntry?.personalNote.orEmpty())
    }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    Column(modifier = Modifier.fillMaxSize()) {
        // Pinned top navigation & provenance bar so Back & Favorite remain reachable on small phones
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (showBackButton) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("entry_detail_back")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to list")
                }
            }
            SourceProvenanceBadge(isVerifiedDictionary = true)
            IconButton(
                onClick = { onToggleFavorite(selectedFolder) },
                modifier = Modifier
                    .size(48.dp)
                    .testTag("entry_favorite_toggle")
            ) {
                Icon(
                    imageVector = if (isFavorite) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = if (isFavorite) "Remove favorite" else "Save favorite",
                    tint = if (isFavorite) semantic.accentGold else MaterialTheme.colorScheme.primary
                )
            }
        }
        HorizontalDivider(color = semantic.divider)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Headword header
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, semantic.divider)
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = entry.entry.headword,
                        style = MaterialTheme.typography.displayMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(4.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = "Part of speech: ${entry.entry.partOfSpeech}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = MaterialTheme.shapes.extraSmall
                        ) {
                            Text(
                                text = "Register: ${entry.entry.register}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableFolders.distinct().forEach { folder ->
                            AssistChip(
                                onClick = {
                                    selectedFolder = folder
                                    if (isFavorite) {
                                        onUpdateFolder(folder)
                                    }
                                },
                                label = {
                                    Text(
                                        if (selectedFolder == folder) "✓ $folder" else folder,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                }
                            )
                        }
                        AssistChip(
                            onClick = { showCreateFolderDialog = true },
                            label = { Text("+ Folder", style = MaterialTheme.typography.labelMedium) }
                        )
                    }

                    if (isFavorite && favoriteEntry != null) {
                        Spacer(Modifier.height(10.dp))
                        HorizontalDivider(color = semantic.divider)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Notebook Status & Personal Note",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val isLearned = favoriteEntry.learningStatus == FavoriteWordEntity.LEARNING_STATUS_LEARNED
                            FilterChip(
                                selected = !isLearned,
                                onClick = { onUpdateLearningStatus(FavoriteWordEntity.LEARNING_STATUS_STILL_LEARNING) },
                                label = { Text("Still Learning") }
                            )
                            FilterChip(
                                selected = isLearned,
                                onClick = { onUpdateLearningStatus(FavoriteWordEntity.LEARNING_STATUS_LEARNED) },
                                label = { Text("Learned") }
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = noteDraft,
                            onValueChange = { noteDraft = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("Add a personal memory cue or example note") },
                            minLines = 2,
                            maxLines = 4
                        )
                        Spacer(Modifier.height(6.dp))
                        OutlinedButton(onClick = { onUpdateNote(noteDraft) }) {
                            Text("Save Note")
                        }
                    }
                }
            }

            // Pronunciation Section
            SectionHeader(title = "Pronunciation")
            if (pron != null && (pron.syllabication.isNotBlank() || (pron.isIpaVerified && !pron.ipa.isNullOrBlank()))) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (pron.isIpaVerified && !pron.ipa.isNullOrBlank()) {
                                Surface(
                                    color = semantic.goldContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "IPA ${pron.ipa}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.onGoldContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            if (pron.syllabication.isNotBlank()) {
                                Text(
                                    text = "Syllabication: ${pron.syllabication}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterVertically)
                                )
                            }
                        }
                    }
                }
            }
            PronunciationControlBar(
                textToSpeak = entry.entry.headword,
                languageCode = entry.entry.language,
                pronunciationState = pronunciationState,
                onPlay = onSpeak,
                onStop = onStopSpeak,
                onRepeat = onRepeatSpeak,
                onSpeedSelected = onSpeechRateChange
            )

            // Main Meaning Section
            if (primarySense != null) {
                SectionHeader(title = "Main Meaning")
                SenseDetailCard(
                    entry = entry,
                    def = primarySense,
                    onSpeak = onSpeak
                )
            }

            // Other Meanings Section
            if (secondarySenses.isNotEmpty()) {
                SectionHeader(title = "Other Meanings")
                secondarySenses.forEach { def ->
                    SenseDetailCard(
                        entry = entry,
                        def = def,
                        onSpeak = onSpeak
                    )
                }
            }

            // Related Words, Inflections & Common Phrases Section
            if (entry.entry.relatedWords.isNotBlank() ||
                entry.entry.inflections.isNotBlank() ||
                entry.entry.commonPhrases.isNotBlank()
            ) {
                SectionHeader(title = "Related Words & Forms")
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (entry.entry.relatedWords.isNotBlank()) {
                            Text(
                                text = "Related words: ${entry.entry.relatedWords}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        if (entry.entry.inflections.isNotBlank()) {
                            Text(
                                text = "Forms & inflections: ${entry.entry.inflections}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        if (entry.entry.commonPhrases.isNotBlank()) {
                            Text(
                                text = "Common phrases: ${entry.entry.commonPhrases}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Usage Notes
            if (entry.usageNotes.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = semantic.goldContainer.copy(alpha = 0.45f)),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.accentGold.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Usage & Linguistic Notes",
                            style = MaterialTheme.typography.titleSmall,
                            color = semantic.onGoldContainer
                        )
                        entry.usageNotes.forEach { note ->
                            Text(
                                text = "${note.category}: ${note.noteText}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = semantic.onGoldContainer
                            )
                        }
                    }
                }
            }

            // Source attribution footer
            Text(
                text = "Verified Source: ${entry.entry.sourceAttribution} • Pack: ${entry.entry.packId}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("New Notebook Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = newFolderName.trim()
                        if (trimmed.isNotEmpty()) {
                            onCreateFolder(trimmed)
                            selectedFolder = trimmed
                            if (isFavorite) onUpdateFolder(trimmed)
                            newFolderName = ""
                            showCreateFolderDialog = false
                        }
                    }
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFolderDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp)
    )
}

@Composable
private fun SenseDetailCard(
    entry: DictionaryEntryWithDetails,
    def: WordDefinitionEntity,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val senseTranslations = entry.translations.filter { it.senseNumber == def.senseNumber }
    val senseAlternatives = senseTranslations.filter { !it.isPrimary }
    val senseExamples = entry.examples.filter { it.senseNumber == def.senseNumber }
    val senseSynonyms = entry.synonyms.filter { it.senseNumber == def.senseNumber }
    val senseAntonyms = entry.antonyms.filter { it.senseNumber == def.senseNumber }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.divider)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${def.senseNumber}. ${def.primaryTranslation}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = { onSpeak(def.primaryTranslation, entry.entry.targetLanguage) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.VolumeUp,
                        contentDescription = "Pronounce translation ${def.primaryTranslation}",
                        tint = semantic.accentGold
                    )
                }
            }

            Text(
                text = "Part of speech: ${def.partOfSpeech} • Register: ${def.registerLabel}",
                style = MaterialTheme.typography.labelMedium.copy(fontStyle = FontStyle.Italic),
                color = MaterialTheme.colorScheme.secondary
            )

            Text(
                text = def.definitionText,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (def.contextUsage.isNotBlank()) {
                Text(
                    text = "Context & usage: ${def.contextUsage}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (senseAlternatives.isNotEmpty()) {
                Text(
                    text = "Other equivalents: ${senseAlternatives.joinToString(", ") { it.translatedWord }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (senseExamples.isNotEmpty()) {
                Text(
                    text = "Example Sentences",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                senseExamples.forEach { ex ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = ex.sourceSentence,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { onSpeak(ex.sourceSentence, entry.entry.language) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Speak example sentence",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = ex.translatedSentence,
                                style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (senseSynonyms.isNotEmpty() || senseAntonyms.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (senseSynonyms.isNotEmpty()) {
                        Text(
                            text = "Synonyms: ${senseSynonyms.joinToString(", ") { it.word }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = semantic.verifiedText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (senseAntonyms.isNotEmpty()) {
                        Text(
                            text = "Antonyms: ${senseAntonyms.joinToString(", ") { it.word }}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OnlineWordAssistCard(
    assist: OnlineDictionaryAssist,
    note: String?,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val isUncertain = assist.needsContext || !assist.confidenceLevel.equals("High", ignoreCase = true)
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.accentGold)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SourceProvenanceBadge(isVerifiedDictionary = false, label = "AI-Generated Word Assist")
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = if (isUncertain) semantic.warningContainer else MaterialTheme.colorScheme.secondaryContainer,
                        shape = MaterialTheme.shapes.extraSmall
                    ) {
                        Text(
                            text = if (isUncertain) {
                                "Needs Context • ${assist.confidenceLevel}"
                            } else {
                                "Confidence: ${assist.confidenceLevel}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isUncertain) semantic.warningText else MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(
                        onClick = { onSpeak(assist.headword, assist.language) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Pronounce")
                    }
                }
            }
            Text(
                text = assist.headword,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.primary
            )
            if (assist.partOfSpeech.isNotBlank()) {
                Text(
                    text = assist.partOfSpeech,
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isUncertain || !assist.ambiguityNote.isNullOrBlank()) {
                Surface(
                    color = semantic.warningContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Context / Ambiguity Note: ${assist.ambiguityNote ?: "This AI-generated entry depends on sentence context; review all listed senses carefully."}",
                        style = MaterialTheme.typography.bodySmall,
                        color = semantic.warningText,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
            assist.senses.forEach { sense ->
                HorizontalDivider(color = semantic.divider)
                Text(
                    text = "${sense.senseNumber}. ${sense.translation} (${sense.register})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(text = sense.meaning, style = MaterialTheme.typography.bodyMedium)
                if (sense.exampleSource.isNotBlank()) {
                    Text(
                        text = "\"${sense.exampleSource}\" — ${sense.exampleTranslated}",
                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (assist.inflections.isNotBlank()) {
                Text(
                    text = "Forms: ${assist.inflections}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
            if (assist.usageNote.isNotBlank()) {
                Text(
                    text = "Note: ${assist.usageNote}",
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
            AccuracyDisclaimerBanner()
        }
    }
}
