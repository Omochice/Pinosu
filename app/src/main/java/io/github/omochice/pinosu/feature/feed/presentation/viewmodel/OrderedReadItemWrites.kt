package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Stores what the user does to the read items in the order it was done, without making the caller
 * wait for the store
 *
 * The caller shows a change at once and hands it over to be stored. Reading the store back is
 * therefore only safe once every change handed over is in it, which [whenStored] waits for; a read
 * taken earlier would show a change the user already sees as not made.
 *
 * A change the device fails to store is not reported, because the caller has shown it already and
 * can do nothing about it: the next load shows what the store holds.
 *
 * @param repository Repository the changes are stored in
 * @param scope Scope the changes are stored in
 */
internal class OrderedReadItemWrites(
    private val repository: ReadItemRepository,
    private val scope: CoroutineScope,
) {

  /**
   * Held by whoever writes or reads the store. It keeps the changes going into the store one at a
   * time, in the order they were handed over, and keeps a change from being stored while
   * [whenStored] reads, so that a read cannot miss a change without noticing.
   */
  private val storeLock = Mutex()

  private val changesNotStored = MutableStateFlow(0)

  /**
   * Store that items are read
   *
   * @param items Items the user has read
   */
  fun markRead(items: Set<FeedItemKey>) = store { repository.markRead(items) }

  /**
   * Store that items are unread again
   *
   * @param items Items to take back from the read items
   */
  fun markUnread(items: Set<FeedItemKey>) = store { repository.markUnread(items) }

  /**
   * Forget the read items that left their feeds long ago
   *
   * @param timeline Timeline just loaded
   */
  suspend fun forgetDeparted(timeline: FeedTimeline) {
    storeLock.withLock { repository.forgetDeparted(timeline) }
  }

  /**
   * Give the read items the store holds, once it holds every change handed over so far
   *
   * @param publish Called with the read items, without suspending after they were read, so that no
   *   change can come between reading them and showing them
   */
  suspend fun whenStored(publish: (Set<FeedItemKey>) -> Unit) {
    var isPublished = false
    while (!isPublished) {
      changesNotStored.first { it == 0 }
      storeLock.withLock {
        val read = repository.readItems()
        if (changesNotStored.value == 0) {
          publish(read)
          isPublished = true
        }
      }
    }
  }

  private fun store(change: suspend () -> Unit) {
    changesNotStored.update { it + 1 }
    scope.launch {
      try {
        storeLock.withLock { change() }
      } finally {
        changesNotStored.update { it - 1 }
      }
    }
  }
}
