package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flip
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.domain.vocabulary.VocabularyStudyEngine
import com.example.ui.components.EditorialEmptyState
import com.example.ui.theme.LocalLinguaSemanticColors

private enum class VocabTab(val label: String) {
    DAILY("Daily & Saved"),
    FLASHCARDS("Flashcards"),
    QUIZ("Quiz Mode"),
    REVIEW("Review Mistakes")
}

@Composable
fun VocabularyScreen(
    allEntries: List<DictionaryEntryWithDetails>,
    dailyVocabulary: List<DictionaryEntryWithDetails>,
    wordOfTheDay: DictionaryEntryWithDetails?,
    favorites: List<FavoriteWordEntity>,
    progressList: List<VocabularyProgressEntity>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onOpenEntry: (String) -> Unit,
    onSpeak: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    var selectedTab by remember { mutableStateOf(VocabTab.DAILY) }
    val progressMap = remember(progressList) { progressList.associateBy { it.entryId } }

    val masteredCount = progressList.count { it.masteryLevel >= 3 }
    val dueCount = remember(progressList) {
        progressList.count { VocabularyStudyEngine.isDueForReview(it) }
    }
    val reviewEntries = remember(allEntries, progressList) {
        val reviewIds = progressList.filter { it.needsReview || it.incorrectCount > it.correctCount }
            .map { it.entryId }.toSet()
        allEntries.filter { it.entry.id in reviewIds }
    }

    val flashcardDeck = remember(dailyVocabulary, favorites, allEntries) {
        val favIds = favorites.map { it.entryId }.toSet()
        val prioritized = allEntries.filter { it.entry.isDailyVocab || it.entry.id in favIds }
        val base = if (prioritized.isNotEmpty()) prioritized else allEntries.take(20)
        VocabularyStudyEngine.prioritizeDeckBySpacedRepetition(base, progressMap)
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Editorial header & progress summary
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.large,
                border = BorderStroke(1.dp, semantic.divider)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_vocab_emblem),
                        contentDescription = "Vocabulary notebook emblem",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(68.dp)
                            .clip(MaterialTheme.shapes.medium)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vocabulary Studio",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Offline study • ${allEntries.size} words • $masteredCount mastered • $dueCount due now",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        val progressFraction = if (allEntries.isEmpty()) 0f
                        else (masteredCount.toFloat() / allEntries.size.coerceAtLeast(1)).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { progressFraction },
                            modifier = Modifier.fillMaxWidth(),
                            color = semantic.accentGold,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    }
                }
            }

            ScrollableTabRow(
                selectedTabIndex = selectedTab.ordinal,
                edgePadding = 16.dp,
                containerColor = MaterialTheme.colorScheme.background
            ) {
                VocabTab.entries.forEach { tab ->
                    val label = if (tab == VocabTab.REVIEW && reviewEntries.isNotEmpty()) {
                        "${tab.label} (${reviewEntries.size})"
                    } else tab.label
                    Tab(
                        selected = selectedTab == tab,
                        onClick = { selectedTab = tab },
                        text = { Text(label) },
                        modifier = Modifier.testTag("vocab_tab_${tab.name.lowercase()}")
                    )
                }
            }

            when (selectedTab) {
                VocabTab.DAILY -> DailyAndSavedTab(
                    wordOfTheDay = wordOfTheDay,
                    dailyVocabulary = dailyVocabulary,
                    favorites = favorites,
                    allEntries = allEntries,
                    progressMap = progressMap,
                    onOpenEntry = onOpenEntry,
                    onSpeak = onSpeak
                )
                VocabTab.FLASHCARDS -> FlashcardsTab(
                    deck = flashcardDeck,
                    progressMap = progressMap,
                    onRecordAnswer = onRecordAnswer,
                    onSpeak = onSpeak
                )
                VocabTab.QUIZ -> QuizModeTab(
                    entries = allEntries,
                    onRecordAnswer = onRecordAnswer,
                    onSpeak = onSpeak
                )
                VocabTab.REVIEW -> ReviewIncorrectTab(
                    reviewEntries = reviewEntries,
                    progressMap = progressMap,
                    onRecordAnswer = onRecordAnswer,
                    onOpenEntry = onOpenEntry,
                    onSpeak = onSpeak
                )
            }
        }
    }
}

@Composable
private fun DailyAndSavedTab(
    wordOfTheDay: DictionaryEntryWithDetails?,
    dailyVocabulary: List<DictionaryEntryWithDetails>,
    favorites: List<FavoriteWordEntity>,
    allEntries: List<DictionaryEntryWithDetails>,
    progressMap: Map<String, VocabularyProgressEntity>,
    onOpenEntry: (String) -> Unit,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val savedEntries = remember(favorites, allEntries) {
        val ids = favorites.map { it.entryId }.toSet()
        allEntries.filter { it.entry.id in ids }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        if (wordOfTheDay != null) {
            item {
                Text(
                    text = "Word of the Day",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            item {
                VocabEntryRowCard(
                    entry = wordOfTheDay,
                    progress = progressMap[wordOfTheDay.entry.id],
                    onClick = { onOpenEntry(wordOfTheDay.entry.id) },
                    onSpeak = { onSpeak(wordOfTheDay.entry.headword, wordOfTheDay.entry.language) }
                )
            }
        }

        item {
            Text(
                text = "Daily Curated Vocabulary (${dailyVocabulary.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        items(dailyVocabulary, key = { "daily_${it.entry.id}" }) { entry ->
            VocabEntryRowCard(
                entry = entry,
                progress = progressMap[entry.entry.id],
                onClick = { onOpenEntry(entry.entry.id) },
                onSpeak = { onSpeak(entry.entry.headword, entry.entry.language) }
            )
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Saved Practice Words (${savedEntries.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
        }
        if (savedEntries.isEmpty()) {
            item {
                Text(
                    text = "Bookmark words in the Dictionary to practice them here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = semantic.accentGold
                )
            }
        } else {
            items(savedEntries, key = { "saved_${it.entry.id}" }) { entry ->
                VocabEntryRowCard(
                    entry = entry,
                    progress = progressMap[entry.entry.id],
                    onClick = { onOpenEntry(entry.entry.id) },
                    onSpeak = { onSpeak(entry.entry.headword, entry.entry.language) }
                )
            }
        }
    }
}

@Composable
private fun VocabEntryRowCard(
    entry: DictionaryEntryWithDetails,
    progress: VocabularyProgressEntity?,
    onClick: () -> Unit,
    onSpeak: () -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val primary = entry.definitions.sortedBy { it.senseNumber }.firstOrNull()?.primaryTranslation.orEmpty()
    val mastery = progress?.masteryLevel ?: 0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        border = BorderStroke(1.dp, semantic.divider)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.entry.headword,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = primary,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Mastery: $mastery/5",
                    style = MaterialTheme.typography.labelSmall,
                    color = semantic.accentGold
                )
            }
            IconButton(onClick = onSpeak, modifier = Modifier.size(48.dp)) {
                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Pronounce ${entry.entry.headword}")
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlashcardsTab(
    deck: List<DictionaryEntryWithDetails>,
    progressMap: Map<String, VocabularyProgressEntity>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    if (deck.isEmpty()) {
        EditorialEmptyState(
            icon = Icons.Filled.School,
            title = "No Flashcards Available",
            subtitle = "Download or seed an offline dictionary pack to start flashcard practice."
        )
        return
    }

    var index by remember(deck.size) { mutableIntStateOf(0) }
    var isFlipped by remember { mutableStateOf(false) }
    var reverseCardFace by remember { mutableStateOf(false) }
    val cardEntry = deck[index % deck.size]
    val primaryDef = cardEntry.definitions.sortedBy { it.senseNumber }.firstOrNull()
    val example = cardEntry.examples.firstOrNull()
    val progress = progressMap[cardEntry.entry.id]
    val mastery = progress?.masteryLevel ?: 0
    val isDue = VocabularyStudyEngine.isDueForReview(progress)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = "Card ${(index % deck.size) + 1} of ${deck.size}",
                style = MaterialTheme.typography.labelLarge
            )
            AssistChip(
                onClick = {
                    reverseCardFace = !reverseCardFace
                    isFlipped = false
                },
                leadingIcon = { Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text(if (reverseCardFace) "Meaning → Word" else "Word → Meaning") },
                modifier = Modifier.testTag("flashcard_direction_toggle")
            )
            Text(
                text = if (isDue) "Due • M$mastery/5" else "M$mastery/5 • ${progress?.intervalDays ?: 1}d",
                style = MaterialTheme.typography.labelLarge,
                color = semantic.accentGold
            )
        }

        Card(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clickable { isFlipped = !isFlipped }
                .testTag("flashcard_surface"),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.extraLarge,
            border = BorderStroke(1.5.dp, semantic.accentGold.copy(alpha = 0.6f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    val showMeaningFace = (reverseCardFace && !isFlipped) || (!reverseCardFace && isFlipped)
                    if (!showMeaningFace) {
                        Text(
                            text = if (cardEntry.entry.language == "en") "ENGLISH" else "FILIPINO / TAGALOG",
                            style = MaterialTheme.typography.labelSmall,
                            color = semantic.accentGold
                        )
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = cardEntry.entry.headword,
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = cardEntry.entry.partOfSpeech,
                            style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(16.dp))
                        IconButton(
                            onClick = { onSpeak(cardEntry.entry.headword, cardEntry.entry.language) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Pronounce word")
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(
                                if (!isFlipped) "Tap card to reveal" else "Word: ${cardEntry.entry.headword}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    } else {
                        Text(
                            text = primaryDef?.primaryTranslation.orEmpty(),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = primaryDef?.definitionText.orEmpty(),
                            style = MaterialTheme.typography.bodyLarge,
                            textAlign = TextAlign.Center
                        )
                        if (isFlipped && example != null) {
                            Spacer(Modifier.height(14.dp))
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Text(text = example.sourceSentence, style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        text = example.translatedSentence,
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else if (!isFlipped) {
                            Spacer(Modifier.height(12.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Tap card to reveal word", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = {
                    onRecordAnswer(cardEntry.entry.id, false)
                    isFlipped = false
                    index++
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("flashcard_needs_review_btn")
            ) {
                Text("Needs Review")
            }
            Button(
                onClick = {
                    onRecordAnswer(cardEntry.entry.id, true)
                    isFlipped = false
                    index++
                },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("flashcard_got_it_btn")
            ) {
                Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Got It")
            }
        }
    }
}

private enum class QuizSubMode(val label: String) {
    MULTIPLE_CHOICE("Multiple Choice"),
    FILL_BLANK("Fill in Blank"),
    MEANING_CONTEXT("Meaning Context"),
    SPELLING("Spelling")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuizModeTab(
    entries: List<DictionaryEntryWithDetails>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    if (entries.size < 4) {
        EditorialEmptyState(
            icon = Icons.Filled.Quiz,
            title = "Need More Words for Quiz",
            subtitle = "At least 4 dictionary entries are required to generate practice questions."
        )
        return
    }

    var subMode by remember { mutableStateOf(QuizSubMode.MULTIPLE_CHOICE) }
    var questionSeed by remember { mutableIntStateOf(0) }
    var selectedAnswer by remember(questionSeed) { mutableStateOf<String?>(null) }
    var score by remember { mutableIntStateOf(0) }
    var attempted by remember { mutableIntStateOf(0) }

    val targetEntry = remember(entries, questionSeed) {
        entries[questionSeed % entries.size]
    }
    val correctTranslation = targetEntry.definitions.sortedBy { it.senseNumber }
        .firstOrNull()?.primaryTranslation.orEmpty()

    val options = remember(targetEntry, entries, questionSeed) {
        val distractors = entries
            .filter { it.entry.id != targetEntry.entry.id && it.entry.language == targetEntry.entry.language }
            .mapNotNull { it.definitions.sortedBy { d -> d.senseNumber }.firstOrNull()?.primaryTranslation }
            .filter { it.isNotBlank() && it != correctTranslation }
            .distinct()
            .shuffled(java.util.Random(questionSeed.toLong() + 31L))
            .take(3)
        (distractors + correctTranslation).shuffled(java.util.Random(questionSeed.toLong()))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Offline Study Modes",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(color = semantic.goldContainer, shape = MaterialTheme.shapes.small) {
                Text(
                    text = "Score: $score / $attempted",
                    style = MaterialTheme.typography.labelLarge,
                    color = semantic.onGoldContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuizSubMode.entries.forEach { mode ->
                FilterChip(
                    selected = subMode == mode,
                    onClick = { subMode = mode },
                    label = { Text(mode.label) },
                    modifier = Modifier.testTag("quiz_mode_${mode.name.lowercase()}")
                )
            }
        }

        when (subMode) {
            QuizSubMode.MULTIPLE_CHOICE -> {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, semantic.divider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Text(
                            text = if (targetEntry.entry.language == "en")
                                "Select the primary Tagalog meaning for:"
                            else
                                "Piliin ang pangunahing kahulugan sa Ingles para sa:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = targetEntry.entry.headword,
                                style = MaterialTheme.typography.displaySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = { onSpeak(targetEntry.entry.headword, targetEntry.entry.language) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak prompt word")
                            }
                        }
                    }
                }

                options.forEachIndexed { idx, option ->
                    val isAnswered = selectedAnswer != null
                    val isCorrectOption = option == correctTranslation
                    val isChosen = selectedAnswer == option
                    val containerColor = when {
                        !isAnswered -> MaterialTheme.colorScheme.surface
                        isCorrectOption -> semantic.verifiedContainer
                        isChosen && !isCorrectOption -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isAnswered) {
                                selectedAnswer = option
                                attempted++
                                val ok = option == correctTranslation
                                if (ok) score++
                                onRecordAnswer(targetEntry.entry.id, ok)
                            }
                            .testTag("quiz_option_$idx"),
                        colors = CardDefaults.cardColors(containerColor = containerColor),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, semantic.divider)
                    ) {
                        Text(
                            text = option,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                if (selectedAnswer != null) {
                    val isCorrect = selectedAnswer == correctTranslation
                    Text(
                        text = if (isCorrect) "Correct! Added to your spaced repetition progress."
                        else "Incorrect — '$correctTranslation' is the primary meaning. Added to Review Mistakes.",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = if (isCorrect) semantic.verifiedText else MaterialTheme.colorScheme.error
                    )
                    Button(
                        onClick = { questionSeed++ },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("quiz_next_button")
                    ) {
                        Text("Next Question")
                    }
                }
            }

            QuizSubMode.FILL_BLANK -> {
                FillInBlankPracticeSection(
                    entries = entries,
                    onRecordAnswer = onRecordAnswer,
                    onSpeak = onSpeak,
                    onScoreUpdate = { ok ->
                        attempted++
                        if (ok) score++
                    }
                )
            }

            QuizSubMode.MEANING_CONTEXT -> {
                MeaningRecognitionSection(
                    entries = entries,
                    onRecordAnswer = onRecordAnswer,
                    onSpeak = onSpeak,
                    onScoreUpdate = { ok ->
                        attempted++
                        if (ok) score++
                    }
                )
            }

            QuizSubMode.SPELLING -> {
                SpellingPracticeSection(
                    entries = entries,
                    onRecordAnswer = onRecordAnswer,
                    onSpeak = onSpeak,
                    onScoreUpdate = { ok ->
                        attempted++
                        if (ok) score++
                    }
                )
            }
        }
    }
}

@Composable
private fun ReviewIncorrectTab(
    reviewEntries: List<DictionaryEntryWithDetails>,
    progressMap: Map<String, VocabularyProgressEntity>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onOpenEntry: (String) -> Unit,
    onSpeak: (String, String) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    if (reviewEntries.isEmpty()) {
        EditorialEmptyState(
            icon = Icons.Filled.CheckCircle,
            title = "No Missed Words to Review",
            subtitle = "Words marked 'Needs Review' in Flashcards or missed in Quiz Mode appear here for targeted practice."
        )
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(reviewEntries, key = { "review_${it.entry.id}" }) { entry ->
            val primary = entry.definitions.sortedBy { it.senseNumber }.firstOrNull()?.primaryTranslation.orEmpty()
            val stats = progressMap[entry.entry.id]

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, semantic.warningText.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.entry.headword,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = primary,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            if (stats != null) {
                                Text(
                                    text = "Missed ${stats.incorrectCount}x • Correct ${stats.correctCount}x",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = semantic.warningText
                                )
                            }
                        }
                        IconButton(
                            onClick = { onSpeak(entry.entry.headword, entry.entry.language) },
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { onOpenEntry(entry.entry.id) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Open Entry")
                        }
                        FilledTonalButton(
                            onClick = { onRecordAnswer(entry.entry.id, true) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Mark Mastered")
                        }
                    }
                }
            }
        }
    }
}
