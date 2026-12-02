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
 * @param load Builds the timeline, asking for its feeds as told
 * @param loadedItems Holder the shown items are handed to, so the reader can open them while
 *   [scope] lives
 * @param readItemStores What the device keeps about the items the user has read
 * @param displayModes Whether to lay the timeline out as a list or a grid, as it changes
 * @param scope Scope the timeline is kept in, which ends with the screen
 * @param afterLoad Called with the store of the read items and each timeline loaded, before the
 *   read items are read back for it; only a timeline holding every feed may make the store forget
 *   the read items that left their feeds, because one holding fewer cannot tell
 * @param onReadItemsChanged Called after each change the user makes to the read items here, as
 *   [FeedReadActions] tells it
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
      MutableStateFlow(FeedUiState(showsReadItems = readItemStores.visibility.showsReadItems.value))

  /** UI state of the timeline */
  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private val readItemWrites = OrderedReadItemWrites(readItemStores.readItems, scope)

  /** What the user does about read items on this timeline */
  val readActions =
      FeedReadActions(_uiState, readItemWrites, readItemStores.visibility, onReadItemsChanged)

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

  /** Reload the timeline because the user pulled to refresh, as [FeedTimelineLoads.refresh] does */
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

  /**
   * Select the tab of a category
   *
   * @param category Category whose tab the user selected, or null for the tab showing every feed
   */
  fun selectCategory(category: String?) {
    _uiState.update { it.copy(selectedCategory = category) }
  }
}
