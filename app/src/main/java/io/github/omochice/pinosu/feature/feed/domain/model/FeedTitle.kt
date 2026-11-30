package io.github.omochice.pinosu.feature.feed.domain.model

/**
 * Title a subscribed feed names itself with
 *
 * @property feedUrl URL of the feed, as subscribed
 * @property title Title of the feed, never blank
 */
data class FeedTitle(val feedUrl: String, val title: String)
