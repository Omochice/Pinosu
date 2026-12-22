package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkDisplayMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * The timeline a screen shows, loaded as the screen opens and kept in step with the read items, the
 * choice of showing them, and the display mode
 *
 * `afterLoad` runs with each timeline loaded, before the read items are read back for it. Only a
 * timeline holding every feed may use it to make the store forget the read items that left their
 * feeds, because one holding fewer cannot tell.
 */
internal class ScreenTimeline(
    load: suspend (FeedFetchMode) -> Result<FeedTimeline>,
    loadedItems: LoadedFeedItems,
    readItemStores: ReadItemStores,
    displayModes: Flow<BookmarkDisplayMode>,
    private val scope: CoroutineScope,
    afterLoad: suspend (OrderedReadItemWrites, FeedTimeline) -> Unit = { _, _ -> },
    onReadItemsChanged: () -> Unit = {},
) {

  private val _uiState =
      MutableStateFlow(
          FeedUiState(areReadItemsShown = readItemStores.visibility.showsReadItems.value)
      )

  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private val readItemWrites = OrderedReadItemWrites(readItemStores.readItems, scope)

  /** What the user does about read items on this timeline */
  val readActions =
      FeedReadActions(
          uiState = _uiState,
          readItemWrites = readItemWrites,
          readItemVisibility = readItemStores.visibility,
          onChanged = onReadItemsChanged,
      )

  private val loads =
      FeedTimelineLoads(
          load = { mode -> load(mode).onSuccess { afterLoad(readItemWrites, it) } },
          loadedItems = loadedItems,
          readItemWrites = readItemWrites,
          uiState = _uiState,
          scope = scope,
      )

  init {
    displayModes.onEach { mode -> _uiState.update { it.copy(displayMode = mode) } }.launchIn(scope)
    readItemStores.visibility.showsReadItems
        .onEach(readActions::followShowsReadItems)
        .launchIn(scope)
    loads.start(FeedFetchMode.Normal)
  }

  fun refresh() {
    loads.refresh()
  }

  /**
   * Reload the timeline because the feeds it shows were changed from another screen
   *
   * Unlike [refresh], a load already running is restarted, because it may have read what was there
   * before the change.
   */
  fun reloadAfterOutsideChange() {
    loads.cancel()
    _uiState.update { it.copy(isRefreshing = it.content != FeedUiState.Content.Loading) }
    loads.start(FeedFetchMode.Normal)
  }

  /**
   * Show the read items the device keeps, because another screen changed them and nothing else
   *
   * Unlike [reloadAfterOutsideChange], no feed is fetched, because the change leaves what the feeds
   * carry as it was. Items read since the timeline loaded stop being kept in place, as after a
   * load.
   */
  fun rereadReadItems() {
    scope.launch {
      readItemWrites.whenStored { read ->
        _uiState.update { it.copy(readItems = read, hiddenItems = read) }
      }
    }
  }

  fun selectCategory(category: String?) {
    _uiState.update { it.copy(selectedCategory = category) }
  }
}
