package io.github.omochice.pinosu.feature.feed.domain.repository

import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle

/**
 * Keeps the titles subscribed feeds name themselves with, on this device only
 *
 * A title that cannot be stored is not reported, because it can always be fetched from its feed
 * again.
 */
interface FeedTitleRepository {

  /**
   * Find the stored titles of the given feeds
   *
   * @param feedUrls URLs of the feeds, as subscribed
   * @return The title of each feed among [feedUrls] that has one stored, in the order of [feedUrls]
   */
  suspend fun find(feedUrls: List<String>): List<FeedTitle>

  /**
   * Store the title of one feed, keeping the titles of the others
   *
   * @param title Title just fetched
   */
  suspend fun save(title: FeedTitle)

  /**
   * Store the titles fetched for the whole subscription list
   *
   * A subscribed feed missing from [fetched] keeps the title stored for it, and a feed no longer
   * subscribed loses it.
   *
   * @param subscribedFeedUrls URLs of every subscribed feed, as subscribed
   * @param fetched Titles of the feeds just fetched
   */
  suspend fun refresh(subscribedFeedUrls: List<String>, fetched: List<FeedTitle>)
}
