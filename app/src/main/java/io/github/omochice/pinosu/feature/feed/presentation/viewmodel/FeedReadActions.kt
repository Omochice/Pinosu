package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * Applies what the user does about read items to the UI state of a screen showing a timeline, and
 * hands it over to be stored
 *
 * @param uiState UI state the changes are shown in at once
 * @param readItemWrites Store of the read items, shared with the loads of the timeline so that a
 *   load reads back every change handed over before it
 * @param readItemVisibility Repository remembering whether timelines show read items, whose choice
 *   the screen follows through [followShowsReadItems]
 * @param onChanged Called after each change to the read items, which other screens showing a
 *   timeline have not seen; a change to the choice of showing them is not one, because every
 *   timeline follows that choice through [readItemVisibility]
 */
internal class FeedReadActions(
    private val uiState: MutableStateFlow<FeedUiState>,
    private val readItemWrites: OrderedReadItemWrites,
    private val readItemVisibility: ReadItemVisibilityRepository,
    private val onChanged: () -> Unit = {},
) {

  private var markingOnOffer: OrderedReadItemWrites.Marking? = null

  /**
   * Mark an item read because the user opened it
   *
   * The item leaves an offer to undo a marking that holds it, because undoing it afterwards would
   * turn an item the user has just read unread; the rest of that marking stays on offer.
   *
   * @param item Item the user opened
   */
  fun markOpened(item: FeedItem) {
    uiState.update { state ->
      state.copy(
          readItems = state.readItems + item.key,
          undoableRead = state.undoableRead - item.key,
      )
    }
    readItemWrites.markRead(setOf(item.key))
    onChanged()
  }

  /**
   * Mark an item read because the user asked for it, and offer to undo it
   *
   * The item stays where it is until the timeline next loads, as an opened item does, so that the
   * timeline does not move under the user. Only this marking stays on offer: an earlier one can no
   * longer be undone.
   *
   * @param item Item the user marked
   */
  fun markRead(item: FeedItem) {
    uiState.update { state ->
      state.copy(
          readItems = state.readItems + item.key,
          undoableRead = setOf(item.key),
      )
    }
    markingOnOffer =
        readItemWrites.markRead(setOf(item.key)) { found -> uiState.update { it.foundRead(found) } }
    onChanged()
  }

  /**
   * Mark every unread item the selected tab shows read, which takes them out of a timeline hiding
   * read items at once, and offer to undo it
   *
   * The items are those the tab shows when this is called, not the ones the screen last drew, as
   * for [toggleReadItems]. Only the items this marks are on offer, so an item read earlier stays
   * read when it is undone. Nothing happens when the tab shows nothing unread, and an earlier offer
   * then stays.
   */
  fun markTabRead() {
    val items = uiState.value.let { it.unreadIn(it.selectedCategory) }
    if (items.isEmpty()) return
    uiState.update { state ->
      state.copy(
          readItems = state.readItems + items,
          hiddenItems = state.hiddenItems + items,
          undoableRead = items,
      )
    }
    markingOnOffer =
        readItemWrites.markRead(items) { found -> uiState.update { it.foundReadHidden(found) } }
    onChanged()
  }

  /**
   * Take back a marking as read, if it is still the one on offer to be undone
   *
   * What is taken back is what is on offer now, which leaves out the items opened since the
   * marking. An item the device held as read before the marking stays read, even when the undo
   * comes before the marking is stored.
   *
   * @param items Items of the marking, as offered when the user was asked
   */
  fun undoMarkRead(items: Set<FeedItemKey>) {
    val offered = uiState.value.undoableRead
    val marking = markingOnOffer
    if (marking != null && offered.isNotEmpty() && items.containsAll(offered)) {
      uiState.update { state ->
        state.copy(
            readItems = state.readItems - offered,
            hiddenItems = state.hiddenItems - offered,
            undoableRead = emptySet(),
        )
      }
      readItemWrites.markUnread(marking, offered)
      markingOnOffer = null
      onChanged()
    }
  }

  /**
   * Stop offering to undo a marking, if it is still the one on offer
   *
   * @param items Items of the marking, as offered when the user was asked
   */
  fun dismissUndo(items: Set<FeedItemKey>) {
    uiState.update {
      if (items.containsAll(it.undoableRead)) it.copy(undoableRead = emptySet()) else it
    }
  }

  /**
   * Choose whether the timeline shows the items the user has read, and remember the choice
   *
   * Items read since the timeline loaded stop being kept in place: they are hidden whenever read
   * items are hidden.
   *
   * @param shows Whether the timeline shows read items
   */
  fun showReadItems(shows: Boolean) {
    readItemVisibility.setShowsReadItems(shows)
    uiState.update { it.copy(areReadItemsShown = shows, hiddenItems = it.readItems) }
  }

  /**
   * Follow the remembered choice of whether timelines show read items, which another screen may
   * have changed
   *
   * Items read since the timeline loaded stop being kept in place, as when the user chooses here.
   * Nothing changes while the choice is the one in effect, so the choice made on this screen is not
   * applied twice.
   *
   * @param shows Whether timelines show read items
   */
  fun followShowsReadItems(shows: Boolean) {
    uiState.update { state ->
      if (state.areReadItemsShown == shows) {
        state
      } else {
        state.copy(areReadItemsShown = shows, hiddenItems = state.readItems)
      }
    }
  }

  /**
   * Switch between showing and hiding the items the user has read
   *
   * What is reversed is the choice in effect when this is called, not the one the screen last drew,
   * so that two taps in a row cancel out.
   */
  fun toggleReadItems() {
    showReadItems(!uiState.value.areReadItemsShown)
  }
}
