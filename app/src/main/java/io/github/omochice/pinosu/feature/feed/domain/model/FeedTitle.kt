package io.github.omochice.pinosu.feature.feed.domain.model

/**
 * Title a subscribed feed names itself with
 *
 * @property feedUrl URL of the feed, as subscribed
 * @property title Title of the feed, never blank
 */
data class FeedTitle(val feedUrl: String, val title: String) {

  companion object {
    /**
     * The title a feed names itself with, without the white space around it
     *
     * @param feedUrl URL of the feed, as subscribed
     * @param title Title as the feed document gives it
     * @return The title, or null when the feed has none
     */
    fun normalized(feedUrl: String, title: String): FeedTitle? =
        title.trim().takeIf { it.isNotEmpty() }?.let { FeedTitle(feedUrl, it) }
  }
}
