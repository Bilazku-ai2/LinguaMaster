package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.vocabulary.VocabularyStudyEngine
import com.example.ui.components.EditorialEmptyState
import com.example.ui.theme.LocalLinguaSemanticColors

@Composable
internal fun FillInBlankPracticeSection(
    entries: List<DictionaryEntryWithDetails>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onSpeak: (String, String) -> Unit,
    onScoreUpdate: (Boolean) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    var seed by remember { mutableIntStateOf(0) }
    val question = remember(entries, seed) {
        VocabularyStudyEngine.generateFillInBlankQuestion(entries, seed)
    }
    var selectedOption by remember(seed) { mutableStateOf<String?>(null) }

    if (question == null) {
        EditorialEmptyState(
            icon = Icons.Filled.Quiz,
            title = "No Fill-in-the-Blank Exercises Ready",
            subtitle = "Curated example sentences containing the headword are used for verified context practice."
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, semantic.divider),
            modifier = Modifier.fillMaxWidth()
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
                        text = "Fill in the Missing Word (${question.partOfSpeech})",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.accentGold
                    )
                    IconButton(
                        onClick = { onSpeak(question.answerWord, question.entry.entry.language) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear target word")
                    }
                }
                Text(
                    text = question.blankedSentence,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Meaning clue: ${question.translatedHint}",
                    style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        question.options.forEachIndexed { idx, option ->
            val answered = selectedOption != null
            val isRight = option.equals(question.answerWord, ignoreCase = true)
            val isChosen = selectedOption == option
            val bg = when {
                !answered -> MaterialTheme.colorScheme.surface
                isRight -> semantic.verifiedContainer
                isChosen && !isRight -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !answered) {
                        selectedOption = option
                        val ok = option.equals(question.answerWord, ignoreCase = true)
                        onScoreUpdate(ok)
                        onRecordAnswer(question.entry.entry.id, ok)
                    }
                    .testTag("fill_blank_option_$idx"),
                colors = CardDefaults.cardColors(containerColor = bg),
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

        if (selectedOption != null) {
            val ok = selectedOption.equals(question.answerWord, ignoreCase = true)
            Text(
                text = if (ok) "Correct! '${question.answerWord}' fits naturally." else "Expected '${question.answerWord}'. Added to Review.",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (ok) semantic.verifiedText else MaterialTheme.colorScheme.error
            )
            Button(
                onClick = { seed++ },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("fill_blank_next_btn")
            ) {
                Text("Next Sentence")
            }
        }
    }
}

@Composable
internal fun MeaningRecognitionSection(
    entries: List<DictionaryEntryWithDetails>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onSpeak: (String, String) -> Unit,
    onScoreUpdate: (Boolean) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    var seed by remember { mutableIntStateOf(0) }
    val question = remember(entries, seed) {
        VocabularyStudyEngine.generateMeaningRecognitionQuestion(entries, seed)
    }
    var selectedOption by remember(seed) { mutableStateOf<String?>(null) }

    if (question == null) {
        EditorialEmptyState(
            icon = Icons.Filled.Quiz,
            title = "Need More Curated Entries",
            subtitle = "At least 4 curated entries with examples are required for context meaning recognition."
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, semantic.divider),
            modifier = Modifier.fillMaxWidth()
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
                        text = "Context Meaning Recognition",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.accentGold
                    )
                    IconButton(
                        onClick = { onSpeak(question.entry.entry.headword, question.entry.entry.language) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak word")
                    }
                }
                Text(
                    text = question.entry.entry.headword,
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "\"${question.contextSentence}\"",
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Text(
                    text = "Which meaning matches '${question.entry.entry.headword}' in this context?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        question.options.forEachIndexed { idx, option ->
            val answered = selectedOption != null
            val isRight = option == question.correctMeaning
            val isChosen = selectedOption == option
            val bg = when {
                !answered -> MaterialTheme.colorScheme.surface
                isRight -> semantic.verifiedContainer
                isChosen && !isRight -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surface
            }
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(enabled = !answered) {
                        selectedOption = option
                        val ok = option == question.correctMeaning
                        onScoreUpdate(ok)
                        onRecordAnswer(question.entry.entry.id, ok)
                    }
                    .testTag("meaning_ctx_option_$idx"),
                colors = CardDefaults.cardColors(containerColor = bg),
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

        if (selectedOption != null) {
            val ok = selectedOption == question.correctMeaning
            Text(
                text = if (ok) "Correct! Definition: ${question.definition.definitionText}"
                else "Correct meaning: '${question.correctMeaning}' — ${question.definition.definitionText}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (ok) semantic.verifiedText else MaterialTheme.colorScheme.error
            )
            Button(
                onClick = { seed++ },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("meaning_ctx_next_btn")
            ) {
                Text("Next Word")
            }
        }
    }
}

@Composable
internal fun SpellingPracticeSection(
    entries: List<DictionaryEntryWithDetails>,
    onRecordAnswer: (String, Boolean) -> Unit,
    onSpeak: (String, String) -> Unit,
    onScoreUpdate: (Boolean) -> Unit
) {
    val semantic = LocalLinguaSemanticColors.current
    val eligible = remember(entries) {
        entries.filter { it.definitions.isNotEmpty() && it.entry.headword.length >= 3 }
    }
    if (eligible.isEmpty()) {
        EditorialEmptyState(
            icon = Icons.Filled.Quiz,
            title = "No Spelling Words Available",
            subtitle = "Download or seed dictionary entries to practice spelling."
        )
        return
    }

    var seed by remember { mutableIntStateOf(0) }
    val target = eligible[Math.floorMod(seed, eligible.size)]
    val primaryDef = target.definitions.sortedBy { it.senseNumber }.first()
    var typedAnswer by remember(seed) { mutableStateOf("") }
    var revealedLetters by remember(seed) { mutableIntStateOf(0) }
    var submittedCorrect by remember(seed) { mutableStateOf<Boolean?>(null) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = MaterialTheme.shapes.large,
            border = BorderStroke(1.dp, semantic.divider),
            modifier = Modifier.fillMaxWidth()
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
                        text = "Spell the ${if (target.entry.language == "en") "English" else "Tagalog"} Word",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.accentGold
                    )
                    IconButton(
                        onClick = { onSpeak(target.entry.headword, target.entry.language) },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Hear word pronunciation")
                    }
                }
                Text(
                    text = primaryDef.primaryTranslation,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${target.entry.partOfSpeech} • ${primaryDef.definitionText}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (revealedLetters > 0) {
                    Text(
                        text = "Hint: ${VocabularyStudyEngine.buildSpellingHint(target.entry.headword, revealedLetters)}",
                        style = MaterialTheme.typography.labelLarge,
                        color = semantic.accentGold
                    )
                }
            }
        }

        OutlinedTextField(
            value = typedAnswer,
            onValueChange = { if (submittedCorrect == null) typedAnswer = it },
            label = { Text("Type exact spelling...") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("spelling_practice_input")
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = { revealedLetters++ },
                enabled = submittedCorrect == null,
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Filled.HelpOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Hint")
            }
            Button(
                onClick = {
                    val ok = VocabularyStudyEngine.isSpellingMatch(typedAnswer, target.entry.headword)
                    submittedCorrect = ok
                    onScoreUpdate(ok)
                    onRecordAnswer(target.entry.id, ok)
                },
                enabled = submittedCorrect == null && typedAnswer.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .testTag("spelling_submit_btn")
            ) {
                Text("Check")
            }
        }

        submittedCorrect?.let { ok ->
            Text(
                text = if (ok) "Exact spelling! '${target.entry.headword}' recorded."
                else "Correct spelling: '${target.entry.headword}'. Added to Review Mistakes.",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (ok) semantic.verifiedText else MaterialTheme.colorScheme.error
            )
            Spacer(Modifier.height(2.dp))
            Button(
                onClick = { seed++ },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("spelling_next_btn")
            ) {
                Text("Next Spelling Word")
            }
        }
    }
}
