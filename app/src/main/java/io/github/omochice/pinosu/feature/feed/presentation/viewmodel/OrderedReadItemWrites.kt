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
   * @param onFoundRead Called once the marking is stored with the items among [items] the store
   *   held as read already, when there are any; not called when the device fails to store it
   * @return The marking, for [markUnread] to take back
   */
  fun markRead(
      items: Set<FeedItemKey>,
      onFoundRead: (Set<FeedItemKey>) -> Unit = {},
  ): Marking {
    val marking = Marking()
    store {
      repository.markRead(items).onSuccess { newlyRead ->
        marking.stored(newlyRead)
        (items - newlyRead).takeIf { it.isNotEmpty() }?.let(onFoundRead)
      }
    }
    return marking
  }

  /**
   * Store that items a marking stored as read are unread again
   *
   * An item the store held as read before [marking] stays read, even when [marking] is not stored
   * yet, because the changes are stored in the order they were handed over.
   *
   * @param marking Marking to take back
   * @param items Items of [marking] to take back
   */
  fun markUnread(marking: Marking, items: Set<FeedItemKey>) = store {
    repository.markUnread(marking.newlyReadAmong(items))
  }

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

  /** A marking of items as read handed over to [markRead] */
  class Marking internal constructor() {

    private var newlyRead = emptySet<FeedItemKey>()

    /**
     * Remember what the marking turned read, once it is stored
     *
     * @param newlyRead Items the marking stored as read that were not read before
     */
    internal fun stored(newlyRead: Set<FeedItemKey>) {
      this.newlyRead = newlyRead
    }

    /**
     * Items among [items] the marking turned read: none until it is stored, and none when the
     * device failed to store it
     *
     * @param items Items of the marking
     */
    internal fun newlyReadAmong(items: Set<FeedItemKey>): Set<FeedItemKey> =
        items intersect newlyRead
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
