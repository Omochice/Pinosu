package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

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

  private val timeline =
      ScreenTimeline(
          load = { mode -> loadFeedTimeline(mode) },
          loadedItems = loadedItems,
          readItemStores = readItemStores,
          displayModes = observeDisplayMode(),
          scope = viewModelScope,
          afterLoad = OrderedReadItemWrites::forgetDeparted,
      )

  val uiState: StateFlow<FeedUiState> = timeline.uiState

  /** What the user does about read items on this timeline */
  internal val readActions: FeedReadActions = timeline.readActions

  /**
   * Reload the timeline, keeping the current content visible until the reload finishes
   *
   * Every feed is asked for again, even one whose server said a copy kept earlier is still current,
   * because the user pulled to refresh to see what is new now.
   */
  fun refresh() {
    timeline.refresh()
  }

  /** Reload the timeline because the feeds it shows were changed from another screen */
  fun reloadAfterOutsideChange() {
    timeline.reloadAfterOutsideChange()
  }

  /** Show the read items the device keeps, because another screen changed them and nothing else */
  fun rereadReadItems() {
    timeline.rereadReadItems()
  }

  /**
   * Select the tab of a category
   *
   * @param category Category whose tab the user selected, or null for the tab showing every feed
   */
  fun selectCategory(category: String?) {
    timeline.selectCategory(category)
  }
}
