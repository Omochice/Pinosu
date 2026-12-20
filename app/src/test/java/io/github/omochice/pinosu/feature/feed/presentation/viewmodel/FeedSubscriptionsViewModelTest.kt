package io.github.omochice.pinosu.feature.feed.presentation.viewmodel

import android.app.Activity
import android.content.Intent
import androidx.lifecycle.SavedStateHandle
import io.github.omochice.pinosu.core.model.UnsignedNostrEvent
import io.github.omochice.pinosu.core.nip.nip55.Nip55Error
import io.github.omochice.pinosu.core.nip.nip55.Nip55SignerClient
import io.github.omochice.pinosu.core.nip.nip55.SignedEventResponse
import io.github.omochice.pinosu.core.nip.nip78.Nip78
import io.github.omochice.pinosu.core.relay.PublishResult
import io.github.omochice.pinosu.feature.feed.domain.model.FeedCandidate
import io.github.omochice.pinosu.feature.feed.domain.model.FeedSubscription
import io.github.omochice.pinosu.feature.feed.domain.model.FeedSubscriptionChange
import io.github.omochice.pinosu.feature.feed.domain.model.FeedSubscriptionLoadResult
import io.github.omochice.pinosu.feature.feed.domain.model.FeedTitle
import io.github.omochice.pinosu.feature.feed.domain.model.error.FeedSubscriptionListUnavailableException
import io.github.omochice.pinosu.feature.feed.domain.model.error.HttpFeedNotSupportedException
import io.github.omochice.pinosu.feature.feed.domain.model.error.NoFeedFoundException
import io.github.omochice.pinosu.feature.feed.domain.model.error.ReadOnlyLoginException
import io.github.omochice.pinosu.feature.feed.domain.usecase.FakeFeedTitleRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.FetchUnknownFeedTitlesUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedSubscriptionsUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.ObserveFeedTitlesUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.ObserveFeedTitlesUseCaseImpl
import io.github.omochice.pinosu.feature.feed.domain.usecase.PrepareFeedSubscriptionChangeUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.PublishFeedSubscriptionListUseCase
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.io.IOException
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
@OptIn(ExperimentalCoroutinesApi::class)
class FeedSubscriptionsViewModelTest {

  private lateinit var loadSubscriptions: LoadFeedSubscriptionsUseCase
  private lateinit var prepareChange: PrepareFeedSubscriptionChangeUseCase
  private lateinit var titleRepository: FakeFeedTitleRepository
  private lateinit var observeTitles: ObserveFeedTitlesUseCase
  private lateinit var fetchUnknownTitles: FetchUnknownFeedTitlesUseCase
  private lateinit var publishList: PublishFeedSubscriptionListUseCase
  private lateinit var nip55SignerClient: Nip55SignerClient
  private lateinit var savedStateHandle: SavedStateHandle

  private val testDispatcher = StandardTestDispatcher()
  private val signIntent = Intent("sign")
  private val event =
      UnsignedNostrEvent(
          pubkey = HEX_PUBKEY,
          createdAt = 1_700_000_000L,
          kind = Nip78.KIND_APP_DATA,
          tags = listOf(listOf("d", "pinosu/rss-subscriptions"), listOf("url", FEED_A)),
          content = "",
      )

  @BeforeTest
  fun setup() {
    Dispatchers.setMain(testDispatcher)
    loadSubscriptions = mockk()
    prepareChange = mockk()
    titleRepository = FakeFeedTitleRepository()
    observeTitles = ObserveFeedTitlesUseCaseImpl(titleRepository)
    fetchUnknownTitles = mockk()
    publishList = mockk()
    nip55SignerClient = mockk()
    savedStateHandle = SavedStateHandle()
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_A))
    coEvery { fetchUnknownTitles(any()) } returns Unit
    every { nip55SignerClient.createSignEventIntent(any()) } returns signIntent
    coEvery { publishList(any()) } returns
        Result.success(PublishResult("id", listOf(RELAY), emptyList()))
  }

  @AfterTest
  fun tearDown() {
    Dispatchers.resetMain()
  }

  private fun createViewModel(handle: SavedStateHandle = savedStateHandle) =
      FeedSubscriptionsViewModel(
          loadSubscriptions = loadSubscriptions,
          prepareChange = prepareChange,
          observeTitles = observeTitles,
          fetchUnknownTitles = fetchUnknownTitles,
          publisher = FeedSubscriptionPublisher(nip55SignerClient, publishList, handle),
      )

  private fun TestScope.collectSignRequests(viewModel: FeedSubscriptionsViewModel): List<Intent> {
    val requests = mutableListOf<Intent>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
      viewModel.signRequests.collect { requests.add(it) }
    }
    return requests
  }

  private fun givenSignerReturns(signature: String) {
    every { nip55SignerClient.handleSignEventResponse(Activity.RESULT_OK, any()) } returns
        Result.success(SignedEventResponse(signature))
  }

  private fun feeds(vararg feedUrls: String): List<FeedSubscription> =
      feedUrls.map(::FeedSubscription)

  private fun FeedSubscriptionsViewModel.shownTitles(): Map<String, String>? =
      (uiState.value.content as? FeedSubscriptionsUiState.Content.Loaded)?.titles

  private fun readyToSign(isFirstList: Boolean = false) =
      Result.success<FeedSubscriptionChange>(
          FeedSubscriptionChange.ReadyToSign(event, feeds(FEED_A), isFirstList)
      )

  @Test
  fun `loads the subscribed feeds on open`() = runTest {
    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_A)),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `a list that no relay serves is shown as an error`() = runTest {
    coEvery { loadSubscriptions() } returns
        Result.failure(
            FeedSubscriptionListUnavailableException(FeedSubscriptionLoadResult.Reason.UNREACHABLE)
        )

    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Error(FeedLoadError.Unreachable),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `adding a feed asks the signer to sign the new list`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()

    assertEquals(listOf(signIntent), requests)
    verify { nip55SignerClient.createSignEventIntent(event.toJson()) }
    assertTrue(viewModel.uiState.value.isWorking, "the screen stays busy while the signer is open")
  }

  @Test
  fun `a page with several feeds offers them and picking one continues the add`() = runTest {
    val candidates = listOf(FeedCandidate(FEED_A, "Posts"), FeedCandidate(FEED_B, null))
    coEvery { prepareChange.add(INPUT) } returns
        Result.success(FeedSubscriptionChange.ChooseCandidate(candidates))
    coEvery { prepareChange.add(FEED_A) } returns readyToSign()
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsDialog.ChooseCandidate(candidates),
        viewModel.uiState.value.dialog,
    )
    assertFalse(viewModel.uiState.value.isWorking, "the user has to choose before work continues")
    assertTrue(requests.isEmpty(), "nothing is signed before a feed is chosen")

    viewModel.add(FEED_A)
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.dialog)
    assertEquals(listOf(signIntent), requests)
  }

  @Test
  fun `the first list is signed only after the user confirms that it is public`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign(isFirstList = true)
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()

    assertIs<FeedSubscriptionsDialog.ConfirmPublicList>(viewModel.uiState.value.dialog)
    assertTrue(requests.isEmpty(), "the signer must not open before the notice is confirmed")
    verify(exactly = 0) { nip55SignerClient.createSignEventIntent(any()) }

    viewModel.confirmPublicNotice()
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.dialog)
    assertEquals(listOf(signIntent), requests)
  }

  @Test
  fun `declining the public notice signs nothing`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign(isFirstList = true)
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()
    viewModel.dismissDialog()
    advanceUntilIdle()

    assertNull(viewModel.uiState.value.dialog)
    assertFalse(viewModel.uiState.value.isWorking)
    assertTrue(requests.isEmpty())
    verify(exactly = 0) { nip55SignerClient.createSignEventIntent(any()) }
  }

  @Test
  fun `adding a feed that is already subscribed says so without signing`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns
        Result.success(FeedSubscriptionChange.AlreadySubscribed(FEED_A))
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()

    assertEquals(FeedSubscriptionsMessage.AlreadySubscribed, viewModel.uiState.value.message)
    assertFalse(viewModel.uiState.value.isWorking)
    assertTrue(requests.isEmpty())
  }

  @Test
  fun `a list that cannot be loaded blocks the change with the reason`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns
        Result.failure(
            FeedSubscriptionListUnavailableException(
                FeedSubscriptionLoadResult.Reason.NO_USER_RELAYS
            )
        )
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()

    assertEquals(FeedSubscriptionsMessage.NoUserRelays, viewModel.uiState.value.message)
    assertFalse(viewModel.uiState.value.isWorking)
    assertTrue(requests.isEmpty())
  }

  @Test
  fun `failures to find a feed are explained`() = runTest {
    val cases =
        mapOf(
            NoFeedFoundException(INPUT) to FeedSubscriptionsMessage.NoFeedFound,
            HttpFeedNotSupportedException(INPUT, IOException("refused")) to
                FeedSubscriptionsMessage.HttpFeedNotSupported,
            IOException("offline") to FeedSubscriptionsMessage.ChangeFailed,
        )
    val viewModel = createViewModel()
    advanceUntilIdle()

    cases.forEach { (error, expected) ->
      coEvery { prepareChange.add(INPUT) } returns Result.failure(error)

      viewModel.add(INPUT)
      advanceUntilIdle()

      assertEquals(expected, viewModel.uiState.value.message, "message for $error")
      viewModel.dismissMessage()
    }
  }

  @Test
  fun `a read-only login is refused`() = runTest {
    coEvery { prepareChange.remove(FEED_A) } returns Result.failure(ReadOnlyLoginException())
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.remove(FEED_A)
    advanceUntilIdle()

    assertEquals(FeedSubscriptionsMessage.ReadOnly, viewModel.uiState.value.message)
    assertTrue(requests.isEmpty())
  }

  @Test
  fun `removing a feed asks the signer to sign the new list`() = runTest {
    coEvery { prepareChange.remove(FEED_A) } returns readyToSign()
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.remove(FEED_A)
    advanceUntilIdle()

    coVerify(exactly = 1) { prepareChange.remove(FEED_A) }
    assertEquals(listOf(signIntent), requests)
  }

  @Test
  fun `removing a feed that is already gone reloads the list`() = runTest {
    coEvery { prepareChange.remove(FEED_A) } returns
        Result.success(FeedSubscriptionChange.NotSubscribed(FEED_A))
    val viewModel = createViewModel()
    advanceUntilIdle()
    coEvery { loadSubscriptions() } returns Result.success(emptyList())

    viewModel.remove(FEED_A)
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(emptyList()),
        viewModel.uiState.value.content,
    )
    assertFalse(viewModel.uiState.value.isWorking)
  }

  @Test
  fun `a change is ignored while another one is in progress`() = runTest {
    coEvery { prepareChange.add(any()) } returns readyToSign()
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()
    viewModel.remove(FEED_A)
    advanceUntilIdle()

    coVerify(exactly = 0) { prepareChange.remove(any()) }
  }

  @Test
  fun `a signed list is published and the list is reloaded`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    givenSignerReturns(SIGNATURE)
    val viewModel = createViewModel()
    advanceUntilIdle()
    viewModel.add(INPUT)
    advanceUntilIdle()
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_A, FEED_B))

    viewModel.processSignedEvent(Activity.RESULT_OK, Intent())
    advanceUntilIdle()

    coVerify(exactly = 1) { publishList(event.toSignedJson(SIGNATURE)) }
    val state = viewModel.uiState.value
    assertEquals(FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_A, FEED_B)), state.content)
    assertFalse(state.isWorking)
    assertTrue(state.hasPublished, "the timeline has to learn that the list changed")
    assertNull(state.message)
  }

  @Test
  fun `a rejected signature is reported and nothing is published`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    every { nip55SignerClient.handleSignEventResponse(any(), any()) } returns
        Result.failure(Nip55Error.UserRejected())
    val viewModel = createViewModel()
    advanceUntilIdle()
    viewModel.add(INPUT)
    advanceUntilIdle()

    viewModel.processSignedEvent(Activity.RESULT_CANCELED, null)
    advanceUntilIdle()

    coVerify(exactly = 0) { publishList(any()) }
    assertEquals(FeedSubscriptionsMessage.SigningCancelled, viewModel.uiState.value.message)
    assertFalse(viewModel.uiState.value.isWorking)
    assertFalse(viewModel.uiState.value.hasPublished)
  }

  @Test
  fun `relays that refused the list are reported without blocking`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    givenSignerReturns(SIGNATURE)
    coEvery { publishList(any()) } returns
        Result.success(PublishResult("id", listOf(RELAY), listOf("wss://down.example" to "error")))
    val viewModel = createViewModel()
    advanceUntilIdle()
    viewModel.add(INPUT)
    advanceUntilIdle()

    viewModel.processSignedEvent(Activity.RESULT_OK, Intent())
    advanceUntilIdle()

    assertEquals(FeedSubscriptionsMessage.PartiallyPublished, viewModel.uiState.value.message)
    assertTrue(viewModel.uiState.value.hasPublished)
  }

  @Test
  fun `a failed publish is reported`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    givenSignerReturns(SIGNATURE)
    coEvery { publishList(any()) } returns Result.failure(IOException("no relay accepted"))
    val viewModel = createViewModel()
    advanceUntilIdle()
    viewModel.add(INPUT)
    advanceUntilIdle()

    viewModel.processSignedEvent(Activity.RESULT_OK, Intent())
    advanceUntilIdle()

    assertEquals(FeedSubscriptionsMessage.PublishFailed, viewModel.uiState.value.message)
    assertFalse(viewModel.uiState.value.isWorking)
    assertFalse(viewModel.uiState.value.hasPublished)
  }

  @Test
  fun `a signature without the pending event cannot be published`() = runTest {
    givenSignerReturns(SIGNATURE)
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.processSignedEvent(Activity.RESULT_OK, Intent())
    advanceUntilIdle()

    coVerify(exactly = 0) { publishList(any()) }
    assertEquals(FeedSubscriptionsMessage.SignedEventBuildFailed, viewModel.uiState.value.message)
  }

  @Test
  fun `the pending list survives the ViewModel being recreated`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    givenSignerReturns(SIGNATURE)
    createViewModel().add(INPUT)
    advanceUntilIdle()
    val restoredHandle =
        SavedStateHandle(savedStateHandle.keys().associateWith { savedStateHandle.get<Any>(it) })

    val restored = createViewModel(restoredHandle)
    restored.processSignedEvent(Activity.RESULT_OK, Intent())
    advanceUntilIdle()

    coVerify(exactly = 1) { publishList(event.toSignedJson(SIGNATURE)) }
    assertTrue(restored.uiState.value.hasPublished)
  }

  @Test
  fun `dismissing the message clears it`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns
        Result.success(FeedSubscriptionChange.AlreadySubscribed(FEED_A))
    val viewModel = createViewModel()
    advanceUntilIdle()
    viewModel.add(INPUT)
    advanceUntilIdle()

    viewModel.dismissMessage()

    assertNull(viewModel.uiState.value.message)
  }

  @Test
  fun `reload loads the list again`() = runTest {
    coEvery { loadSubscriptions() } returns
        Result.failure(
            FeedSubscriptionListUnavailableException(FeedSubscriptionLoadResult.Reason.UNREACHABLE)
        )
    val viewModel = createViewModel()
    advanceUntilIdle()
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_B))

    viewModel.reload()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loading,
        viewModel.uiState.value.content,
        "retrying after an error shows progress instead of the old error",
    )
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_B)),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `an older load does not overwrite a newer one`() = runTest {
    val stale = CompletableDeferred<Result<List<FeedSubscription>>>()
    coEvery { loadSubscriptions() } coAnswers { stale.await() }
    val viewModel = createViewModel()
    runCurrent()
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_B))

    viewModel.reload()
    advanceUntilIdle()
    stale.complete(Result.success(feeds(FEED_A)))
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_B)),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `the sign request carries the intent built by the signer client`() = runTest {
    coEvery { prepareChange.add(INPUT) } returns readyToSign()
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()

    assertSame(signIntent, requests.single())
  }

  @Test
  fun `setting a category is signed then published and the list is reloaded`() = runTest {
    coEvery { prepareChange.setCategory(FEED_A, "Tech") } returns readyToSign()
    givenSignerReturns(SIGNATURE)
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.setCategory(FEED_A, "Tech")
    advanceUntilIdle()

    assertEquals(listOf(signIntent), requests)
    assertTrue(viewModel.uiState.value.isWorking, "the screen stays busy while the signer is open")

    val categorized = listOf(FeedSubscription(FEED_A, "Tech"))
    coEvery { loadSubscriptions() } returns Result.success(categorized)
    viewModel.processSignedEvent(Activity.RESULT_OK, Intent())
    advanceUntilIdle()

    coVerify(exactly = 1) { publishList(event.toSignedJson(SIGNATURE)) }
    val state = viewModel.uiState.value
    assertEquals(FeedSubscriptionsUiState.Content.Loaded(categorized), state.content)
    assertFalse(state.isWorking)
    assertTrue(state.hasPublished, "the timeline has to learn that the categories changed")
  }

  @Test
  fun `clearing a category passes no category to the change`() = runTest {
    coEvery { prepareChange.setCategory(FEED_A, null) } returns readyToSign()
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.setCategory(FEED_A, null)
    advanceUntilIdle()

    coVerify(exactly = 1) { prepareChange.setCategory(FEED_A, null) }
    assertEquals(listOf(signIntent), requests)
  }

  @Test
  fun `an unchanged category signs nothing and says nothing`() = runTest {
    coEvery { prepareChange.setCategory(FEED_A, "Tech") } returns
        Result.success(FeedSubscriptionChange.CategoryUnchanged(FEED_A))
    val viewModel = createViewModel()
    val requests = collectSignRequests(viewModel)
    advanceUntilIdle()

    viewModel.setCategory(FEED_A, "Tech")
    advanceUntilIdle()

    assertTrue(requests.isEmpty())
    assertFalse(viewModel.uiState.value.isWorking)
    assertNull(viewModel.uiState.value.message)
    assertNull(viewModel.uiState.value.dialog)
  }

  @Test
  fun `setting the category of a feed that is already gone reloads the list`() = runTest {
    coEvery { prepareChange.setCategory(FEED_A, "Tech") } returns
        Result.success(FeedSubscriptionChange.NotSubscribed(FEED_A))
    val viewModel = createViewModel()
    advanceUntilIdle()
    coEvery { loadSubscriptions() } returns Result.success(emptyList())

    viewModel.setCategory(FEED_A, "Tech")
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(emptyList()),
        viewModel.uiState.value.content,
    )
    assertFalse(viewModel.uiState.value.isWorking)
  }

  @Test
  fun `a category change that cannot load the list is explained`() = runTest {
    coEvery { prepareChange.setCategory(FEED_A, "Tech") } returns
        Result.failure(
            FeedSubscriptionListUnavailableException(FeedSubscriptionLoadResult.Reason.UNREACHABLE)
        )
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.setCategory(FEED_A, "Tech")
    advanceUntilIdle()

    assertEquals(FeedSubscriptionsMessage.Unreachable, viewModel.uiState.value.message)
    assertFalse(viewModel.uiState.value.isWorking)
  }

  @Test
  fun `a category change is ignored while another change is in progress`() = runTest {
    coEvery { prepareChange.add(any()) } returns readyToSign()
    val viewModel = createViewModel()
    advanceUntilIdle()

    viewModel.add(INPUT)
    advanceUntilIdle()
    viewModel.setCategory(FEED_A, "Tech")
    advanceUntilIdle()

    coVerify(exactly = 0) { prepareChange.setCategory(any(), any()) }
  }

  @Test
  fun `the list is shown by url before any title is known`() = runTest {
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_A, FEED_B))
    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_A, FEED_B)),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `the list does not wait for the recorded titles to be read`() = runTest {
    observeTitles =
        object : ObserveFeedTitlesUseCase {
          override fun invoke(): Flow<List<FeedTitle>> = flow { awaitCancellation() }
        }
    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_A)),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `the titles recorded on the device are shown with the list`() = runTest {
    titleRepository.titles.value = mapOf(FEED_A to "Blog A")
    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(mapOf(FEED_A to "Blog A"), viewModel.shownTitles())
  }

  @Test
  fun `a title the device records while the screen is open fills in`() = runTest {
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_A, FEED_B))
    val viewModel = createViewModel()
    advanceUntilIdle()

    titleRepository.record(listOf(FeedTitle(FEED_B, "Blog B")))
    advanceUntilIdle()

    assertEquals(mapOf(FEED_B to "Blog B"), viewModel.shownTitles())
  }

  @Test
  fun `a feed known to name no title is shown by its url`() = runTest {
    titleRepository.titles.value = mapOf(FEED_A to null)
    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(emptyMap(), viewModel.shownTitles())
  }

  @Test
  fun `a title recorded for a feed not on the list is not shown`() = runTest {
    titleRepository.titles.value = mapOf(FEED_B to "Blog B")
    val viewModel = createViewModel()
    advanceUntilIdle()

    assertEquals(emptyMap(), viewModel.shownTitles())
  }

  @Test
  fun `the titles of the listed feeds are fetched once the list loads`() = runTest {
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_A, FEED_B))

    createViewModel()
    advanceUntilIdle()

    coVerify(exactly = 1) { fetchUnknownTitles(listOf(FEED_A, FEED_B)) }
  }

  @Test
  fun `titles are not fetched for a list that cannot be loaded`() = runTest {
    coEvery { loadSubscriptions() } returns
        Result.failure(
            FeedSubscriptionListUnavailableException(FeedSubscriptionLoadResult.Reason.UNREACHABLE)
        )

    createViewModel()
    advanceUntilIdle()

    coVerify(exactly = 0) { fetchUnknownTitles(any()) }
  }

  @Test
  fun `a reload keeps showing the recorded titles`() = runTest {
    titleRepository.titles.value = mapOf(FEED_A to "Blog A")
    val viewModel = createViewModel()
    advanceUntilIdle()
    coEvery { loadSubscriptions() } returns Result.success(feeds(FEED_A, FEED_B))

    viewModel.reload()
    advanceUntilIdle()

    assertEquals(
        FeedSubscriptionsUiState.Content.Loaded(feeds(FEED_A, FEED_B), mapOf(FEED_A to "Blog A")),
        viewModel.uiState.value.content,
    )
  }

  @Test
  fun `reloading the list does not stop the titles being fetched`() = runTest {
    var stopped = false
    coEvery { fetchUnknownTitles(any()) } coAnswers
        {
          try {
            awaitCancellation()
          } finally {
            stopped = true
          }
        }
    val viewModel = createViewModel()
    advanceUntilIdle()
    coEvery { loadSubscriptions() } coAnswers { awaitCancellation() }

    viewModel.reload()
    advanceUntilIdle()

    assertFalse(stopped, "titles keep being fetched while the list loads again")
  }

  private companion object {
    const val HEX_PUBKEY = "fffbfffffffffffffffffffffffffffffffffffffffffffffffffffffffff3ff"
    const val INPUT = "blog.example"
    const val FEED_A = "https://a.example.com/feed.xml"
    const val FEED_B = "https://b.example.com/feed.xml"
    const val RELAY = "wss://relay.example"
    const val SIGNATURE =
        "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef" +
            "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef"
  }
}
