package com.example.ui.screens

import android.content.Intent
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Translate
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.NotebookFolderEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.database.entities.TranslationHistoryEntity
import com.example.data.preferences.LanguageDirection
import com.example.domain.search.SmartSearchEngine
import com.example.ui.components.EditorialEmptyState
import com.example.ui.theme.LocalLinguaSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LearningStatusFilter(val label: String) {
    ALL("All"),
    STILL_LEARNING("Still Learning"),
    LEARNED("Learned")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FavoritesScreen(
    favorites: List<FavoriteWordEntity>,
    folders: List<NotebookFolderEntity> = emptyList(),
    isSignedIn: Boolean,
    syncInProgress: Boolean,
    onOpenEntry: (String) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onUpdateFolder: (String, String) -> Unit,
    onCreateFolder: (String) -> Unit = {},
    onUpdateNote: (String, String) -> Unit = { _, _ -> },
    onUpdateLearningStatus: (String, String) -> Unit = { _, _ -> },
    onSpeak: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    var selectedFolder by remember { mutableStateOf("All") }
    var statusFilter by remember { mutableStateOf(LearningStatusFilter.ALL) }
    var filterText by remember { mutableStateOf("") }
    var editingFolderFor by remember { mutableStateOf<FavoriteWordEntity?>(null) }
    var editingNoteFor by remember { mutableStateOf<FavoriteWordEntity?>(null) }
    var noteDraft by remember { mutableStateOf("") }
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var newFolderName by remember { mutableStateOf("") }

    val availableFolders = remember(folders, favorites) {
        (listOf("General", "Core Verbs", "Cultural", "Academic", "Travel") +
            folders.map { it.name } +
            favorites.map { it.folderTag })
            .distinct()
    }
    val filterChipFolders = remember(availableFolders) { listOf("All") + availableFolders }

    val learnedCount = remember(favorites) {
        favorites.count { it.learningStatus == FavoriteWordEntity.LEARNING_STATUS_LEARNED }
    }
    val stillLearningCount = (favorites.size - learnedCount).coerceAtLeast(0)

    val filtered = remember(favorites, selectedFolder, statusFilter, filterText) {
        favorites.filter { fav ->
            val matchesFolder = selectedFolder == "All" || fav.folderTag == selectedFolder
            val isLearned = fav.learningStatus == FavoriteWordEntity.LEARNING_STATUS_LEARNED
            val matchesStatus = when (statusFilter) {
                LearningStatusFilter.ALL -> true
                LearningStatusFilter.LEARNED -> isLearned
                LearningStatusFilter.STILL_LEARNING -> !isLearned
            }
            val matchesText = filterText.isBlank() ||
                fav.headword.contains(filterText, ignoreCase = true) ||
                fav.primaryTranslation.contains(filterText, ignoreCase = true) ||
                fav.folderTag.contains(filterText, ignoreCase = true) ||
                fav.personalNote.contains(filterText, ignoreCase = true)
            matchesFolder && matchesStatus && matchesText
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Vocabulary Notebook",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "${favorites.size} saved • $learnedCount learned • $stillLearningCount still learning",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = { showCreateFolderDialog = true },
                        modifier = Modifier.testTag("new_folder_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Folder")
                    }
                }
            }

            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, semantic.divider)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isSignedIn) "Cloud Sync Ready" else "Offline Notebook Storage",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (isSignedIn) "Sync saved words across devices." else "All folders & personal notes work offline; sign in via Settings to sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSignedIn) {
                            Button(onClick = onSyncNow, enabled = !syncInProgress) {
                                Icon(Icons.Filled.CloudSync, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (syncInProgress) "Syncing..." else "Sync")
                            }
                        } else {
                            OutlinedButton(onClick = onOpenSettings) {
                                Text("Sign In")
                            }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = filterText,
                    onValueChange = { filterText = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notebook_search_input"),
                    placeholder = { Text("Search saved words, translations, or personal notes...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        filterChipFolders.forEach { folder ->
                            FilterChip(
                                selected = selectedFolder == folder,
                                onClick = { selectedFolder = folder },
                                label = { Text(folder) }
                            )
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LearningStatusFilter.entries.forEach { statusOption ->
                            FilterChip(
                                selected = statusFilter == statusOption,
                                onClick = { statusFilter = statusOption },
                                label = { Text(statusOption.label) },
                                modifier = Modifier.testTag("notebook_status_filter_${statusOption.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EditorialEmptyState(
                        icon = Icons.Filled.Bookmark,
                        title = "No Notebook Words Found",
                        subtitle = "Bookmark any dictionary word to organize into custom folders, add personal notes, and track learning status."
                    )
                }
            } else {
                items(filtered, key = { it.entryId }) { fav ->
                    val isLearned = fav.learningStatus == FavoriteWordEntity.LEARNING_STATUS_LEARNED
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEntry(fav.entryId) }
                            .testTag("favorite_card_${fav.entryId}"),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(
                            1.dp,
                            if (isLearned) semantic.verifiedText.copy(alpha = 0.45f) else semantic.divider
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = fav.headword,
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Surface(
                                            color = semantic.goldContainer,
                                            shape = MaterialTheme.shapes.extraSmall,
                                            modifier = Modifier.clickable { editingFolderFor = fav }
                                        ) {
                                            Text(
                                                text = fav.folderTag,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = semantic.onGoldContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                        Surface(
                                            color = if (isLearned) semantic.verifiedContainer else MaterialTheme.colorScheme.secondaryContainer,
                                            shape = MaterialTheme.shapes.extraSmall,
                                            modifier = Modifier
                                                .clickable {
                                                    val next = if (isLearned) {
                                                        FavoriteWordEntity.LEARNING_STATUS_STILL_LEARNING
                                                    } else {
                                                        FavoriteWordEntity.LEARNING_STATUS_LEARNED
                                                    }
                                                    onUpdateLearningStatus(fav.entryId, next)
                                                }
                                                .testTag("notebook_status_toggle_${fav.entryId}")
                                        ) {
                                            Text(
                                                text = if (isLearned) "Learned" else "Still Learning",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isLearned) semantic.verifiedText else MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = fav.primaryTranslation,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row {
                                    IconButton(
                                        onClick = { onSpeak(fav.headword, fav.language) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak ${fav.headword}")
                                    }
                                    IconButton(
                                        onClick = {
                                            noteDraft = fav.personalNote
                                            editingNoteFor = fav
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("edit_note_${fav.entryId}")
                                    ) {
                                        Icon(Icons.Filled.EditNote, contentDescription = "Edit note for ${fav.headword}")
                                    }
                                    IconButton(
                                        onClick = { onRemoveFavorite(fav.entryId) },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("remove_fav_${fav.entryId}")
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove ${fav.headword}")
                                    }
                                }
                            }
                            if (fav.personalNote.isNotBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    shape = MaterialTheme.shapes.small,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Note: ${fav.personalNote}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    editingFolderFor?.let { target ->
        AlertDialog(
            onDismissRequest = { editingFolderFor = null },
            title = { Text("Move '${target.headword}' to Folder") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    availableFolders.forEach { folder ->
                        OutlinedButton(
                            onClick = {
                                onUpdateFolder(target.entryId, folder)
                                editingFolderFor = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(folder)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingFolderFor = null }) { Text("Close") }
            }
        )
    }

    editingNoteFor?.let { target ->
        AlertDialog(
            onDismissRequest = { editingNoteFor = null },
            title = { Text("Personal Note for '${target.headword}'") },
            text = {
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it },
                    label = { Text("Memory cue, sample sentence, or context") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNote(target.entryId, noteDraft)
                        editingNoteFor = null
                    }
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingNoteFor = null }) { Text("Cancel") }
            }
        )
    }

    if (showCreateFolderDialog) {
        AlertDialog(
            onDismissRequest = { showCreateFolderDialog = false },
            title = { Text("Create Custom Folder") },
            text = {
                OutlinedTextField(
                    value = newFolderName,
                    onValueChange = { newFolderName = it },
                    label = { Text("Folder name (e.g., Medical, Work)") },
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

private enum class HistoryCategory {
    DICTIONARY,
    TRANSLATIONS
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    history: List<SearchHistoryEntity>,
    translationHistory: List<TranslationHistoryEntity> = emptyList(),
    onSearchAgain: (String, String?, LanguageDirection) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    onToggleTranslationSaved: (Long, Boolean) -> Unit = { _, _ -> },
    onDeleteTranslationItem: (Long) -> Unit = {},
    onClearTranslationHistory: () -> Unit = {},
    onOpenDictionaryEntry: (String) -> Unit = {},
    onSpeak: (String, String) -> Unit = { _, _ -> },
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current
    var category by remember { mutableStateOf(HistoryCategory.DICTIONARY) }
    var savedTranslationsOnly by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

    val displayedTranslations = remember(translationHistory, savedTranslationsOnly) {
        if (savedTranslationsOnly) translationHistory.filter { it.isSaved } else translationHistory
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Search History",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = if (category == HistoryCategory.DICTIONARY)
                                "Tap any word to search again offline"
                            else
                                "Saved translations & offline dictionary comparisons",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    val hasItems = if (category == HistoryCategory.DICTIONARY) history.isNotEmpty() else translationHistory.isNotEmpty()
                    if (hasItems) {
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_history_btn")
                        ) {
                            Text("Clear All")
                        }
                    }
                }
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = category == HistoryCategory.DICTIONARY,
                        onClick = { category = HistoryCategory.DICTIONARY },
                        label = { Text("Dictionary (${history.size})") },
                        modifier = Modifier.testTag("history_tab_dictionary")
                    )
                    FilterChip(
                        selected = category == HistoryCategory.TRANSLATIONS,
                        onClick = { category = HistoryCategory.TRANSLATIONS },
                        label = { Text("Translations (${translationHistory.size})") },
                        modifier = Modifier.testTag("history_tab_translations")
                    )
                    if (category == HistoryCategory.TRANSLATIONS) {
                        FilterChip(
                            selected = savedTranslationsOnly,
                            onClick = { savedTranslationsOnly = !savedTranslationsOnly },
                            label = { Text("Bookmarked") },
                            modifier = Modifier.testTag("history_filter_saved_translations")
                        )
                    }
                }
            }

            if (category == HistoryCategory.DICTIONARY) {
                if (history.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            icon = Icons.Filled.History,
                            title = "No Search History",
                            subtitle = "Your offline dictionary lookups appear here for fast one-tap recall."
                        )
                    }
                } else {
                    items(history, key = { it.id }) { item ->
                        val dir = LanguageDirection.entries.firstOrNull { it.code == item.direction }
                            ?: LanguageDirection.EN_TO_TL
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSearchAgain(item.query, item.entryId, dir) }
                                .testTag("history_card_${item.id}"),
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
                                        text = item.query,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "${dir.label} • ${formatter.format(Date(item.searchedAt))}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteItem(item.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove history entry")
                                }
                            }
                        }
                    }
                }
            } else {
                if (displayedTranslations.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            icon = Icons.Filled.Translate,
                            title = if (savedTranslationsOnly) "No Bookmarked Translations" else "No Translation History Yet",
                            subtitle = "Translations run in the Translator screen are saved here locally for offline comparison, copying, and sharing."
                        )
                    }
                } else {
                    items(displayedTranslations, key = { "tr_${it.id}" }) { tr ->
                        val comparisons = remember(tr.dictionaryComparisonJson) {
                            SmartSearchEngine.decodeComparisonsJson(tr.dictionaryComparisonJson)
                        }
                        val dir = LanguageDirection.entries.firstOrNull { it.code == tr.direction }
                            ?: LanguageDirection.EN_TO_TL

                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("translation_history_card_${tr.id}"),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(
                                1.dp,
                                if (tr.isSaved) semantic.accentGold.copy(alpha = 0.6f) else semantic.divider
                            )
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
                                    Text(
                                        text = "${dir.label} • ${tr.registerLabel} • ${formatter.format(Date(tr.createdAt))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = semantic.accentGold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Row {
                                        IconButton(
                                            onClick = { onToggleTranslationSaved(tr.id, !tr.isSaved) },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("bookmark_translation_${tr.id}")
                                        ) {
                                            Icon(
                                                imageVector = if (tr.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                                contentDescription = if (tr.isSaved) "Remove translation bookmark" else "Save translation",
                                                tint = if (tr.isSaved) semantic.accentGold else MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = { onDeleteTranslationItem(tr.id) },
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Icon(Icons.Filled.Close, contentDescription = "Delete translation entry")
                                        }
                                    }
                                }

                                Text(
                                    text = tr.sourceText,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = tr.translatedText,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                if (tr.literalTranslation.isNotBlank()) {
                                    Text(
                                        text = "Literal: ${tr.literalTranslation}",
                                        style = MaterialTheme.typography.bodySmall.copy(fontStyle = FontStyle.Italic),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                if (comparisons.isNotEmpty()) {
                                    HorizontalDivider(color = semantic.divider)
                                    Text(
                                        text = "Offline Dictionary Word Meanings",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = semantic.verifiedText
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        comparisons.forEach { cmp ->
                                            AssistChip(
                                                onClick = {
                                                    if (cmp.entryId.isNotBlank()) {
                                                        onOpenDictionaryEntry(cmp.entryId)
                                                    }
                                                },
                                                label = { Text("${cmp.headword}: ${cmp.verifiedMeaning}") }
                                            )
                                        }
                                    }
                                }

                                var copiedId by remember(tr.id) { mutableStateOf(false) }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = { onSpeak(tr.translatedText, dir.targetLang) },
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = "Speak translation")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            clipboardManager.setText(
                                                AnnotatedString("${tr.sourceText}\n→ ${tr.translatedText}")
                                            )
                                            copiedId = true
                                        }
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(if (copiedId) "Copied" else "Copy")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    "${tr.sourceText}\n\nTranslation (${dir.label}):\n${tr.translatedText}"
                                                )
                                            }
                                            runCatching {
                                                context.startActivity(Intent.createChooser(shareIntent, "Share Translation"))
                                            }
                                        }
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Share")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = {
                Text(
                    if (category == HistoryCategory.DICTIONARY) "Clear Search History?"
                    else "Clear Translation History?"
                )
            },
            text = {
                Text(
                    if (category == HistoryCategory.DICTIONARY)
                        "This permanently deletes your local dictionary search history entries."
                    else
                        "This deletes all saved and recent local translation history entries."
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (category == HistoryCategory.DICTIONARY) onClearAll()
                    else onClearTranslationHistory()
                    showClearDialog = false
                }) {
                    Text("Clear")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("Cancel") }
            }
        )
    }
}
