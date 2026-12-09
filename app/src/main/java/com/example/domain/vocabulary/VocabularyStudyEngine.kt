package com.example.domain.vocabulary

import com.example.data.database.MorphologyNormalizer
import com.example.data.database.entities.DictionaryEntryWithDetails
import com.example.data.database.entities.ExampleSentenceEntity
import com.example.data.database.entities.VocabularyProgressEntity
import com.example.data.database.entities.WordDefinitionEntity
import java.util.Random
import kotlin.math.roundToInt

data class FillInBlankQuestion(
    val entry: DictionaryEntryWithDetails,
    val blankedSentence: String,
    val translatedHint: String,
    val partOfSpeech: String,
    val answerWord: String,
    val options: List<String>
)

data class MeaningRecognitionQuestion(
    val entry: DictionaryEntryWithDetails,
    val contextSentence: String,
    val contextTranslation: String,
    val definition: WordDefinitionEntity,
    val correctMeaning: String,
    val options: List<String>
)

object VocabularyStudyEngine {

    private const val DAY_MS = 86_400_000L

    fun computeNextSchedule(
        existing: VocabularyProgressEntity?,
        isCorrect: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): VocabularyProgressEntity {
        val currentCorrect = existing?.correctCount ?: 0
        val currentIncorrect = existing?.incorrectCount ?: 0
        val currentLevel = existing?.masteryLevel ?: 0
        val prevInterval = (existing?.intervalDays ?: 1).coerceAtLeast(1)
        val prevEase = (existing?.easeFactor ?: 2.5).coerceIn(1.3, 3.0)

        return if (isCorrect) {
            val newCorrect = currentCorrect + 1
            val nextLevel = (currentLevel + 1).coerceAtMost(5)
            val nextEase = (prevEase + 0.1).coerceIn(1.3, 3.0)
            val nextInterval = when (newCorrect) {
                1 -> 1
                2 -> 3
                else -> (prevInterval * nextEase).roundToInt().coerceIn(4, 60)
            }
            VocabularyProgressEntity(
                entryId = existing?.entryId.orEmpty(),
                masteryLevel = nextLevel,
                correctCount = newCorrect,
                incorrectCount = currentIncorrect,
                needsReview = false,
                lastReviewedAt = nowMs,
                nextReviewAt = nowMs + nextInterval * DAY_MS,
                intervalDays = nextInterval,
                easeFactor = nextEase
            )
        } else {
            val nextLevel = (currentLevel - 1).coerceAtLeast(0)
            val nextEase = (prevEase - 0.2).coerceIn(1.3, 3.0)
            VocabularyProgressEntity(
                entryId = existing?.entryId.orEmpty(),
                masteryLevel = nextLevel,
                correctCount = currentCorrect,
                incorrectCount = currentIncorrect + 1,
                needsReview = true,
                lastReviewedAt = nowMs,
                nextReviewAt = nowMs,
                intervalDays = 1,
                easeFactor = nextEase
            )
        }
    }

    fun isDueForReview(progress: VocabularyProgressEntity?, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (progress == null) return false
        return progress.needsReview || (progress.nextReviewAt > 0L && progress.nextReviewAt <= nowMs)
    }

    fun prioritizeDeckBySpacedRepetition(
        entries: List<DictionaryEntryWithDetails>,
        progressMap: Map<String, VocabularyProgressEntity>,
        nowMs: Long = System.currentTimeMillis()
    ): List<DictionaryEntryWithDetails> {
        return entries.sortedWith(
            compareByDescending<DictionaryEntryWithDetails> { progressMap[it.entry.id]?.needsReview == true }
                .thenByDescending { isDueForReview(progressMap[it.entry.id], nowMs) }
                .thenBy { progressMap[it.entry.id]?.masteryLevel ?: 0 }
                .thenBy { it.entry.headword }
        )
    }

    fun generateFillInBlankQuestion(
        entries: List<DictionaryEntryWithDetails>,
        seed: Int
    ): FillInBlankQuestion? {
        val eligible = mutableListOf<Pair<DictionaryEntryWithDetails, ExampleSentenceEntity>>()
        for (entry in entries) {
            val hw = entry.entry.headword.trim()
            if (hw.length < 3 || ' ' in hw) continue
            val regex = Regex("\\b${Regex.escape(hw)}\\b", RegexOption.IGNORE_CASE)
            val matchingExample = entry.examples.firstOrNull { ex ->
                regex.containsMatchIn(ex.sourceSentence)
            }
            if (matchingExample != null) {
                eligible.add(entry to matchingExample)
            }
        }
        if (eligible.isEmpty()) return null
        val (targetEntry, example) = eligible[Math.floorMod(seed, eligible.size)]
        val answerWord = targetEntry.entry.headword
        val regex = Regex("\\b${Regex.escape(answerWord)}\\b", RegexOption.IGNORE_CASE)
        val blankedSentence = regex.replaceFirst(example.sourceSentence, "_____")
        val distractors = entries
            .asSequence()
            .filter {
                it.entry.id != targetEntry.entry.id &&
                    it.entry.language == targetEntry.entry.language &&
                    !it.entry.headword.equals(answerWord, ignoreCase = true)
            }
            .map { it.entry.headword }
            .distinct()
            .take(3)
            .toList()
        val options = (distractors + answerWord).distinct().shuffled(Random(seed.toLong()))
        return FillInBlankQuestion(
            entry = targetEntry,
            blankedSentence = blankedSentence,
            translatedHint = example.translatedSentence,
            partOfSpeech = targetEntry.entry.partOfSpeech,
            answerWord = answerWord,
            options = options
        )
    }

    fun generateMeaningRecognitionQuestion(
        entries: List<DictionaryEntryWithDetails>,
        seed: Int
    ): MeaningRecognitionQuestion? {
        val eligible = entries.filter { it.definitions.isNotEmpty() && it.examples.isNotEmpty() }
        if (eligible.size < 4) return null
        val targetEntry = eligible[Math.floorMod(seed, eligible.size)]
        val sortedDefs = targetEntry.definitions.sortedBy { it.senseNumber }
        val chosenDef = sortedDefs.first()
        val chosenExample = targetEntry.examples.firstOrNull { it.senseNumber == chosenDef.senseNumber }
            ?: targetEntry.examples.first()
        val correctMeaning = chosenDef.primaryTranslation

        val sameWordOtherSenses = sortedDefs
            .filter { it.senseNumber != chosenDef.senseNumber }
            .map { it.primaryTranslation }
        val crossEntryDistractors = eligible
            .asSequence()
            .filter { it.entry.id != targetEntry.entry.id && it.entry.language == targetEntry.entry.language }
            .mapNotNull { it.definitions.firstOrNull()?.primaryTranslation }
            .filter { it.isNotBlank() && !it.equals(correctMeaning, ignoreCase = true) }
            .distinct()
            .toList()

        val distractors = (sameWordOtherSenses + crossEntryDistractors)
            .filter { !it.equals(correctMeaning, ignoreCase = true) }
            .distinct()
            .take(3)
        if (distractors.isEmpty()) return null
        val options = (distractors + correctMeaning).distinct().shuffled(Random(seed.toLong()))

        return MeaningRecognitionQuestion(
            entry = targetEntry,
            contextSentence = chosenExample.sourceSentence,
            contextTranslation = chosenExample.translatedSentence,
            definition = chosenDef,
            correctMeaning = correctMeaning,
            options = options
        )
    }

    fun normalizeSpellingAnswer(input: String): String {
        return MorphologyNormalizer.normalizeTerm(input)
    }

    fun isSpellingMatch(userInput: String, targetHeadword: String): Boolean {
        val normInput = normalizeSpellingAnswer(userInput)
        val normTarget = normalizeSpellingAnswer(targetHeadword)
        return normInput.isNotEmpty() && normInput == normTarget
    }

    fun buildSpellingHint(targetHeadword: String, revealedCount: Int): String {
        val clean = targetHeadword.trim()
        val clamped = revealedCount.coerceIn(1, clean.length.coerceAtLeast(1))
        return buildString {
            clean.forEachIndexed { idx, ch ->
                when {
                    ch == ' ' || ch == '-' -> append(ch)
                    idx < clamped -> append(ch)
                    else -> append('_')
                }
                if (idx < clean.lastIndex) append(' ')
            }
        }
    }
}
