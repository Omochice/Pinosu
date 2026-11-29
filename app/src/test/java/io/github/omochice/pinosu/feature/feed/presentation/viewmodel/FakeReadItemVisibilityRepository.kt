package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository

/** The choice kept in memory, standing for the one the device keeps */
internal class FakeReadItemVisibilityRepository : ReadItemVisibilityRepository {

  private var shows = false

  override fun showsReadItems(): Boolean = shows

  override fun setShowsReadItems(shows: Boolean) {
    this.shows = shows
  }
}
