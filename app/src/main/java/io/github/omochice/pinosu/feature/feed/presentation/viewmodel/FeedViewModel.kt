package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel for the feed timeline screen
 *
 * @param loadFeedTimeline UseCase that builds the timeline from the user's subscriptions
 * @param loadedItems Holder the shown items are handed to, so the reader can open them
 * @param readItemStores What the device keeps about the items the user has read
 * @param observeDisplayMode UseCase observing whether to lay the timeline out as a list or a grid
 */
@HiltViewModel
class FeedViewModel
@Inject
constructor(
    loadFeedTimeline: LoadFeedTimelineUseCase,
    loadedItems: LoadedFeedItems,
    readItemStores: ReadItemStores,
    observeDisplayMode: ObserveDisplayModeUseCase,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(FeedUiState(showsReadItems = readItemStores.visibility.showsReadItems.value))
  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private val readItemWrites = OrderedReadItemWrites(readItemStores.readItems, viewModelScope)

  /** What the user does about read items on this timeline */
  internal val readActions = FeedReadActions(_uiState, readItemWrites, readItemStores.visibility)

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
    readItemStores.visibility.showsReadItems
        .onEach(readActions::followShowsReadItems)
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
   * Reload the timeline because the feeds it shows were changed from another screen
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
   * Show the read items the device keeps, because another screen changed them and nothing else
   *
   * Unlike [reloadAfterOutsideChange], no feed is fetched, because the change leaves what the feeds
   * carry as it was. Items read since the timeline loaded stop being kept in place, as after a
   * load.
   */
  fun rereadReadItems() {
    viewModelScope.launch {
      readItemWrites.whenStored { read ->
        _uiState.update { it.copy(readItems = read, hiddenItems = read) }
      }
    }
  }

  /**
   * Select the tab of a category
   *
   * @param category Category whose tab the user selected, or null for the tab showing every feed
   */
  fun selectCategory(category: String?) {
    _uiState.update { it.copy(selectedCategory = category) }
  }
}
