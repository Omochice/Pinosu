package io.github.omochice.pinosu.feature.feed.domain.repository

import kotlinx.coroutines.flow.StateFlow

/** Remembers on this device whether the feed timelines show the items the user has read */
interface ReadItemVisibilityRepository {

  /**
   * Whether timelines show read items, again after each change; false until the user chooses to see
   * them
   */
  val showsReadItems: StateFlow<Boolean>

  /**
   * Remember the user's choice
   *
   * @param shows Whether timelines show read items
   */
  fun setShowsReadItems(shows: Boolean)
}
