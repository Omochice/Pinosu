package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.feature.feed.domain.model.FeedFetchMode
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItem
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTimeline
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.ReadItemVisibilityRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedTimelineUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveDisplayModeUseCase
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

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
    private val loadFeedTimeline: LoadFeedTimelineUseCase,
    private val loadedItems: LoadedFeedItems,
    private val readItems: ReadItemRepository,
    private val readItemVisibility: ReadItemVisibilityRepository,
    observeDisplayMode: ObserveDisplayModeUseCase,
) : ViewModel() {

  private val _uiState =
      MutableStateFlow(FeedUiState(showsReadItems = readItemVisibility.showsReadItems()))
  val uiState: StateFlow<FeedUiState> = _uiState.asStateFlow()

  private var loadJob: Job? = null

  /**
   * Held while the read items are read or changed together with the state showing them. Without it,
   * a load that read them before an item was opened would publish its older answer after the item
   * was marked, and show the item as unread.
   */
  private val readItemsLock = Mutex()

  init {
    observeDisplayMode()
        .onEach { mode -> _uiState.update { it.copy(displayMode = mode) } }
        .launchIn(viewModelScope)
    load(FeedFetchMode.Normal)
  }

  /**
   * Reload the timeline, keeping the current content visible until the reload finishes
   *
   * Every feed is asked for again, even one whose server said a copy kept earlier is still current,
   * because the user pulled to refresh to see what is new now.
   */
  fun refresh() {
    if (loadJob?.isActive == true) return
    _uiState.update { it.copy(isRefreshing = true) }
    load(FeedFetchMode.Revalidate)
  }

  /**
   * Reload the timeline because the subscription list changed
   *
   * Unlike [refresh], a load already running is restarted, because it may have read the list from
   * before the change.
   */
  fun reloadAfterSubscriptionChange() {
    loadJob?.cancel()
    _uiState.update { it.copy(isRefreshing = it.content != FeedUiState.Content.Loading) }
    load(FeedFetchMode.Normal)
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
   * Mark an item read because the user opened it
   *
   * @param item Item the user opened
   */
  fun markOpened(item: FeedItem) {
    viewModelScope.launch {
      readItemsLock.withLock {
        readItems.markRead(item.key)
        _uiState.update { it.copy(readItems = it.readItems + item.key) }
      }
    }
  }

  /**
   * Mark an item read because the user asked for it, which takes it out of a timeline hiding read
   * items at once, and offer to undo it
   *
   * Only this marking stays on offer: an earlier one can no longer be undone.
   *
   * @param item Item the user marked
   */
  fun markRead(item: FeedItem) {
    viewModelScope.launch {
      readItemsLock.withLock {
        readItems.markRead(item.key)
        _uiState.update {
          it.copy(
              readItems = it.readItems + item.key,
              hiddenItems = it.hiddenItems + item.key,
              undoableRead = item.key)
        }
      }
    }
  }

  /**
   * Take back the marking of an item as read, if it is still the one on offer to be undone
   *
   * @param item Item whose marking to undo
   */
  fun undoMarkRead(item: FeedItemKey) {
    viewModelScope.launch {
      readItemsLock.withLock {
        if (_uiState.value.undoableRead == item) {
          readItems.markUnread(item)
          _uiState.update {
            it.copy(
                readItems = it.readItems - item,
                hiddenItems = it.hiddenItems - item,
                undoableRead = null)
          }
        }
      }
    }
  }

  /**
   * Stop offering to undo the marking of an item, if it is still the one on offer
   *
   * @param item Item whose marking was on offer
   */
  fun dismissUndo(item: FeedItemKey) {
    _uiState.update { if (it.undoableRead == item) it.copy(undoableRead = null) else it }
  }

  /**
   * Choose whether the timeline shows the items the user has read, and remember the choice
   *
   * Items read since the timeline loaded stop being kept in place: they are hidden whenever read
   * items are hidden.
   *
   * @param shows Whether the timeline shows read items
   */
  fun showReadItems(shows: Boolean) {
    readItemVisibility.setShowsReadItems(shows)
    viewModelScope.launch {
      readItemsLock.withLock {
        val read = readItems.readItems()
        _uiState.update { it.copy(showsReadItems = shows, readItems = read, hiddenItems = read) }
      }
    }
  }

  private fun load(mode: FeedFetchMode) {
    loadJob =
        viewModelScope.launch {
          val timeline = loadFeedTimeline(mode)
          val content = timeline.fold(onSuccess = ::toContent, onFailure = ::toError)
          val categories = orderedCategories(timeline.getOrNull()?.categories.orEmpty())
          loadedItems.replace((content as? FeedUiState.Content.Loaded)?.items.orEmpty())
          readItemsLock.withLock {
            timeline.onSuccess { forgetDeparted(it) }
            val read = readItems.readItems()
            _uiState.update { current ->
              val selected = current.selectedCategory?.takeIf { it in categories }
              current.copy(
                  content = content,
                  isRefreshing = false,
                  categories = categories,
                  selectedCategory = selected,
                  readItems = read,
                  hiddenItems = read)
            }
          }
        }
  }

  private suspend fun forgetDeparted(timeline: FeedTimeline) {
    readItems.forgetDeparted(
        present = timeline.items.map { it.key }.toSet(),
        failedFeedUrls = timeline.failedFeeds.map { it.feedUrl }.toSet())
  }
}

private fun toContent(timeline: FeedTimeline): FeedUiState.Content =
    if (timeline.items.isEmpty() && timeline.failedFeeds.isEmpty()) {
      FeedUiState.Content.Empty
    } else {
      FeedUiState.Content.Loaded(
          timeline.items.distinctBy { it.feedUrl to it.id }, timeline.failedFeeds)
    }

private fun toError(error: Throwable): FeedUiState.Content =
    FeedUiState.Content.Error(feedLoadErrorOf(error))
