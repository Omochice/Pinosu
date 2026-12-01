package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import kotlinx.coroutines.flow.MutableStateFlow

/** The choice kept in memory, standing for the one the device keeps */
internal class FakeReadItemVisibilityRepository : ReadItemVisibilityRepository {

  override val showsReadItems = MutableStateFlow(false)

  override fun setShowsReadItems(shows: Boolean) {
    showsReadItems.value = shows
  }
}
