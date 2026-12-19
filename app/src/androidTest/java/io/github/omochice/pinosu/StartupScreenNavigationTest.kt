package io.github.omochice.pinosu

import android.content.Intent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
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
import io.github.omochice.pinosu.feature.settings.di.StartupScreenModule
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveStartupScreenUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.SetStartupScreenUseCase
import io.github.omochice.pinosu.feature.shareintent.di.ShareIntentModule
import io.github.omochice.pinosu.feature.shareintent.domain.usecase.ExtractSharedContentUseCase
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Rule
import org.junit.runner.RunWith

/** Verifies that a logged-in user lands on the startup screen chosen in Settings. */
@HiltAndroidTest
@UninstallModules(AuthModule::class, ShareIntentModule::class, StartupScreenModule::class)
@RunWith(AndroidJUnit4::class)
class StartupScreenNavigationTest {

  @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

  @get:Rule(order = 1) val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val testUser =
      User(
          pubkey =
              requireNotNull(Pubkey.parse("npub1" + "1234567890abcdef".repeat(3) + "1234567890a"))
      )

  private val startupScreen = MutableStateFlow(StartupScreen.Feeds)

  @BindValue
  @JvmField
  val observeStartupScreenUseCase: ObserveStartupScreenUseCase =
      object : ObserveStartupScreenUseCase {
        override fun invoke() = startupScreen.asStateFlow()
      }

  @BindValue
  @JvmField
  val setStartupScreenUseCase: SetStartupScreenUseCase =
      object : SetStartupScreenUseCase {
        override fun invoke(screen: StartupScreen) {
          startupScreen.value = screen
        }
      }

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

  init {
    every { mockExtractSharedContentUseCase(any()) } returns null
    coEvery { mockGetLoginStateUseCase() } returns testUser
  }

  @BeforeTest
  fun setup() {
    hiltRule.inject()
  }

  private fun screenTitle(text: String): SemanticsMatcher = hasText(text) and !hasClickAction()

  private fun waitUntilShown(matcher: SemanticsMatcher) {
    composeTestRule.waitUntil(timeoutMillis = 10_000) {
      composeTestRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()
    }
  }

  @Test
  fun `app opens on Feeds when Feeds is the startup screen`() {
    val feedsTitle = screenTitle(getTestString(R.string.title_feeds))

    waitUntilShown(feedsTitle)

    composeTestRule.onNode(feedsTitle).assertIsDisplayed()
  }

  @Test
  fun `choosing another startup screen in Settings keeps the user on Settings`() {
    waitUntilShown(screenTitle(getTestString(R.string.title_feeds)))
    composeTestRule
        .onNodeWithContentDescription(getTestString(R.string.cd_open_menu))
        .performClick()
    composeTestRule
        .onNode(hasText(getTestString(R.string.menu_settings)) and hasClickAction())
        .performClick()
    val settingsTitle = screenTitle(getTestString(R.string.title_settings))
    waitUntilShown(settingsTitle)

    composeTestRule
        .onNode(hasText(getTestString(R.string.menu_bookmarks)) and isSelectable())
        .performScrollTo()
        .performClick()
    composeTestRule.waitForIdle()

    assertEquals(StartupScreen.Bookmarks, startupScreen.value)
    composeTestRule.onNode(settingsTitle).assertIsDisplayed()
    composeTestRule.onNode(bookmarkScreenTitle()).assertDoesNotExist()
  }
}
