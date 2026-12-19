package io.github.omochice.pinosu.feature.comment.presentation.viewmodel

import android.content.Intent
import io.github.omochice.pinosu.R
import io.github.omochice.pinosu.core.model.UnsignedNostrEvent
import io.github.omochice.pinosu.core.model.UserProfile
import io.github.omochice.pinosu.core.nip.nip01.Nip01ProfileFetcher
import io.github.omochice.pinosu.core.nip.nip55.Nip55SignerClient
import io.github.omochice.pinosu.core.nip.nip55.SignedEventResponse
import io.github.omochice.pinosu.core.relay.PublishResult
import io.github.omochice.pinosu.core.ui.UiText
import io.github.omochice.pinosu.feature.comment.domain.model.Comment
import io.github.omochice.pinosu.feature.comment.domain.usecase.GetCommentsForBookmarkUseCase
import io.github.omochice.pinosu.feature.comment.domain.usecase.PostCommentUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Unit tests for [BookmarkDetailViewModel] */
@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class BookmarkDetailViewModelTest {

  private lateinit var getCommentsUseCase: GetCommentsForBookmarkUseCase
  private lateinit var postCommentUseCase: PostCommentUseCase
  private lateinit var nip55SignerClient: Nip55SignerClient
  private lateinit var profileFetcher: Nip01ProfileFetcher
  private lateinit var viewModel: BookmarkDetailViewModel

  private val testDispatcher = StandardTestDispatcher()

  @BeforeTest
  fun setup() {
    Dispatchers.setMain(testDispatcher)
    getCommentsUseCase = mockk(relaxed = true)
    postCommentUseCase = mockk(relaxed = true)
    nip55SignerClient = mockk(relaxed = true)
    profileFetcher = mockk(relaxed = true)
    coEvery { profileFetcher.fetchProfiles(any()) } returns emptyMap()
    viewModel =
        BookmarkDetailViewModel(
            getCommentsUseCase,
            postCommentUseCase,
            nip55SignerClient,
            profileFetcher,
        )
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  @Test
  fun `initial state has isLoading false and empty comments`() =
      runTest(testDispatcher) {
        val state = viewModel.uiState.first()

        assertFalse(state.isLoading)
        assertTrue(state.comments.isEmpty())
        assertEquals("", state.commentInput)
        assertNull(state.error)
        assertFalse(state.postSuccess)
      }

  @Test
  fun `loadComments populates comments from use case`() =
      runTest(testDispatcher) {
        val comments =
            listOf(
                Comment(
                    id = "c1",
                    content = "Hello",
                    authorPubkey = "p1",
                    createdAt = 1_700_000_000L,
                )
            )

        coEvery {
          getCommentsUseCase(
              rootPubkey = "author-pk",
              identifier = "example.com",
              rootEventId = "evt-1",
              authorContent = "My note",
              authorCreatedAt = 1_699_999_999L,
          )
        } returns Result.success(comments)

        viewModel.loadComments(
            rootPubkey = "author-pk",
            identifier = "example.com",
            rootEventId = "evt-1",
            authorContent = "My note",
            authorCreatedAt = 1_699_999_999L,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        assertFalse(state.isLoading)
        assertEquals(1, state.comments.size)
        assertEquals("Hello", state.comments[0].content)
      }

  @Test
  fun `loadComments sets StringResource error on failure`() =
      runTest(testDispatcher) {
        coEvery {
          getCommentsUseCase(
              rootPubkey = any(),
              identifier = any(),
              rootEventId = any(),
              authorContent = any(),
              authorCreatedAt = any(),
          )
        } returns Result.failure(RuntimeException("Network error"))

        viewModel.loadComments(
            rootPubkey = "pk",
            identifier = "d",
            rootEventId = "e",
            authorContent = "",
            authorCreatedAt = 0L,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        assertFalse(state.isLoading)
        val error = state.error
        assertTrue(error is UiText.StringResource)
        assertEquals(R.string.error_comments_load_failed, (error as UiText.StringResource).resId)
      }

  @Test
  fun `author content appears as first comment`() =
      runTest(testDispatcher) {
        val authorComment =
            Comment(
                id = "author-content-evt-1",
                content = "Author note",
                authorPubkey = "author-pk",
                createdAt = 1_699_999_999L,
            )
        val relayComment =
            Comment(
                id = "c1",
                content = "Reply",
                authorPubkey = "other-pk",
                createdAt = 1_700_000_000L,
            )

        coEvery {
          getCommentsUseCase(
              rootPubkey = any(),
              identifier = any(),
              rootEventId = any(),
              authorContent = any(),
              authorCreatedAt = any(),
          )
        } returns Result.success(listOf(authorComment, relayComment))

        viewModel.loadComments(
            rootPubkey = "author-pk",
            identifier = "example.com",
            rootEventId = "evt-1",
            authorContent = "Author note",
            authorCreatedAt = 1_699_999_999L,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        assertEquals(2, state.comments.size)
        assertEquals("Author note", state.comments[0].content)
        assertEquals("Reply", state.comments[1].content)
      }

  @Test
  fun `updateCommentInput updates commentInput in state`() =
      runTest(testDispatcher) {
        viewModel.updateCommentInput("New comment text")
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        assertEquals("New comment text", state.commentInput)
      }

  @Test
  fun `prepareSignCommentIntent creates Intent via callback`() =
      runTest(testDispatcher) {
        val unsignedEvent =
            UnsignedNostrEvent(
                pubkey = "my-pk",
                createdAt = 1_700_000_000L,
                kind = 1111,
                tags = emptyList(),
                content = "My comment",
            )
        val mockIntent = mockk<Intent>()

        coEvery {
          postCommentUseCase.createUnsignedEvent(
              content = "My comment",
              rootPubkey = "root-pk",
              identifier = "example.com",
              rootEventId = "evt-1",
          )
        } returns Result.success(unsignedEvent)
        every { nip55SignerClient.createSignEventIntent(any()) } returns mockIntent

        viewModel.updateCommentInput("My comment")
        advanceUntilIdle()

        var receivedIntent: Intent? = null
        viewModel.prepareSignCommentIntent(
            rootPubkey = "root-pk",
            identifier = "example.com",
            rootEventId = "evt-1",
        ) {
          receivedIntent = it
        }
        advanceUntilIdle()

        assertEquals(mockIntent, receivedIntent)
      }

  @Test
  fun `processSignedComment publishes and refreshes on success`() =
      runTest(testDispatcher) {
        val signedJson = """{"id":"evt-signed","sig":"abc"}"""
        val publishResult = PublishResult("evt-signed", listOf("wss://relay.test.com"), emptyList())
        val mockIntent = mockk<Intent>()

        every { nip55SignerClient.handleSignEventResponse(any(), any()) } returns
            Result.success(SignedEventResponse(signedJson))
        coEvery { postCommentUseCase.publishSignedEvent(any()) } returns
            Result.success(publishResult)

        viewModel.processSignedComment(-1, mockIntent)
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        assertTrue(state.postSuccess)
        assertFalse(state.isSubmitting)
      }

  @Test
  fun `processSignedComment sets StringResource error on signing failure`() =
      runTest(testDispatcher) {
        val mockIntent = mockk<Intent>()

        every { nip55SignerClient.handleSignEventResponse(any(), any()) } returns
            Result.failure(RuntimeException("Signing failed"))

        viewModel.processSignedComment(-1, mockIntent)
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        val error = state.error
        assertTrue(error is UiText.StringResource)
        assertEquals(R.string.error_signing_cancelled, (error as UiText.StringResource).resId)
        assertFalse(state.isSubmitting)
      }

  @Test
  fun `processSignedComment sets StringResource error on publish failure`() =
      runTest(testDispatcher) {
        val signedJson = """{"id":"evt-signed","sig":"abc"}"""
        val mockIntent = mockk<Intent>()

        every { nip55SignerClient.handleSignEventResponse(any(), any()) } returns
            Result.success(SignedEventResponse(signedJson))
        coEvery { postCommentUseCase.publishSignedEvent(any()) } returns
            Result.failure(RuntimeException("Publish failed"))

        viewModel.processSignedComment(-1, mockIntent)
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        val error = state.error
        assertTrue(error is UiText.StringResource)
        assertEquals(R.string.error_comment_post_failed, (error as UiText.StringResource).resId)
        assertFalse(state.isSubmitting)
      }

  @Test
  fun `loadComments fetches profiles for all comment authors and bookmark author`() =
      runTest(testDispatcher) {
        val comments =
            listOf(
                Comment(
                    id = "c1",
                    content = "Hello",
                    authorPubkey = "commenter-pk",
                    createdAt = 1_700_000_000L,
                )
            )
        val profileMap =
            mapOf(
                "author-pk" to
                    UserProfile(
                        pubkey = "author-pk",
                        name = "Author",
                        picture = "https://example.com/author.png",
                    ),
                "commenter-pk" to
                    UserProfile(
                        pubkey = "commenter-pk",
                        name = "Commenter",
                        picture = "https://example.com/commenter.png",
                    ),
            )

        coEvery {
          getCommentsUseCase(
              rootPubkey = any(),
              identifier = any(),
              rootEventId = any(),
              authorContent = any(),
              authorCreatedAt = any(),
          )
        } returns Result.success(comments)
        coEvery { profileFetcher.fetchProfiles(any()) } returns profileMap

        viewModel.loadComments(
            rootPubkey = "author-pk",
            identifier = "example.com",
            rootEventId = "evt-1",
            authorContent = "",
            authorCreatedAt = 0L,
        )
        advanceUntilIdle()

        val state = viewModel.uiState.first()
        assertEquals(2, state.profiles.size)
        assertEquals("https://example.com/author.png", state.profiles["author-pk"]?.picture)
        assertEquals("https://example.com/commenter.png", state.profiles["commenter-pk"]?.picture)
      }
}
