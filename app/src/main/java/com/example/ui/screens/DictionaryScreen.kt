package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AssistChip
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
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.preferences.LanguageDirection
import com.example.domain.ai.OnlineDictionaryAssist
import com.example.domain.pronunciation.PronunciationState
import com.example.ui.AsyncUiState
import com.example.ui.components.AccuracyDisclaimerBanner
import com.example.ui.components.DirectionSwitchBar
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.PronunciationControlBar
import com.example.ui.components.SourceProvenanceBadge
import com.example.ui.theme.LocalLinguaSemanticColors

@Composable
fun DictionaryScreen(
    searchQuery: String,
    direction: LanguageDirection,
    results: List<DictionaryEntryWithDetails>,
    suggestions: List<String>,
    selectedEntry: DictionaryEntryWithDetails?,
    favorites: List<FavoriteWordEntity>,
    isOnline: Boolean,
    onlineAssistState: AsyncUiState<OnlineDictionaryAssist>,
    pronunciationState: PronunciationState,
    onQueryChange: (String) -> Unit,
    onFlipDirection: () -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectEntry: (String) -> Unit,
    onClearSelectedEntry: () -> Unit,
    onToggleFavorite: (DictionaryEntryWithDetails, String) -> Unit,
    onUpdateFavoriteFolder: (String, String) -> Unit = { _, _ -> },
    onRequestOnlineAssist: () -> Unit,
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    onRepeatSpeak: () -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTwoPane = maxWidth >= 840.dp

        if (isTwoPane) {
            Row(modifier = Modifier.fillMaxSize()) {
                DictionaryListPane(
                    searchQuery = searchQuery,
                    direction = direction,
                    results = results,
                    suggestions = suggestions,
                    selectedEntryId = selectedEntry?.entry?.id,
                    isOnline = isOnline,
                    onlineAssistState = onlineAssistState,
                    onQueryChange = onQueryChange,
                    onFlipDirection = onFlipDirection,
                    onSubmitSearch = onSubmitSearch,
                    onSelectEntry = onSelectEntry,
                    onRequestOnlineAssist = onRequestOnlineAssist,
                    onSpeak = onSpeak,
                    modifier = Modifier
                        .weight(0.44f)
                        .fillMaxHeight()
                )
                HorizontalDivider(
                    modifier = Modifier
                        .fillMaxHeight()
                        .width(1.dp),
                    color = LocalLinguaSemanticColors.current.divider
                )
                Box(
                    modifier = Modifier
                        .weight(0.56f)
                        .fillMaxHeight()
                ) {
                    if (selectedEntry != null) {
                        val favEntry = favorites.firstOrNull { it.entryId == selectedEntry.entry.id }
                        EntryDetailPane(
                            entry = selectedEntry,
                            isFavorite = favEntry != null,
                            savedFolder = favEntry?.folderTag,
                            pronunciationState = pronunciationState,
                            showBackButton = false,
                            onBack = onClearSelectedEntry,
                            onToggleFavorite = { folder -> onToggleFavorite(selectedEntry, folder) },
                            onUpdateFolder = { folder -> onUpdateFavoriteFolder(selectedEntry.entry.id, folder) },
                            onSpeak = onSpeak,
                            onStopSpeak = onStopSpeak,
                            onRepeatSpeak = onRepeatSpeak,
                            onSpeechRateChange = onSpeechRateChange
                        )
                    } else {
                        EditorialEmptyState(
                            icon = Icons.AutoMirrored.Filled.MenuBook,
                            title = "Select a Dictionary Headword",
                            subtitle = "Choose any entry from the lexicon list to inspect verified senses, inflections, bilingual examples, and usage notes."
                        )
                    }
                }
            }
        } else {
            if (selectedEntry != null) {
                BackHandler { onClearSelectedEntry() }
                val favEntry = favorites.firstOrNull { it.entryId == selectedEntry.entry.id }
                EntryDetailPane(
                    entry = selectedEntry,
                    isFavorite = favEntry != null,
                    savedFolder = favEntry?.folderTag,
                    pronunciationState = pronunciationState,
                    showBackButton = true,
                    onBack = onClearSelectedEntry,
                    onToggleFavorite = { folder -> onToggleFavorite(selectedEntry, folder) },
                    onUpdateFolder = { folder -> onUpdateFavoriteFolder(selectedEntry.entry.id, folder) },
                    onSpeak = onSpeak,
                    onStopSpeak = onStopSpeak,
                    onRepeatSpeak = onRepeatSpeak,
                    onSpeechRateChange = onSpeechRateChange
                )
            } else {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    DictionaryListPane(
                        searchQuery = searchQuery,
                        direction = direction,
                        results = results,
                        suggestions = suggestions,
                        selectedEntryId = null,
                        isOnline = isOnline,
                        onlineAssistState = onlineAssistState,
                        onQueryChange = onQueryChange,
                        onFlipDirection = onFlipDirection,
                        onSubmitSearch = onSubmitSearch,
                        onSelectEntry = onSelectEntry,
                        onRequestOnlineAssist = onRequestOnlineAssist,
                        onSpeak = onSpeak,
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DictionaryListPane(
    searchQuery: String,
    direction: LanguageDirection,
    results: List<DictionaryEntryWithDetails>,
    suggestions: List<String>,
    selectedEntryId: String?,
    isOnline: Boolean,
    onlineAssistState: AsyncUiState<OnlineDictionaryAssist>,
    onQueryChange: (String) -> Unit,
    onFlipDirection: () -> Unit,
    onSubmitSearch: (String) -> Unit,
    onSelectEntry: (String) -> Unit,
    onRequestOnlineAssist: () -> Unit,
    onSpeak: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current

    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            DirectionSwitchBar(
                direction = direction,
                onFlip = onFlipDirection,
                testTag = "dict_direction_switch"
            )
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dict_search_input"),
                placeholder = {
                    Text(
                        if (direction == LanguageDirection.EN_TO_TL)
                            "Look up English headword or Tagalog equivalent..."
                        else
                            "Maghanap ng salitang Tagalog o katumbas sa Ingles..."
                    )
                },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotBlank()) {
                        IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(48.dp)) {
                            Icon(Icons.Filled.Clear, contentDescription = "Clear")
                        }
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(searchQuery) }),
                shape = MaterialTheme.shapes.medium
            )
        }

        if (searchQuery.isNotBlank() && suggestions.isNotEmpty()) {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    suggestions.take(5).forEach { s ->
                        AssistChip(onClick = { onSubmitSearch(s) }, label = { Text(s) })
                    }
                }
            }
        }

        if (results.isEmpty() && searchQuery.isNotBlank()) {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Word not found in the downloaded offline dictionary.",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("offline_not_found_message")
                        )
                        Text(
                            text = "LinguaMaster never fabricates offline entries. You can install additional offline dictionary packs in Settings or request online AI assistance when connected.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isOnline) {
                            Button(
                                onClick = onRequestOnlineAssist,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("online_ai_word_assist_btn")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ask AI Language Assistant (Online)")
                            }
                        } else {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = "Device is offline. Connect to the internet to use AI Language Assistant.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }
            }

            item {
                when (onlineAssistState) {
                    is AsyncUiState.Loading -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp))
                            Spacer(Modifier.width(10.dp))
                            Text("Consulting AI Language Assistant...")
                        }
                    }
                    is AsyncUiState.Error -> {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
                            shape = MaterialTheme.shapes.medium
                        ) {
                            Text(
                                text = onlineAssistState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                    is AsyncUiState.Success -> {
                        OnlineWordAssistCard(
                            assist = onlineAssistState.data,
                            note = onlineAssistState.note,
                            onSpeak = onSpeak
                        )
                    }
                    AsyncUiState.Idle -> Unit
                }
            }
        } else {
            items(results, key = { it.entry.id }) { item ->
                val isSelected = item.entry.id == selectedEntryId
                val sortedSenses = item.definitions.sortedBy { it.senseNumber }
                val primarySummary = sortedSenses.joinToString(" • ") {
                    "${it.senseNumber}. ${it.primaryTranslation}"
                }

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectEntry(item.entry.id) }
                        .testTag("dict_entry_card_${item.entry.id}"),
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        else MaterialTheme.colorScheme.surface
                    ),
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, if (isSelected) MaterialTheme.colorScheme.primary else semantic.divider)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = item.entry.headword,
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${sortedSenses.size} ${if (sortedSenses.size == 1) "sense" else "senses"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = semantic.accentGold
                            )
                        }
                        Text(
                            text = item.entry.partOfSpeech,
                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = primarySummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryDetailPane(
    entry: DictionaryEntryWithDetails,
    isFavorite: Boolean,
    savedFolder: String?,
    pronunciationState: PronunciationState,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onToggleFavorite: (String) -> Unit,
    onUpdateFolder: (String) -> Unit,
    onSpeak: (String, String) -> Unit,
    onStopSpeak: () -> Unit,
    onRepeatSpeak: () -> Unit,
    onSpeechRateChange: (Float) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val pron = entry.pronunciations.firstOrNull()
    val sortedDefs = entry.definitions.sortedBy { it.senseNumber }
    var selectedFolder by remember(entry.entry.id, savedFolder) { mutableStateOf(savedFolder ?: "General") }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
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
                            text = entry.entry.partOfSpeech,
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
                    if (pron?.isIpaVerified == true && !pron.ipa.isNullOrBlank()) {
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
                }
                if (pron != null && pron.syllabication.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Syllabication: ${pron.syllabication}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("General", "Core Verbs", "Cultural", "Academic").forEach { folder ->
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
                }
            }
        }

        // Pronunciation controls
        PronunciationControlBar(
            textToSpeak = entry.entry.headword,
            languageCode = entry.entry.language,
            pronunciationState = pronunciationState,
            onPlay = onSpeak,
            onStop = onStopSpeak,
            onRepeat = onRepeatSpeak,
            onSpeedSelected = onSpeechRateChange
        )

        // Separate Numbered Meanings (Never merged!)
        sortedDefs.forEach { def ->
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
                        text = "${def.partOfSpeech} • ${def.registerLabel}",
                        style = MaterialTheme.typography.labelMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.secondary
                    )

                    Text(
                        text = def.definitionText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    if (senseAlternatives.isNotEmpty()) {
                        Text(
                            text = "Alternative equivalents: ${senseAlternatives.joinToString(", ") { it.translatedWord }}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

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

        // Inflections & Common Phrases
        if (entry.entry.inflections.isNotBlank() || entry.entry.commonPhrases.isNotBlank()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, semantic.divider)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Forms, Inflections & Common Phrases",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (entry.entry.inflections.isNotBlank()) {
                        Text(
                            text = entry.entry.inflections,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (entry.entry.commonPhrases.isNotBlank()) {
                        Text(
                            text = "Phrases: ${entry.entry.commonPhrases}",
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
}

@Composable
private fun OnlineWordAssistCard(
    assist: OnlineDictionaryAssist,
    note: String?,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, semantic.accentGold)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SourceProvenanceBadge(isVerifiedDictionary = false, label = "AI Language Assistance")
                IconButton(
                    onClick = { onSpeak(assist.headword, assist.language) },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Pronounce")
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
