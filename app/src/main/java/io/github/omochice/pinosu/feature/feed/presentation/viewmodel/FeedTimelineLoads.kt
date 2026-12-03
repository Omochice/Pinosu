package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.job
import kotlinx.coroutines.launch

/**
 * Loads a timeline into the UI state of a screen showing it, one load at a time
 *
 * @param load Builds the timeline, asking for its feeds as told
 * @param loadedItems Holder the shown items are handed to, so the reader can open them while
 *   [scope] lives
 * @param readItemWrites Store of the read items, read back once it holds every change handed over
 * @param uiState UI state the loaded timeline is published to
 * @param scope Scope the loads run in, which ends with the screen
 */
internal class FeedTimelineLoads(
    private val load: suspend (FeedFetchMode) -> Result<FeedTimeline>,
    private val loadedItems: LoadedFeedItems,
    private val readItemWrites: OrderedReadItemWrites,
    private val uiState: MutableStateFlow<FeedUiState>,
    private val scope: CoroutineScope,
) {

  private var job: Job? = null

  init {
    scope.coroutineContext.job.invokeOnCompletion { loadedItems.forget(this@FeedTimelineLoads) }
  }

  /** Whether a load is running */
  val isRunning: Boolean
    get() = job?.isActive == true

  /**
   * Reload the timeline because the user pulled to refresh, keeping the current content visible
   * until the reload finishes
   *
   * Every feed is asked for again, even one whose server said a copy kept earlier is still current,
   * because the user pulled to refresh to see what is new now. Nothing happens while a load runs.
   */
  fun refresh() {
    if (isRunning) return
    uiState.update { it.copy(isRefreshing = true) }
    start(FeedFetchMode.Revalidate)
  }

  /**
   * Load the timeline and publish it with the read items the store holds
   *
   * @param mode How the feeds are asked for
   */
  fun start(mode: FeedFetchMode) {
    job = scope.launch {
      val timeline = load(mode)
      val content = timeline.fold(onSuccess = ::toContent, onFailure = ::toError)
      val categories = orderedCategories(timeline.getOrNull()?.categories.orEmpty())
      readItemWrites.whenStored { read ->
        loadedItems.replace(
            this@FeedTimelineLoads,
            (content as? FeedUiState.Content.Loaded)?.items.orEmpty(),
        )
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
