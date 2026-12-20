package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.omochice.pinosu.feature.feed.domain.model.FeedItemKey
import io.github.omochice.pinosu.feature.feed.domain.model.error.ReadItemsNotStoredException
import io.github.omochice.pinosu.feature.feed.domain.usecase.MarkFeedReadUseCase
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * ViewModel marking every item of a subscribed feed read, from the feed subscription screen
 *
 * It is separate from [FeedSubscriptionsViewModel] because it changes the read items kept on the
 * device, not the subscription list, and shares none of that view model's signing and publishing.
 *
 * @param markFeedRead UseCase that fetches a feed and marks its items read
 */
@HiltViewModel
class MarkFeedReadViewModel @Inject constructor(private val markFeedRead: MarkFeedReadUseCase) :
    ViewModel() {

  private val _uiState = MutableStateFlow(MarkFeedReadUiState())
  val uiState: StateFlow<MarkFeedReadUiState> = _uiState.asStateFlow()

  /**
   * Mark every item a feed carries now as read
   *
   * A marking asked for while another is running is ignored.
   *
   * @param feedUrl URL of the feed, as subscribed
   */
  fun markAllRead(feedUrl: String) {
    if (_uiState.value.isWorking) return
    _uiState.update { it.copy(isWorking = true, outcome = null) }
    viewModelScope.launch {
      val outcome =
          markFeedRead
              .mark(feedUrl)
              .fold(
                  onSuccess = { MarkFeedReadOutcome.Marked(it) },
                  onFailure = { error ->
                    if (error is ReadItemsNotStoredException) {
                      MarkFeedReadOutcome.SaveFailed
                    } else {
                      MarkFeedReadOutcome.FetchFailed
                    }
                  },
              )
      val hasMarked = outcome is MarkFeedReadOutcome.Marked && outcome.items.isNotEmpty()
      _uiState.update { current ->
        current.copy(
            isWorking = false,
            outcome = outcome,
            hasChangedReadItems = current.hasChangedReadItems || hasMarked,
        )
      }
    }
  }

  /**
   * Take back the marking the user is being told about
   *
   * Nothing happens unless that marking is still the one on offer, so that an undo cannot reach a
   * marking the user is no longer shown. When the device does not store the undoing, the user is
   * told that the items are still read.
   *
   * @param items Items the marking reported
   */
  fun undo(items: Set<FeedItemKey>) {
    val state = _uiState.value
    if (state.isWorking || state.outcome != MarkFeedReadOutcome.Marked(items)) return
    _uiState.update { it.copy(isWorking = true, outcome = null) }
    viewModelScope.launch {
      val undone = markFeedRead.undo(items)
      _uiState.update { current ->
        current.copy(
            isWorking = false,
            outcome = MarkFeedReadOutcome.UndoFailed.takeIf { undone.isFailure },
        )
      }
    }
  }

  /** Forget how the last marking ended once the user has been told */
  fun dismissOutcome() {
    _uiState.update { it.copy(outcome = null) }
  }
}
