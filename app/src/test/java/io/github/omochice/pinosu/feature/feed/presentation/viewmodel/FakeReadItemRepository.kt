package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import kotlinx.coroutines.CompletableDeferred

/** Read items kept in memory, standing for the ones the device keeps */
internal class FakeReadItemRepository : ReadItemRepository {

  /** What a loaded timeline told about its feeds */
  data class Presence(val present: Set<FeedItemKey>, val failedFeedUrls: Set<String>)

  private var read = emptySet<FeedItemKey>()

  /** Completed by the test to let the next [readItems] answer with what was read before it */
  var beforeAnswering: CompletableDeferred<Unit>? = null

  /** Every [forgetDeparted] call so far */
  val presences = mutableListOf<Presence>()

  /** Whether [forgetDeparted] forgets at once every read item that is not present */
  var forgetsAbsentItems = false

  override suspend fun readItems(): Set<FeedItemKey> {
    val answer = read
    beforeAnswering?.await()
    return answer
  }

  override suspend fun markRead(item: FeedItemKey) {
    read = read + item
  }

  override suspend fun markUnread(item: FeedItemKey) {
    read = read - item
  }

  override suspend fun forgetDeparted(present: Set<FeedItemKey>, failedFeedUrls: Set<String>) {
    presences += Presence(present, failedFeedUrls)
    if (forgetsAbsentItems) read = read intersect present
  }

  /** Forget every read item, as the device does when its store is lost */
  fun forgetEverything() {
    read = emptySet()
  }
}
