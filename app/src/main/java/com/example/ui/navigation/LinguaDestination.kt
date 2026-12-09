package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Spellcheck
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Spellcheck
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.ui.graphics.vector.ImageVector

enum class LinguaDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val isPrimaryBottomTab: Boolean,
    val showInNavigationRail: Boolean = true
) {
    HOME(
        route = "home",
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        isPrimaryBottomTab = true
    ),
    DICTIONARY(
        route = "dictionary",
        label = "Dictionary",
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook,
        isPrimaryBottomTab = true
    ),
    TRANSLATOR(
        route = "translator",
        label = "Translator",
        selectedIcon = Icons.Filled.Translate,
        unselectedIcon = Icons.Outlined.Translate,
        isPrimaryBottomTab = true
    ),
    GRAMMAR(
        route = "grammar",
        label = "Grammar",
        selectedIcon = Icons.Filled.Spellcheck,
        unselectedIcon = Icons.Outlined.Spellcheck,
        isPrimaryBottomTab = true
    ),
    VOCABULARY(
        route = "vocabulary",
        label = "Vocabulary",
        selectedIcon = Icons.Filled.School,
        unselectedIcon = Icons.Outlined.School,
        isPrimaryBottomTab = true
    ),
    FAVORITES(
        route = "favorites",
        label = "Favorites",
        selectedIcon = Icons.Filled.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder,
        isPrimaryBottomTab = false
    ),
    HISTORY(
        route = "history",
        label = "History",
        selectedIcon = Icons.Filled.History,
        unselectedIcon = Icons.Outlined.History,
        isPrimaryBottomTab = false
    ),
    SETTINGS(
        route = "settings",
        label = "Settings",
        selectedIcon = Icons.Filled.Settings,
        unselectedIcon = Icons.Outlined.Settings,
        isPrimaryBottomTab = false
    ),
    APP_CHECK_SETUP(
        route = "settings/app_check_setup",
        label = "App Check Setup",
        selectedIcon = Icons.Filled.Security,
        unselectedIcon = Icons.Outlined.Security,
        isPrimaryBottomTab = false,
        showInNavigationRail = false
    );

    companion object {
        fun fromRoute(route: String?): LinguaDestination {
            return entries.firstOrNull { it.route == route }
                ?: entries.sortedByDescending { it.route.length }
                    .firstOrNull { route?.startsWith(it.route) == true }
                ?: HOME
        }
    }
}
