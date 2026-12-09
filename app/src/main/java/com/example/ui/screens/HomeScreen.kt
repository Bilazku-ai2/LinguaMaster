package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.preferences.LanguageDirection
import com.example.domain.grammar.GrammarLanguage
import com.example.ui.components.DirectionSwitchBar
import com.example.ui.components.OnlineStatusBadge
import com.example.ui.components.SourceProvenanceBadge
import com.example.ui.navigation.LinguaDestination
import com.example.ui.theme.LocalLinguaSemanticColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    searchQuery: String,
    direction: LanguageDirection,
    suggestions: List<String>,
    wordOfTheDay: DictionaryEntryWithDetails?,
    dailyVocabulary: List<DictionaryEntryWithDetails>,
    recentSearches: List<SearchHistoryEntity>,
    favorites: List<FavoriteWordEntity>,
    isOnline: Boolean,
    onQueryChange: (String) -> Unit,
    onFlipDirection: () -> Unit,
    onSubmitSearch: (String) -> Unit,
    onOpenEntry: (String) -> Unit,
    onToggleFavorite: (DictionaryEntryWithDetails) -> Unit = {},
    onSpeak: (String, String) -> Unit,
    onQuickTranslate: (String) -> Unit,
    onOpenGrammar: (GrammarLanguage) -> Unit,
    onNavigate: (LinguaDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    var quickPhrase by remember { mutableStateOf("") }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Editorial Hero Header
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(132.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_dictionary_hero),
                                contentDescription = "LinguaMaster bilingual dictionary editorial illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(MaterialTheme.shapes.large)
                            )
                            OnlineStatusBadge(
                                isOnline = isOnline,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                            )
                        }
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "LinguaMaster",
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "English–Tagalog Master Dictionary & Bilingual Language Suite",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Main Dictionary Search + Direction Switch + Suggestions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    DirectionSwitchBar(
                        direction = direction,
                        onFlip = onFlipDirection,
                        testTag = "home_direction_switch"
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onQueryChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_search_input"),
                        placeholder = {
                            Text(
                                if (direction == LanguageDirection.EN_TO_TL)
                                    "Search word, phrase, sentence, or inflection..."
                                else
                                    "Maghanap ng salita, parirala, o pangungusap..."
                            )
                        },
                        leadingIcon = {
                            Icon(Icons.Filled.Search, contentDescription = "Search dictionary")
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (searchQuery.isNotBlank()) {
                                    IconButton(
                                        onClick = { onQueryChange("") },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.Filled.Clear, contentDescription = "Clear search")
                                    }
                                }
                                IconButton(
                                    onClick = { onSubmitSearch(searchQuery) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("home_search_submit")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = "Look up word",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { onSubmitSearch(searchQuery) }),
                        shape = MaterialTheme.shapes.medium
                    )

                    if (suggestions.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            suggestions.take(6).forEach { term ->
                                AssistChip(
                                    onClick = { onSubmitSearch(term) },
                                    label = { Text(term, style = MaterialTheme.typography.labelLarge) },
                                    modifier = Modifier.testTag("suggestion_chip_$term")
                                )
                            }
                        }
                    }
                }
            }

            // Word of the Day (Offline Curated)
            if (wordOfTheDay != null) {
                item {
                    val sortedDefs = wordOfTheDay.definitions.sortedBy { it.senseNumber }
                    val primaryDef = sortedDefs.firstOrNull()
                    val primaryTrans = primaryDef?.primaryTranslation.orEmpty()
                    val firstDef = primaryDef?.definitionText.orEmpty()
                    val firstExample = wordOfTheDay.examples.firstOrNull {
                        it.sourceSentence.isNotBlank() && it.translatedSentence.isNotBlank()
                    } ?: wordOfTheDay.examples.firstOrNull()
                    val pron = wordOfTheDay.pronunciations.firstOrNull()
                    val isWotdSaved = favorites.any { it.entryId == wordOfTheDay.entry.id }

                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.large,
                        border = BorderStroke(1.dp, semantic.accentGold.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEntry(wordOfTheDay.entry.id) }
                            .testTag("word_of_day_card")
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = semantic.goldContainer,
                                    shape = MaterialTheme.shapes.extraSmall
                                ) {
                                    Text(
                                        text = "WORD OF THE DAY",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semantic.onGoldContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                SourceProvenanceBadge(isVerifiedDictionary = true)
                            }

                            Spacer(Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = wordOfTheDay.entry.headword,
                                        style = MaterialTheme.typography.headlineLarge,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = wordOfTheDay.entry.partOfSpeech,
                                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (pron?.isIpaVerified == true && !pron.ipa.isNullOrBlank()) {
                                            Text(
                                                text = pron.ipa,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.accentGold
                                            )
                                        }
                                        if (pron != null && pron.syllabication.isNotBlank()) {
                                            Text(
                                                text = pron.syllabication,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onSpeak(wordOfTheDay.entry.headword, wordOfTheDay.entry.language) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("wotd_speak_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                            contentDescription = "Pronounce Word of the Day",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(wordOfTheDay) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("wotd_favorite_toggle")
                                    ) {
                                        Icon(
                                            imageVector = if (isWotdSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                            contentDescription = if (isWotdSaved) "Remove Word of the Day from notebook" else "Save Word of the Day to notebook",
                                            tint = if (isWotdSaved) semantic.accentGold else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = primaryTrans,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = firstDef,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            if (firstExample != null) {
                                Spacer(Modifier.height(10.dp))
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = "EN: ${firstExample.sourceSentence}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "TL: ${firstExample.translatedSentence}",
                                            style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Quick Translation & Grammar Checker Shortcuts
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Filled.Translate,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Quick Sentence Translation",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                        OutlinedTextField(
                            value = quickPhrase,
                            onValueChange = { quickPhrase = it },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_quick_translate_input"),
                            placeholder = { Text("Type a phrase or idiom to analyze with AI...") },
                            singleLine = true,
                            shape = MaterialTheme.shapes.small
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { onQuickTranslate(quickPhrase) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_quick_translate_btn")
                            ) {
                                Text("Open Translator")
                            }
                            FilledTonalButton(
                                onClick = { onOpenGrammar(GrammarLanguage.ENGLISH) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_grammar_shortcut_en")
                            ) {
                                Icon(Icons.Filled.Spellcheck, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("EN Grammar")
                            }
                        }
                        OutlinedButton(
                            onClick = { onOpenGrammar(GrammarLanguage.FILIPINO) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_grammar_shortcut_tl")
                        ) {
                            Icon(Icons.Filled.Spellcheck, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Filipino / Tagalog Grammar Checker")
                        }
                    }
                }
            }

            // Daily Vocabulary
            if (dailyVocabulary.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Daily Vocabulary",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            FilledTonalButton(onClick = { onNavigate(LinguaDestination.VOCABULARY) }) {
                                Text("Practice")
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(dailyVocabulary, key = { it.entry.id }) { item ->
                                val trans = item.definitions.firstOrNull()?.primaryTranslation.orEmpty()
                                Card(
                                    modifier = Modifier
                                        .width(210.dp)
                                        .clickable { onOpenEntry(item.entry.id) },
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    shape = MaterialTheme.shapes.medium,
                                    border = BorderStroke(1.dp, semantic.divider)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Text(
                                            text = item.entry.language.uppercase(),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = semantic.accentGold
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = item.entry.headword,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Spacer(Modifier.height(2.dp))
                                        Text(
                                            text = trans,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recently Searched & Favorites Quick Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = { onNavigate(LinguaDestination.FAVORITES) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_favorites_shortcut")
                    ) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Favorites (${favorites.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { onNavigate(LinguaDestination.HISTORY) },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("home_history_shortcut")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "History (${recentSearches.size})",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { onNavigate(LinguaDestination.SETTINGS) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_settings_shortcut")
                    ) {
                        Icon(Icons.Filled.Settings, contentDescription = "Open Settings")
                    }
                }
            }

            if (recentSearches.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, semantic.divider)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Recently Searched",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                recentSearches.take(8).forEach { hist ->
                                    AssistChip(
                                        onClick = {
                                            if (hist.entryId != null) onOpenEntry(hist.entryId)
                                            else onSubmitSearch(hist.query)
                                        },
                                        label = { Text(hist.query) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (favorites.isNotEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, semantic.divider)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Saved Favorites",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(6.dp))
                            favorites.take(4).forEachIndexed { idx, fav ->
                                if (idx > 0) HorizontalDivider(color = semantic.divider)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenEntry(fav.entryId) }
                                        .padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = fav.headword,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = fav.primaryTranslation,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
