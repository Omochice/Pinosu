package io.github.omochice.pinosu.feature.settings.domain.model

/**
 * Screen the application opens on after login.
 *
 * Determines which top-level screen is shown when the app starts.
 */
enum class StartupScreen {
  /** Open on the bookmark list. This is the default startup screen. */
  Bookmarks,

  /** Open on the feed timeline. */
  Feeds,
}
