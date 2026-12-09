package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import com.example.data.database.entities.FavoriteWordEntity
import com.example.data.database.entities.SearchHistoryEntity
import com.example.data.preferences.LanguageDirection
import com.example.ui.components.EditorialEmptyState
import com.example.ui.theme.LocalLinguaSemanticColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FavoritesScreen(
    favorites: List<FavoriteWordEntity>,
    isSignedIn: Boolean,
    syncInProgress: Boolean,
    onOpenEntry: (String) -> Unit,
    onRemoveFavorite: (String) -> Unit,
    onUpdateFolder: (String, String) -> Unit,
    onSpeak: (String, String) -> Unit,
    onSyncNow: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    var selectedFolder by remember { mutableStateOf("All") }
    var filterText by remember { mutableStateOf("") }
    var editingFolderFor by remember { mutableStateOf<FavoriteWordEntity?>(null) }

    val folders = remember(favorites) {
        (listOf("All", "General", "Core Verbs", "Cultural", "Academic") + favorites.map { it.folderTag })
            .distinct()
    }

    val filtered = remember(favorites, selectedFolder, filterText) {
        favorites.filter { fav ->
            val matchesFolder = selectedFolder == "All" || fav.folderTag == selectedFolder
            val matchesText = filterText.isBlank() ||
                fav.headword.contains(filterText, ignoreCase = true) ||
                fav.primaryTranslation.contains(filterText, ignoreCase = true)
            matchesFolder && matchesText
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
                    Column {
                        Text(
                            text = "Saved Favorites",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Organize vocabulary offline and sync with Cloud Firestore",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                                text = if (isSignedIn) "Cloud Sync Ready" else "Local Room Storage Only",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (isSignedIn) "Sync saved words across devices." else "Sign in via Settings to back up favorites to Cloud Firestore.",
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
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Filter saved words...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium
                )
            }

            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    folders.forEach { folder ->
                        FilterChip(
                            selected = selectedFolder == folder,
                            onClick = { selectedFolder = folder },
                            label = { Text(folder) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EditorialEmptyState(
                        icon = Icons.Filled.Bookmark,
                        title = "No Saved Words Yet",
                        subtitle = "Tap the bookmark icon on any dictionary entry to organize words into folders."
                    )
                }
            } else {
                items(filtered, key = { it.entryId }) { fav ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenEntry(fav.entryId) }
                            .testTag("favorite_card_${fav.entryId}"),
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                }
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
                                    onClick = { onRemoveFavorite(fav.entryId) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("remove_fav_${fav.entryId}")
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Remove ${fav.headword}")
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Core Verbs", "Cultural", "Academic", "Travel").forEach { folder ->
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
}

@Composable
fun HistoryScreen(
    history: List<SearchHistoryEntity>,
    onSearchAgain: (String, String?, LanguageDirection) -> Unit,
    onDeleteItem: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val semantic = LocalLinguaSemanticColors.current
    var showClearDialog by remember { mutableStateOf(false) }
    val formatter = remember { SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()) }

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
                    Column {
                        Text(
                            text = "Search History",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tap any word to search again",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (history.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_history_btn")
                        ) {
                            Text("Clear All")
                        }
                    }
                }
            }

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
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("Clear Search History?") },
            text = { Text("This permanently deletes your local search history entries.") },
            confirmButton = {
                Button(onClick = {
                    onClearAll()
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
