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

  private val readActions = FeedReadActions(_uiState, readItemWrites, readItemVisibility)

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
   * before the change. The remembered choice of whether to show read items is followed again,
   * because that screen may have changed it.
   */
  fun reloadAfterOutsideChange() {
    timelineLoads.cancel()
    _uiState.update {
      it.copy(
          isRefreshing = it.content != FeedUiState.Content.Loading,
          showsReadItems = readItemVisibility.showsReadItems(),
      )
    }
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
   * Mark an item read because the user opened it, as [FeedReadActions.markOpened] tells
   *
   * @param item Item the user opened
   */
  fun markOpened(item: FeedItem) {
    readActions.markOpened(item)
  }

  /**
   * Mark an item read because the user asked for it, and offer to undo it, as
   * [FeedReadActions.markRead] tells
   *
   * @param item Item the user marked
   */
  fun markRead(item: FeedItem) {
    readActions.markRead(item)
  }

  /**
   * Mark every unread item the selected tab shows read, and offer to undo it, as
   * [FeedReadActions.markTabRead] tells
   */
  fun markTabRead() {
    readActions.markTabRead()
  }

  /**
   * Take back a marking as read, if it is still the one on offer, as [FeedReadActions.undoMarkRead]
   * tells
   *
   * @param items Items of the marking, as offered when the user was asked
   */
  fun undoMarkRead(items: Set<FeedItemKey>) {
    readActions.undoMarkRead(items)
  }

  /**
   * Stop offering to undo a marking, if it is still the one on offer
   *
   * @param items Items of the marking, as offered when the user was asked
   */
  fun dismissUndo(items: Set<FeedItemKey>) {
    readActions.dismissUndo(items)
  }

  /**
   * Choose whether the timeline shows the items the user has read, and remember the choice, as
   * [FeedReadActions.showReadItems] tells
   *
   * @param shows Whether the timeline shows read items
   */
  fun showReadItems(shows: Boolean) {
    readActions.showReadItems(shows)
  }

  /**
   * Switch between showing and hiding the items the user has read, reversing the choice in effect
   * when this is called
   */
  fun toggleReadItems() {
    readActions.toggleReadItems()
  }
}
