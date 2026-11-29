package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import kotlinx.coroutines.CompletableDeferred

/** Read items kept in memory, standing for the ones the device keeps */
internal class FakeReadItemRepository : ReadItemRepository {

  private var read = emptySet<FeedItemKey>()

  /** Completed by the test to let the next [readItems] answer with what was read before it */
  var beforeAnswering: CompletableDeferred<Unit>? = null

  /** Completed by the test to let the next [markRead] or [markUnread] store what it was asked */
  var beforeStoring: CompletableDeferred<Unit>? = null

  /** The timeline of every [forgetDeparted] call so far */
  val timelines = mutableListOf<FeedTimeline>()

  /** Whether [forgetDeparted] forgets at once every read item its timeline does not hold */
  var forgetsAbsentItems = false

  override suspend fun readItems(): Set<FeedItemKey> {
    val answer = read
    beforeAnswering?.await()
    return answer
  }

  override suspend fun markRead(items: Set<FeedItemKey>): Set<FeedItemKey> {
    beforeStoring?.await()
    val newlyRead = items - read
    read = read + items
    return newlyRead
  }

  override suspend fun markUnread(items: Set<FeedItemKey>) {
    beforeStoring?.await()
    read = read - items
  }

  override suspend fun forgetDeparted(timeline: FeedTimeline) {
    timelines += timeline
    if (forgetsAbsentItems) read = read intersect timeline.items.map { it.key }.toSet()
  }

  /** Forget every read item, as the device does when its store is lost */
  fun forgetEverything() {
    read = emptySet()
  }
}
