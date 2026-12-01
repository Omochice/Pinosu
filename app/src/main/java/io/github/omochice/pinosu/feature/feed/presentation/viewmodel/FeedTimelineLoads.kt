package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Loads the timeline into the UI state of the feed timeline screen, one load at a time
 *
 * @param loadFeedTimeline UseCase that builds the timeline from the user's subscriptions
 * @param loadedItems Holder the shown items are handed to, so the reader can open them
 * @param readItemWrites Store of the read items, read back once it holds every change handed over
 * @param uiState UI state the loaded timeline is published to
 * @param scope Scope the loads run in
 */
internal class FeedTimelineLoads(
    private val loadFeedTimeline: LoadFeedTimelineUseCase,
    private val loadedItems: LoadedFeedItems,
    private val readItemWrites: OrderedReadItemWrites,
    private val uiState: MutableStateFlow<FeedUiState>,
    private val scope: CoroutineScope,
) {

  private var job: Job? = null

  /** Whether a load is running */
  val isRunning: Boolean
    get() = job?.isActive == true

  /**
   * Load the timeline and publish it with the read items the store holds
   *
   * @param mode How the feeds are asked for
   */
  fun start(mode: FeedFetchMode) {
    job = scope.launch {
      val timeline = loadFeedTimeline(mode)
      val content = timeline.fold(onSuccess = ::toContent, onFailure = ::toError)
      val categories = orderedCategories(timeline.getOrNull()?.categories.orEmpty())
      timeline.onSuccess { readItemWrites.forgetDeparted(it) }
      readItemWrites.whenStored { read ->
        loadedItems.replace((content as? FeedUiState.Content.Loaded)?.items.orEmpty())
        uiState.update { current ->
          val selected = current.selectedCategory?.takeIf { it in categories }
          current.copy(
              content = content,
              isRefreshing = false,
              categories = categories,
              selectedCategory = selected,
              readItems = read,
              hiddenItems = read,
          )
        }
      }
    }
  }

  /** Stop the running load, if any, without publishing what it found */
  fun cancel() {
    job?.cancel()
  }
}

private fun toContent(timeline: FeedTimeline): FeedUiState.Content =
    if (timeline.items.isEmpty() && timeline.failedFeeds.isEmpty()) {
      FeedUiState.Content.Empty
    } else {
      FeedUiState.Content.Loaded(timeline.items.distinctBy(FeedItem::key), timeline.failedFeeds)
    }

private fun toError(error: Throwable): FeedUiState.Content =
    FeedUiState.Content.Error(feedLoadErrorOf(error))
