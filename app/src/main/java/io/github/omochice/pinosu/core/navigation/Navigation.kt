package io.github.omochice.pinosu.core.navigation

import kotlinx.serialization.Serializable

sealed interface Route

/** Login screen route */
@Serializable object Login : Route

/** Main screen route */
@Serializable object Main : Route

/** Bookmark list screen route */
@Serializable object Bookmark : Route

/** Feed timeline screen route */
@Serializable object Feed : Route

/** Subscribed feeds screen route */
@Serializable object FeedSubscriptions : Route

/**
 * Feed item reader screen route
 *
 * The item itself is not carried because its body can be too large for a route.
 *
 * @property feedUrl URL of the feed the item belongs to
 * @property itemId Identifier of the item within its feed
 */
@Serializable data class FeedItemReader(val feedUrl: String, val itemId: String) : Route

/**
 * Route of the timeline of one subscribed feed
 *
 * @property feedUrl URL of the feed, as subscribed
 * @property title Name the subscription list shows the feed by, shown as the screen title
 */
@Serializable data class SingleFeedTimeline(val feedUrl: String, val title: String) : Route

/** License screen route */
@Serializable object License : Route

/** App info screen route */
@Serializable object AppInfo : Route

/**
 * Post bookmark screen route
 *
 * @property sharedUrl Pre-filled URL from share intent, or null
 * @property sharedComment Pre-filled comment from share intent, or null
 * @property sharedTitle Pre-filled title for a new bookmark, or null
 * @property editUrl URL of the bookmark being edited (without scheme), or null for new bookmark
 * @property editTitle Title of the bookmark being edited, or null for new bookmark
 * @property editCategories Categories of the bookmark being edited, or null
 * @property editComment Comment of the bookmark being edited, or null
 */
@Serializable
data class PostBookmark(
    val sharedUrl: String? = null,
    val sharedComment: String? = null,
    val sharedTitle: String? = null,
    val editUrl: String? = null,
    val editTitle: String? = null,
    val editCategories: List<String>? = null,
    val editComment: String? = null,
) : Route

/**
 * Bookmark detail screen route
 *
 * @property eventId Event ID of the kind 39701 bookmark
 * @property authorPubkey Hex-encoded public key of the bookmark author
 * @property identifier The bookmark identifier (URL without scheme)
 * @property title Bookmark title, or null if not available
 * @property content Bookmark event content (author's comment)
 * @property createdAt Unix timestamp of the bookmark event
 * @property urls List of bookmark URLs
 * @property imageUrl OGP image URL, or null if not available
 * @property categories List of category strings from t-tags
 */
@Serializable
data class BookmarkDetail(
    val eventId: String,
    val authorPubkey: String,
    val identifier: String,
    val title: String? = null,
    val content: String = "",
    val createdAt: Long = 0L,
    val urls: List<String> = emptyList(),
    val imageUrl: String? = null,
    val categories: List<String> = emptyList(),
) : Route

/** Settings screen route */
@Serializable object Settings : Route
