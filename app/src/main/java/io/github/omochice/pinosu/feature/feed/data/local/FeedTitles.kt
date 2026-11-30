package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.Serializer
import kotlinx.serialization.Serializable

/**
 * Titles of subscribed feeds kept between app runs
 *
 * @property titleByFeed Title of each feed, keyed by feed URL as subscribed
 */
@Serializable data class FeedTitles(val titleByFeed: Map<String, String> = emptyMap())

/** DataStore serializer storing [FeedTitles] as JSON */
val FeedTitlesSerializer: Serializer<FeedTitles> =
    JsonDataStoreSerializer(
        serializer = FeedTitles.serializer(),
        description = "feed titles",
        defaultValue = FeedTitles(),
    )
