package io.github.omochice.pinosu.feature.feed.domain.repository

/** Remembers on this device whether the feed timeline shows the items the user has read */
interface ReadItemVisibilityRepository {

  /** @return Whether the timeline shows read items; false until the user chooses to see them */
  fun showsReadItems(): Boolean

  /**
   * Remember the user's choice
   *
   * @param shows Whether the timeline shows read items
   */
  fun setShowsReadItems(shows: Boolean)
}
