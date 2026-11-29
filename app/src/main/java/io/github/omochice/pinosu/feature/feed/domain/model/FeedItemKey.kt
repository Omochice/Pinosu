package io.github.omochice.pinosu.feature.feed.domain.model

/**
 * Identity of a feed item among the items of every feed
 *
 * @property feedUrl URL of the feed the item belongs to
 * @property itemId Identifier of the item within its feed
 */
data class FeedItemKey(val feedUrl: String, val itemId: String)
