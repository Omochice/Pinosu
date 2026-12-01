package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import javax.inject.Inject

/**
 * What the device keeps about the items the user has read, which a screen showing a timeline hands
 * to its read actions together
 *
 * @property readItems Repository keeping which items the user has read
 * @property visibility Repository remembering whether timelines show read items
 */
data class ReadItemStores
@Inject
constructor(
    val readItems: ReadItemRepository,
    val visibility: ReadItemVisibilityRepository,
)
