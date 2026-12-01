package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.core.navigation.SingleFeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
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
      MutableStateFlow(FeedUiState(showsReadItems = readItemVisibility.showsReadItems.value))
  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private val _hasChangedReadItems = MutableStateFlow(false)

  /**
   * Whether the read items or the choice of showing them changed since the screen opened, which a
   * timeline loaded before has not seen
   */
  val hasChangedReadItems: StateFlow<Boolean> = _hasChangedReadItems.asStateFlow()

  private val readItemWrites = OrderedReadItemWrites(readItems, viewModelScope)

  /** What the user does about read items on this timeline */
  internal val readActions =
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
    readItemVisibility.showsReadItems
        .onEach(readActions::followShowsReadItems)
        .launchIn(viewModelScope)
    timelineLoads.start(FeedFetchMode.Normal)
  }

  /**
   * Fetch the feed again because the user pulled to refresh, as [FeedTimelineLoads.refresh] does
   */
  fun refresh() {
    timelineLoads.refresh()
  }

  /** Creates the ViewModel for one route */
  @AssistedFactory
  interface Factory {

    /** Create the ViewModel for [route] */
    fun create(route: SingleFeedTimeline): SingleFeedTimelineViewModel
  }
}
