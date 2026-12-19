package io.github.omochice.pinosu.feature.feed.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Implementation of [ReadItemVisibilityRepository] keeping the choice in SharedPreferences
 *
 * The choice is a display preference like the list and grid display mode, so it is kept across
 * logout as that one is, rather than deleted with the read items. It is a singleton so that every
 * screen observes the one flow a choice is published to.
 */
@Singleton
class LocalReadItemVisibilityRepository
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
) : ReadItemVisibilityRepository {

  private val sharedPreferences: SharedPreferences by lazy {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  private val _showsReadItems =
      MutableStateFlow(sharedPreferences.getBoolean(KEY_SHOWS_READ_ITEMS, false))

  override val showsReadItems: StateFlow<Boolean> = _showsReadItems.asStateFlow()

  override fun setShowsReadItems(shows: Boolean) {
    sharedPreferences.edit { putBoolean(KEY_SHOWS_READ_ITEMS, shows) }
    _showsReadItems.value = shows
  }

  private companion object {
    const val PREFS_NAME = "pinosu_feed"
    const val KEY_SHOWS_READ_ITEMS = "shows_read_items"
  }
}
