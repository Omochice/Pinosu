package io.github.omochice.pinosu.feature.feed.data.repository

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import javax.inject.Inject

/**
 * Implementation of [ReadItemVisibilityRepository] keeping the choice in SharedPreferences
 *
 * The choice is a display preference like the list and grid display mode, so it is kept across
 * logout as that one is, rather than deleted with the read items.
 */
class LocalReadItemVisibilityRepository
@Inject
constructor(@param:ApplicationContext private val context: Context) : ReadItemVisibilityRepository {

  private val sharedPreferences: SharedPreferences by lazy {
    context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
  }

  override fun showsReadItems(): Boolean = sharedPreferences.getBoolean(KEY_SHOWS_READ_ITEMS, false)

  override fun setShowsReadItems(shows: Boolean) {
    sharedPreferences.edit { putBoolean(KEY_SHOWS_READ_ITEMS, shows) }
  }

  private companion object {
    const val PREFS_NAME = "pinosu_feed"
    const val KEY_SHOWS_READ_ITEMS = "shows_read_items"
  }
}
