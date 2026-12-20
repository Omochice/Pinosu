package io.github.omochice.pinosu.feature.settings.presentation.viewmodel

import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.settings.domain.model.LanguageMode
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.model.ThemeMode

/**
 * UI state for Settings screen.
 *
 * @property displayMode Current bookmark display mode preference
 * @property themeMode Current theme mode preference
 * @property languageMode Current language mode preference
 * @property bootstrapRelays User-configured bootstrap relay URLs
 * @property isClientTagEnabled Whether to include NIP-89 client tag in published events
 * @property startupScreen Screen the app opens on
 */
data class SettingsUiState(
    val displayMode: BookmarkDisplayMode = BookmarkDisplayMode.List,
    val themeMode: ThemeMode = ThemeMode.System,
    val languageMode: LanguageMode = LanguageMode.System,
    val bootstrapRelays: Set<String> = emptySet(),
    val isClientTagEnabled: Boolean = true,
    val startupScreen: StartupScreen = StartupScreen.Bookmarks,
)
