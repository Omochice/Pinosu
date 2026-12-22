package io.github.omochice.pinosu.feature.bookmark.presentation.ui

/**
 * Whether a list is scrolled close enough to its end to load the next page
 *
 * @param lastVisibleIndex Index of the last visible item, or null when nothing is visible
 * @param totalItemsCount Number of items in the list
 */
internal fun isNearEnd(lastVisibleIndex: Int?, totalItemsCount: Int): Boolean =
    lastVisibleIndex != null && lastVisibleIndex >= totalItemsCount - 2
