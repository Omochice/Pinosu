package io.github.omochice.pinosu.feature.feed.data.local

import androidx.datastore.core.Serializer
import kotlinx.serialization.Serializable

/**
 * Feed items the user has read, kept between app runs
 *
 * @property lastSeenByFeed For each feed URL, the identifier of each read item of that feed with
 *   when the item was last known to be in the feed, in milliseconds since the epoch
 */
@Serializable data class ReadItems(val lastSeenByFeed: Map<String, Map<String, Long>> = emptyMap())

/** DataStore serializer storing [ReadItems] as JSON */
val ReadItemsSerializer: Serializer<ReadItems> =
    JsonDataStoreSerializer(
        serializer = ReadItems.serializer(),
        description = "read items",
        defaultValue = ReadItems(),
    )
