package io.github.omochice.pinosu

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isEnabled
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.nip.nip55.Nip55SignerClient
import io.github.omochice.pinosu.core.relay.RelayConfig
import io.github.omochice.pinosu.feature.auth.data.local.LocalAuthDataSource
import io.github.omochice.pinosu.feature.auth.di.AuthModule
import io.github.omochice.pinosu.feature.auth.domain.model.LoginMode
import io.github.omochice.pinosu.feature.auth.domain.model.User
import io.github.omochice.pinosu.feature.auth.domain.repository.AuthRepository
import io.github.omochice.pinosu.feature.auth.domain.usecase.FetchRelayListUseCase
import io.github.omochice.pinosu.feature.auth.domain.usecase.GetLoginStateUseCase
import io.github.omochice.pinosu.feature.auth.domain.usecase.LoginUseCase
import io.github.omochice.pinosu.feature.auth.domain.usecase.LogoutUseCase
import io.github.omochice.pinosu.feature.auth.domain.usecase.ReadOnlyLoginUseCase
import io.github.omochice.pinosu.feature.feed.data.http.FeedHttp
import io.github.omochice.pinosu.feature.feed.di.FeedHttpModule
import io.github.omochice.pinosu.feature.feed.di.FeedSubscriptionModule
import io.github.omochice.pinosu.feature.feed.domain.model.FeedSubscription
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedDiscoveryRepository
import io.github.omochice.pinosu.feature.feed.domain.repository.FeedSubscriptionRepository
import io.github.omochice.pinosu.feature.feed.domain.usecase.LoadFeedSubscriptionsUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.PrepareFeedSubscriptionChangeUseCase
import io.github.omochice.pinosu.feature.feed.domain.usecase.PublishFeedSubscriptionListUseCase
import io.github.omochice.pinosu.feature.settings.di.StartupScreenModule
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveStartupScreenUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.SetStartupScreenUseCase
import io.github.omochice.pinosu.feature.shareintent.di.ShareIntentModule
import io.github.omochice.pinosu.feature.shareintent.domain.usecase.ExtractSharedContentUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.Cache
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Rule
import org.junit.runner.RunWith

/** Opening the timeline of one subscribed feed from the subscription list, and going back */
@HiltAndroidTest
@UninstallModules(
    AuthModule::class,
    ShareIntentModule::class,
    StartupScreenModule::class,
    FeedSubscriptionModule::class,
    FeedHttpModule::class,
)
@RunWith(AndroidJUnit4::class)
class SingleFeedTimelineNavigationTest {

  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val testUser =
      User(
          pubkey =
              requireNotNull(Pubkey.parse("npub1" + "1234567890abcdef".repeat(3) + "1234567890a"))
      )

  @BindValue
  @JvmField
  val observeStartupScreenUseCase: ObserveStartupScreenUseCase =
      object : ObserveStartupScreenUseCase {
        override fun invoke() = MutableStateFlow(StartupScreen.Feeds)
      }

  @BindValue @JvmField val setStartupScreenUseCase: SetStartupScreenUseCase = mockk(relaxed = true)

  @BindValue
  @JvmField
  val mockExtractSharedContentUseCase: ExtractSharedContentUseCase = mockk(relaxed = true)

  @BindValue @JvmField val mockLocalAuthDataSource: LocalAuthDataSource = mockk(relaxed = true)

  @BindValue @JvmField val mockNip55SignerClient: Nip55SignerClient = mockk(relaxed = true)

  @BindValue
  @JvmField
  val mockAuthRepository: AuthRepository =
      object : AuthRepository by mockk(relaxed = true) {
        override suspend fun saveLoginState(user: User, loginMode: LoginMode): Result<Unit> =
            Result.success(Unit)

        override suspend fun logout(): Result<Unit> = Result.success(Unit)

        override suspend fun processNip55Response(resultCode: Int, data: Intent?): Result<User> =
            Result.success(testUser)
      }

  @BindValue @JvmField val mockLoginUseCase: LoginUseCase = mockk(relaxed = true)

  @BindValue @JvmField val mockLogoutUseCase: LogoutUseCase = mockk(relaxed = true)

  @BindValue @JvmField val mockGetLoginStateUseCase: GetLoginStateUseCase = mockk(relaxed = true)

  @BindValue @JvmField val mockReadOnlyLoginUseCase: ReadOnlyLoginUseCase = mockk(relaxed = true)

  @BindValue
  @JvmField
  val mockFetchRelayListUseCase: FetchRelayListUseCase =
      object : FetchRelayListUseCase by mockk(relaxed = true) {
        override suspend fun invoke(npubPubkey: String): Result<List<RelayConfig>> =
            Result.success(emptyList())
      }

  @BindValue
  @JvmField
  val loadFeedSubscriptionsUseCase: LoadFeedSubscriptionsUseCase =
      object : LoadFeedSubscriptionsUseCase {
        override suspend fun invoke(): Result<List<FeedSubscription>> =
            Result.success(listOf(FeedSubscription(FEED_A), FeedSubscription(FEED_B)))
      }

  @BindValue
  @JvmField
  val feedSubscriptionRepository: FeedSubscriptionRepository = mockk(relaxed = true)

  @BindValue @JvmField val feedDiscoveryRepository: FeedDiscoveryRepository = mockk(relaxed = true)

  @BindValue
  @JvmField
  val prepareFeedSubscriptionChangeUseCase: PrepareFeedSubscriptionChangeUseCase =
      mockk(relaxed = true)

  @BindValue
  @JvmField
  val publishFeedSubscriptionListUseCase: PublishFeedSubscriptionListUseCase = mockk(relaxed = true)

  @BindValue
  @FeedHttp
  @JvmField
  val feedHttpCache: Cache =
      Cache(
          File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "test_feeds"),
          1024L * 1024,
      )

  @BindValue
  @FeedHttp
  @JvmField
  val feedHttpClient: OkHttpClient =
      OkHttpClient.Builder()
          .addInterceptor { chain ->
            val request = chain.request()
            val body = FEEDS.getValue(request.url.toString())
            Response.Builder()
                .request(request)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(body.toResponseBody("application/rss+xml".toMediaType()))
                .build()
          }
          .build()

  init {
    forgetReadItemVisibility()
    every { mockExtractSharedContentUseCase(any()) } returns null
    coEvery { mockGetLoginStateUseCase() } returns testUser
  }

  @BeforeTest
  fun setup() {
    hiltRule.inject()
  }

  @AfterTest
  fun tearDown() {
    forgetReadItemVisibility()
  }

  /**
   * The choice of showing read items is kept on the device across tests, unlike the read items, so
   * a test that switches it would change what the next test shows
   */
  private fun forgetReadItemVisibility() {
    InstrumentationRegistry.getInstrumentation()
        .targetContext
        .getSharedPreferences("pinosu_feed", Context.MODE_PRIVATE)
        .edit()
        .clear()
        .commit()
  }

  private fun screenTitle(text: String): SemanticsMatcher = hasText(text) and !hasClickAction()

  private fun waitUntilShown(matcher: SemanticsMatcher) {
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }
  }

  private fun waitUntilGone(matcher: SemanticsMatcher) {
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()
    }
  }

  private fun pressBack() {
    composeTestRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
    composeTestRule.waitForIdle()
  }

  private fun openTimelineOf(feedTitle: String) {
    waitUntilShown(hasText(B_FIRST))
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_manage_feed_subscriptions))
        .performClick()
    val row = hasText(feedTitle) and hasClickAction()
    waitUntilShown(row)
    composeTestRule.onNode(row).performClick()
    waitUntilShown(hasText(A_FIRST))
  }

  private fun backToTheFeedTimeline() {
    pressBack()
    waitUntilShown(screenTitle(getTestString(R.string.title_feed_subscriptions)))
    pressBack()
    waitUntilShown(screenTitle(getTestString(R.string.title_feeds)))
  }

  @Test
  fun `tapping a subscribed feed shows only its items and back returns to the list`() {
    openTimelineOf(TITLE_A)

    composeTestRule.onNode(screenTitle(TITLE_A)).assertIsDisplayed()
    composeTestRule.onNodeWithText(A_SECOND).assertIsDisplayed()
    composeTestRule.onNodeWithText(B_FIRST).assertDoesNotExist()

    pressBack()

    waitUntilShown(screenTitle(getTestString(R.string.title_feed_subscriptions)))
    composeTestRule.onNode(hasText(TITLE_B) and hasClickAction()).assertIsDisplayed()
  }

  @Test
  fun `articles marked read on the timeline of one feed stay there and leave the feed timeline`() {
    openTimelineOf(TITLE_A)
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_mark_feed_tab_read))
        .performClick()
    waitUntilShown(hasText(getTestQuantityString(R.plurals.message_feed_marked_read, 2)))
    composeTestRule.onNodeWithText(A_FIRST).assertIsDisplayed()
    composeTestRule.onNodeWithText(A_SECOND).assertIsDisplayed()

    backToTheFeedTimeline()

    waitUntilGone(hasText(A_FIRST))
    composeTestRule.onNodeWithText(A_SECOND).assertDoesNotExist()
    composeTestRule.onNodeWithText(B_FIRST).assertIsDisplayed()
  }

  @Test
  fun `showing read articles on the timeline of one feed shows them on the feed timeline`() {
    openTimelineOf(TITLE_A)
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_mark_feed_tab_read))
        .performClick()
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_show_read_feed_items))
        .performClick()

    backToTheFeedTimeline()

    waitUntilShown(hasContentDescription(getTestString(R.string.cd_hide_read_feed_items)))
    waitUntilShown(hasText(A_FIRST))
  }

  @Test
  fun `a feed marked read on the subscription list opens with every article read`() {
    waitUntilShown(hasText(B_FIRST))
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_manage_feed_subscriptions))
        .performClick()
    val row = hasText(TITLE_A) and hasClickAction() and isEnabled()
    waitUntilShown(row)
    composeTestRule
        .onNode(
            hasContentDescription(getTestString(R.string.cd_mark_feed_all_read)) and
                hasAnyAncestor(hasText(TITLE_A))
        )
        .performClick()
    waitUntilShown(hasText(getTestQuantityString(R.plurals.message_feed_marked_read, 2)))
    waitUntilShown(row)

    composeTestRule.onNode(row).performClick()

    waitUntilShown(hasText(getTestString(R.string.message_feed_all_read)))
    composeTestRule.onNodeWithText(A_FIRST).assertDoesNotExist()

    backToTheFeedTimeline()

    waitUntilGone(hasText(A_FIRST))
    composeTestRule.onNodeWithText(B_FIRST).assertIsDisplayed()
  }

  @Test
  fun `the feed timeline still opens its articles after the timeline of one feed was shown`() {
    openTimelineOf(TITLE_A)
    backToTheFeedTimeline()

    composeTestRule.onNodeWithText(B_FIRST).performClick()

    waitUntilShown(hasText(getTestString(R.string.button_open_in_browser)))
    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_item_not_found))
        .assertDoesNotExist()
    composeTestRule.onNodeWithText(B_FIRST).assertIsDisplayed()
  }

  @Test
  fun `an article opened from the timeline of one feed is read in the app`() {
    openTimelineOf(TITLE_A)

    composeTestRule.onNodeWithText(A_FIRST).performClick()

    waitUntilShown(hasText(getTestString(R.string.button_open_in_browser)))
    composeTestRule
        .onNodeWithText(getTestString(R.string.message_feed_item_not_found))
        .assertDoesNotExist()
  }

  private companion object {
    const val FEED_A = "https://a.example/feed"
    const val FEED_B = "https://b.example/feed"
    const val TITLE_A = "Blog A"
    const val TITLE_B = "Blog B"
    const val A_FIRST = "A first post"
    const val A_SECOND = "A second post"
    const val B_FIRST = "B first post"

    val FEEDS =
        mapOf(
            FEED_A to
                rss(
                    TITLE_A,
                    item("a1", A_FIRST, "Fri, 02 Jan 2026 00:00:00 GMT"),
                    item("a2", A_SECOND, "Thu, 01 Jan 2026 00:00:00 GMT"),
                ),
            FEED_B to rss(TITLE_B, item("b1", B_FIRST, "Sat, 03 Jan 2026 00:00:00 GMT")),
        )

    fun rss(title: String, vararg items: String): String =
        """<?xml version="1.0" encoding="UTF-8"?>
        <rss version="2.0"><channel><title>$title</title>${items.joinToString("")}</channel></rss>"""
            .trimIndent()

    fun item(guid: String, title: String, pubDate: String): String =
        "<item><guid isPermaLink=\"false\">$guid</guid><title>$title</title>" +
            "<link>https://example.invalid/$guid</link>" +
            "<description>Body of $title</description><pubDate>$pubDate</pubDate></item>"
  }
}
