package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import javax.inject.Inject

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

  /** The timeline of every subscribed feed, which the screen shows and acts on */
  internal val timeline =
      ScreenTimeline(
          load = { mode -> loadFeedTimeline(mode) },
          loadedItems = loadedItems,
          readItemStores = readItemStores,
          displayModes = observeDisplayMode(),
          scope = viewModelScope,
          afterLoad = OrderedReadItemWrites::forgetDeparted,
      )
}
