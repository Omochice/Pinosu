package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/**
 * ViewModel for the feed timeline screen
 *
 * @param loadFeedTimeline UseCase that builds the timeline from the user's subscriptions
 * @param loadedItems Holder the shown items are handed to, so the reader can open them
 * @param readItems Repository keeping which items the user has read
 * @param readItemVisibility Repository remembering whether the timeline shows read items
 * @param observeDisplayMode UseCase observing whether to lay the timeline out as a list or a grid
 */
@HiltViewModel
class FeedViewModel
@Inject
constructor(
    loadFeedTimeline: LoadFeedTimelineUseCase,
    loadedItems: LoadedFeedItems,
    readItems: ReadItemRepository,
    private val readItemVisibility: ReadItemVisibilityRepository,
    observeDisplayMode: ObserveDisplayModeUseCase,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(FeedUiState(showsReadItems = readItemVisibility.showsReadItems()))
  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private val readItemWrites = OrderedReadItemWrites(readItems, viewModelScope)

  private var markingOnOffer: OrderedReadItemWrites.Marking? = null

  private val timelineLoads =
      FeedTimelineLoads(
          load = { mode ->
            loadFeedTimeline(mode).onSuccess { readItemWrites.forgetDeparted(it) }
          },
          loadedItems = loadedItems,
          readItemWrites = readItemWrites,
          uiState = _uiState,
          scope = viewModelScope,
      )

  init {
    observeDisplayMode()
        .onEach { mode -> _uiState.update { it.copy(displayMode = mode) } }
        .launchIn(viewModelScope)
    timelineLoads.start(FeedFetchMode.Normal)
  }

  /**
   * Reload the timeline, keeping the current content visible until the reload finishes
   *
   * Every feed is asked for again, even one whose server said a copy kept earlier is still current,
   * because the user pulled to refresh to see what is new now.
   */
  fun refresh() {
    timelineLoads.refresh()
  }

  /**
   * Reload the timeline because something it shows was changed from another screen
   *
   * Unlike [refresh], a load already running is restarted, because it may have read what was there
   * before the change.
   */
  fun reloadAfterOutsideChange() {
    timelineLoads.cancel()
    _uiState.update { it.copy(isRefreshing = it.content != FeedUiState.Content.Loading) }
    timelineLoads.start(FeedFetchMode.Normal)
  }

  /**
   * Select the tab of a category
   *
   * @param category Category whose tab the user selected, or null for the tab showing every feed
   */
  fun selectCategory(category: String?) {
    _uiState.update { it.copy(selectedCategory = category) }
  }

  /**
   * Mark an item read because the user opened it
   *
   * The item leaves an offer to undo a marking that holds it, because undoing it afterwards would
   * turn an item the user has just read unread; the rest of that marking stays on offer.
   *
   * @param item Item the user opened
   */
  fun markOpened(item: FeedItem) {
    _uiState.update {
      it.copy(
          readItems = it.readItems + item.key,
          undoableRead = it.undoableRead - item.key,
      )
    }
    readItemWrites.markRead(setOf(item.key))
  }

  /**
   * Mark an item read because the user asked for it, which takes it out of a timeline hiding read
   * items at once, and offer to undo it
   *
   * Only this marking stays on offer: an earlier one can no longer be undone.
   *
   * @param item Item the user marked
   */
  fun markRead(item: FeedItem) {
    _uiState.update {
      it.copy(
          readItems = it.readItems + item.key,
          hiddenItems = it.hiddenItems + item.key,
          undoableRead = setOf(item.key),
      )
    }
    markingOnOffer =
        readItemWrites.markRead(setOf(item.key)) { found ->
          _uiState.update { it.foundRead(found) }
        }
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
    val items = _uiState.value.let { it.unreadIn(it.selectedCategory) }
    if (items.isEmpty()) return
    _uiState.update {
      it.copy(
          readItems = it.readItems + items,
          hiddenItems = it.hiddenItems + items,
          undoableRead = items,
      )
    }
    markingOnOffer =
        readItemWrites.markRead(items) { found -> _uiState.update { it.foundRead(found) } }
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
    val offered = _uiState.value.undoableRead
    val marking = markingOnOffer
    if (marking != null && offered.isNotEmpty() && items.containsAll(offered)) {
      _uiState.update {
        it.copy(
            readItems = it.readItems - offered,
            hiddenItems = it.hiddenItems - offered,
            undoableRead = emptySet(),
        )
      }
      readItemWrites.markUnread(marking, offered)
      markingOnOffer = null
    }
  }

  /**
   * Stop offering to undo a marking, if it is still the one on offer
   *
   * @param items Items of the marking, as offered when the user was asked
   */
  fun dismissUndo(items: Set<FeedItemKey>) {
    _uiState.update {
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
    _uiState.update { it.copy(showsReadItems = shows, hiddenItems = it.readItems) }
  }

  /**
   * Switch between showing and hiding the items the user has read
   *
   * What is reversed is the choice in effect when this is called, not the one the screen last drew,
   * so that two taps in a row cancel out.
   */
  fun toggleReadItems() {
    showReadItems(!_uiState.value.showsReadItems)
  }
}
