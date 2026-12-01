package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.core.navigation.SingleFeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedItemsUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update

/**
 * ViewModel for the timeline of one subscribed feed
 *
 * The timeline has no category tabs, so the tab of every feed in its [uiState] is the whole of it.
 * Read items are forgotten only by the timeline of every feed, because a timeline holding one feed
 * cannot tell which read items of the other feeds left them.
 *
 * @param route Route naming the feed
 * @param loadFeedItems UseCase that fetches the feed
 * @param loadedItems Holder the shown items are handed to, so the reader can open them
 * @param readItems Repository keeping which items the user has read
 * @param readItemVisibility Repository remembering whether timelines show read items
 * @param observeDisplayMode UseCase observing whether to lay the timeline out as a list or a grid
 */
@HiltViewModel(assistedFactory = SingleFeedTimelineViewModel.Factory::class)
class SingleFeedTimelineViewModel
@AssistedInject
constructor(
    @Assisted route: SingleFeedTimeline,
    loadFeedItems: LoadFeedItemsUseCase,
    loadedItems: LoadedFeedItems,
    readItems: ReadItemRepository,
    readItemVisibility: ReadItemVisibilityRepository,
    observeDisplayMode: ObserveDisplayModeUseCase,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(FeedUiState(showsReadItems = readItemVisibility.showsReadItems()))
  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private val _hasChangedReadItems = MutableStateFlow(false)

  /**
   * Whether the read items or the choice of showing them changed since the screen opened, which a
   * timeline loaded before has not seen
   */
  val hasChangedReadItems: StateFlow<Boolean> = _hasChangedReadItems.asStateFlow()

  private val readItemWrites = OrderedReadItemWrites(readItems, viewModelScope)

  private val readActions =
      FeedReadActions(_uiState, readItemWrites, readItemVisibility) {
        _hasChangedReadItems.value = true
      }

  private val timelineLoads =
      FeedTimelineLoads(
          load = { mode ->
            loadFeedItems(route.feedUrl, mode).map { FeedTimeline(it, emptyList()) }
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
   * Fetch the feed again because the user pulled to refresh, as [FeedTimelineLoads.refresh] does
   */
  fun refresh() {
    timelineLoads.refresh()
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
   * Mark every unread item shown read, and offer to undo it, as [FeedReadActions.markTabRead] tells
   */
  fun markAllRead() {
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
   * Choose whether timelines show the items the user has read, and remember the choice, as
   * [FeedReadActions.showReadItems] tells
   *
   * @param shows Whether timelines show read items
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

  /** Creates the ViewModel for one route */
  @AssistedFactory
  interface Factory {

    /** Create the ViewModel for [route] */
    fun create(route: SingleFeedTimeline): SingleFeedTimelineViewModel
  }
}
