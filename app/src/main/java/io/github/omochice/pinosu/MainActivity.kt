package io.github.omochice.pinosu

import android.app.LocaleManager
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import android.os.LocaleList
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import dagger.hilt.android.AndroidEntryPoint
import io.github.omochice.pinosu.core.model.Pubkey
import io.github.omochice.pinosu.core.navigation.AppInfo
import io.github.omochice.pinosu.core.navigation.Bookmark
import io.github.omochice.pinosu.core.navigation.BookmarkDetail
import io.github.omochice.pinosu.core.navigation.Feed
import io.github.omochice.pinosu.core.navigation.License
import io.github.omochice.pinosu.core.navigation.Login
import io.github.omochice.pinosu.core.navigation.Main
import io.github.omochice.pinosu.core.navigation.PostBookmark
import io.github.omochice.pinosu.core.navigation.Route
import io.github.omochice.pinosu.core.navigation.Settings
import io.github.omochice.pinosu.core.navigation.defaultEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultExitTransition
import io.github.omochice.pinosu.core.navigation.defaultPopEnterTransition
import io.github.omochice.pinosu.core.navigation.defaultPopExitTransition
import io.github.omochice.pinosu.core.navigation.navigateFromDrawer
import io.github.omochice.pinosu.core.nip.nip55.Nip55SignerClient
import io.github.omochice.pinosu.core.nip.nipb0.NipB0
import io.github.omochice.pinosu.feature.appinfo.presentation.model.AppInfoUiState
import io.github.omochice.pinosu.feature.appinfo.presentation.ui.AppInfoScreen
import io.github.omochice.pinosu.feature.auth.presentation.ui.LoginScreen
import io.github.omochice.pinosu.feature.auth.presentation.viewmodel.LoginViewModel
import io.github.omochice.pinosu.feature.bookmark.presentation.ui.BookmarkScreen
import io.github.omochice.pinosu.feature.bookmark.presentation.viewmodel.BookmarkViewModel
import io.github.omochice.pinosu.feature.comment.presentation.ui.BookmarkDetailScreen
import io.github.omochice.pinosu.feature.comment.presentation.ui.BookmarkInfo
import io.github.omochice.pinosu.feature.comment.presentation.viewmodel.BookmarkDetailViewModel
import io.github.omochice.pinosu.feature.feed.presentation.feedDestinations
import io.github.omochice.pinosu.feature.license.presentation.ui.LicenseScreen
import io.github.omochice.pinosu.feature.main.presentation.ui.MainScreen
import io.github.omochice.pinosu.feature.postbookmark.presentation.ui.PostBookmarkScreen
import io.github.omochice.pinosu.feature.postbookmark.presentation.viewmodel.PostBookmarkViewModel
import io.github.omochice.pinosu.feature.settings.data.local.LocalSettingsDataSource
import io.github.omochice.pinosu.feature.settings.domain.model.LanguageMode
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveLanguageModeUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveStartupScreenUseCase
import io.github.omochice.pinosu.feature.settings.domain.usecase.ObserveThemeModeUseCase
import io.github.omochice.pinosu.feature.settings.presentation.ui.SettingsScreen
import io.github.omochice.pinosu.feature.settings.presentation.viewmodel.SettingsViewModel
import io.github.omochice.pinosu.feature.shareintent.domain.model.SharedContent
import io.github.omochice.pinosu.feature.shareintent.domain.usecase.ExtractSharedContentUseCase
import io.github.omochice.pinosu.ui.drawer.AppDrawer
import io.github.omochice.pinosu.ui.theme.PinosuTheme
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * Main Activity for Pinosu application
 *
 * Entry point of the app that sets up Hilt dependency injection and Compose UI. Handles NIP-55
 * signer integration for Nostr authentication, ACTION_SEND intents for shared content, and theme
 * mode observation for applying user's theme preference.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

  private val loginViewModel: LoginViewModel by viewModels()

  @Inject lateinit var nip55SignerClient: Nip55SignerClient

  @Inject lateinit var extractSharedContentUseCase: ExtractSharedContentUseCase

  @Inject lateinit var observeThemeModeUseCase: ObserveThemeModeUseCase

  @Inject lateinit var observeLanguageModeUseCase: ObserveLanguageModeUseCase

  @Inject lateinit var observeStartupScreenUseCase: ObserveStartupScreenUseCase

  @androidx.annotation.VisibleForTesting
  internal var pendingSharedContent by mutableStateOf<SharedContent?>(null)

  @androidx.annotation.VisibleForTesting internal var contentConsumed = false

  override fun attachBaseContext(newBase: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
      val prefs =
          newBase.getSharedPreferences(LocalSettingsDataSource.PREFS_NAME, Context.MODE_PRIVATE)
      val languageValue = prefs.getString(LocalSettingsDataSource.KEY_LANGUAGE_MODE, null)
      val locale =
          when (languageValue) {
            LanguageMode.English.name -> Locale.ENGLISH
            LanguageMode.Japanese.name -> Locale.JAPANESE
            else -> null
          }
      if (locale != null) {
        Locale.setDefault(locale)
        val config = Configuration(newBase.resources.configuration)
        config.setLocales(LocaleList(locale))
        super.attachBaseContext(newBase.createConfigurationContext(config))
        return
      } else {
        // Restore system locale in case a previous session set Locale.setDefault
        // to an app-specific locale; otherwise date/number formatting stays stale.
        Locale.setDefault(newBase.resources.configuration.locales[0])
      }
    }
    super.attachBaseContext(newBase)
  }

  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()

    loginViewModel.checkLoginState()

    contentConsumed = savedInstanceState?.getBoolean(KEY_CONTENT_CONSUMED) == true
    if (!contentConsumed) {
      pendingSharedContent = extractSharedContentUseCase(intent)
    }

    setContent {
      val themeMode by observeThemeModeUseCase().collectAsStateWithLifecycle()
      val languageMode by observeLanguageModeUseCase().collectAsStateWithLifecycle()
      val startupScreen = rememberSaveable { observeStartupScreenUseCase().value }

      // Skip the initial emission to avoid unnecessary recreate() on launch;
      // attachBaseContext already applied the saved locale for API < 33.
      var appliedLanguageOnce by remember { mutableStateOf(false) }
      LaunchedEffect(languageMode) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          val localeList =
              when (languageMode) {
                LanguageMode.System -> LocaleList.getEmptyLocaleList()
                LanguageMode.English -> LocaleList.forLanguageTags("en")
                LanguageMode.Japanese -> LocaleList.forLanguageTags("ja")
              }
          getSystemService(LocaleManager::class.java).applicationLocales = localeList
        } else {
          if (appliedLanguageOnce) {
            recreate()
          }
          appliedLanguageOnce = true
        }
      }

      PinosuTheme(themeMode = themeMode) {
        PinosuApp(
            viewModel = loginViewModel,
            nip55SignerClient = nip55SignerClient,
            startupScreen = startupScreen,
            pendingSharedContent = pendingSharedContent,
            onSharedContentConsumed = {
              pendingSharedContent = null
              contentConsumed = true
            })
      }
    }
  }

  override fun onSaveInstanceState(outState: Bundle) {
    super.onSaveInstanceState(outState)
    outState.putBoolean(KEY_CONTENT_CONSUMED, contentConsumed)
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    setIntent(intent)
    contentConsumed = false
    pendingSharedContent = extractSharedContentUseCase(intent)
  }

  companion object {
    private const val KEY_CONTENT_CONSUMED = "shared_content_consumed"
  }
}

/**
 * Root composable for Pinosu application
 *
 * Sets up navigation and handles authentication state transitions between login, main, and bookmark
 * screens. Includes drawer navigation for authenticated screens.
 *
 * @param viewModel ViewModel managing login/logout state
 * @param nip55SignerClient Client for NIP-55 communication
 * @param startupScreen Screen to open on once the user is logged in
 * @param pendingSharedContent Content received from an external share intent, or null
 * @param onSharedContentConsumed Callback invoked after navigating to consume the shared content
 */
@Composable
fun PinosuApp(
    viewModel: LoginViewModel,
    nip55SignerClient: Nip55SignerClient,
    startupScreen: StartupScreen = StartupScreen.Bookmarks,
    pendingSharedContent: SharedContent? = null,
    onSharedContentConsumed: () -> Unit = {}
) {
  val navController = rememberNavController()
  val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
  val scope = rememberCoroutineScope()

  val mainUiState by viewModel.mainUiState.collectAsStateWithLifecycle()
  val loginUiState by viewModel.uiState.collectAsStateWithLifecycle()

  var showReadOnlyShareWarning by remember { mutableStateOf(false) }

  val nip55Launcher =
      rememberLauncherForActivityResult(
          contract = ActivityResultContracts.StartActivityForResult()) { result ->
            viewModel.processNip55Response(result.resultCode, result.data)
          }

  val startupRoute = startupScreen.toRoute()
  val startDestination: Route = mainUiState.userPubkey?.let { startupRoute } ?: Login

  LaunchedEffect(mainUiState.userPubkey) {
    if (mainUiState.userPubkey != null) {
      val currentDestination = navController.currentBackStackEntry?.destination
      if (currentDestination?.hasRoute<Login>() ?: false) {
        navController.navigate(startupRoute) {
          popUpTo<Login> { inclusive = true }
          launchSingleTop = true
        }
      }
    }
  }

  LaunchedEffect(pendingSharedContent, mainUiState.userPubkey, mainUiState.isReadOnly) {
    val content = pendingSharedContent
    if (content != null && mainUiState.userPubkey != null) {
      if (mainUiState.isReadOnly) {
        showReadOnlyShareWarning = true
        onSharedContentConsumed()
      } else {
        navController.navigate(
            PostBookmark(sharedUrl = content.url, sharedComment = content.comment)) {
              launchSingleTop = true
            }
        onSharedContentConsumed()
      }
    }
  }

  if (showReadOnlyShareWarning) {
    AlertDialog(
        onDismissRequest = { showReadOnlyShareWarning = false },
        title = { Text(stringResource(R.string.dialog_title_read_only_share_warning)) },
        text = { Text(stringResource(R.string.dialog_message_read_only_share_warning)) },
        confirmButton = {
          TextButton(onClick = { showReadOnlyShareWarning = false }) {
            Text(stringResource(R.string.button_ok))
          }
        })
  }

  ModalNavigationDrawer(
      drawerState = drawerState,
      gesturesEnabled = true,
      drawerContent = {
        AppDrawer(
            onNavigate = { route -> navController.navigateFromDrawer(route) },
            onLogout = { viewModel.onLogoutButtonClicked() },
            onCloseDrawer = { scope.launch { drawerState.close() } })
      }) {
        NavHost(navController = navController, startDestination = startDestination) {
          composable<Login>(
              enterTransition = { defaultEnterTransition },
              exitTransition = { defaultExitTransition },
              popEnterTransition = { defaultPopEnterTransition },
              popExitTransition = { defaultPopExitTransition }) {
                LoginScreen(
                    uiState = loginUiState,
                    onLoginButtonClick = {
                      viewModel.onLoginButtonClicked()
                      if (nip55SignerClient.checkNip55SignerInstalled()) {
                        val intent = nip55SignerClient.createPublicKeyIntent()
                        nip55Launcher.launch(intent)
                      }
                    },
                    onDismissDialog = { viewModel.dismissError() },
                    onInstallNip55Signer = {
                      // TODO: Implement Play Store link
                    },
                    onRetry = {
                      viewModel.onRetryLogin()
                      if (nip55SignerClient.checkNip55SignerInstalled()) {
                        val intent = nip55SignerClient.createPublicKeyIntent()
                        nip55Launcher.launch(intent)
                      }
                    },
                    onLoginSuccess = {
                      // Navigation is handled by LaunchedEffect(mainUiState.userPubkey)
                      // to avoid conflicting with share-intent navigation to PostBookmark.
                      viewModel.dismissError()
                    },
                    onReadOnlyLoginSubmit = { npub -> viewModel.onReadOnlyLoginSubmit(npub) })
              }

          composable<Main>(
              enterTransition = { defaultEnterTransition },
              exitTransition = { defaultExitTransition },
              popEnterTransition = { defaultPopEnterTransition },
              popExitTransition = { defaultPopExitTransition }) {
                LaunchedEffect(mainUiState.userPubkey) {
                  mainUiState.userPubkey
                      ?: navController.navigate(Login) { popUpTo<Main> { inclusive = true } }
                }

                MainScreen(
                    uiState = mainUiState,
                    onLogout = { viewModel.onLogoutButtonClicked() },
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onNavigateToLogin = {})
              }

          composable<Bookmark>(
              enterTransition = { defaultEnterTransition },
              exitTransition = { defaultExitTransition },
              popEnterTransition = { defaultPopEnterTransition },
              popExitTransition = { defaultPopExitTransition }) {
                val bookmarkViewModel: BookmarkViewModel = hiltViewModel()
                val bookmarkUiState by bookmarkViewModel.uiState.collectAsStateWithLifecycle()

                LaunchedEffect(mainUiState.userPubkey) {
                  mainUiState.userPubkey
                      ?: navController.navigate(Login) { popUpTo<Bookmark> { inclusive = true } }
                }

                BookmarkScreen(
                    uiState = bookmarkUiState,
                    onRefresh = { mode -> bookmarkViewModel.loadTab(mode, forceReload = true) },
                    onLoad = { mode -> bookmarkViewModel.loadTab(mode) },
                    onOpenDrawer = { scope.launch { drawerState.open() } },
                    onTabSelected = { tab -> bookmarkViewModel.selectTab(tab) },
                    onAddBookmark = { navController.navigate(PostBookmark()) },
                    onBookmarkDetailNavigate = { bookmark ->
                      navigateToBookmarkDetail(navController, bookmark)
                    },
                    onLoadMore = { mode -> bookmarkViewModel.loadMore(mode) },
                    isReadOnly = mainUiState.isReadOnly)
              }

          feedDestinations(
              navController = navController,
              isLoggedIn = { mainUiState.userPubkey != null },
              isReadOnly = { mainUiState.isReadOnly },
              onOpenDrawer = { scope.launch { drawerState.open() } })

          composable<PostBookmark>(
              enterTransition = { defaultEnterTransition },
              exitTransition = { defaultExitTransition },
              popEnterTransition = { defaultPopEnterTransition },
              popExitTransition = { defaultPopExitTransition }) { backStackEntry ->
                val postBookmarkRoute = backStackEntry.toRoute<PostBookmark>()
                val postBookmarkViewModel: PostBookmarkViewModel = hiltViewModel()
                val postBookmarkUiState by
                    postBookmarkViewModel.uiState.collectAsStateWithLifecycle()

                val signEventLauncher =
                    rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()) { result ->
                          postBookmarkViewModel.processSignedEvent(result.resultCode, result.data)
                        }

                LaunchedEffect(mainUiState.userPubkey) {
                  mainUiState.userPubkey
                      ?: navController.navigate(Login) {
                        popUpTo<PostBookmark> { inclusive = true }
                      }
                }

                LaunchedEffect(postBookmarkUiState.postSuccess) {
                  if (postBookmarkUiState.postSuccess) {
                    navController.navigateUp()
                  }
                }

                LaunchedEffect(postBookmarkRoute) {
                  if (postBookmarkRoute.editUrl != null) {
                    postBookmarkViewModel.initializeForEdit(
                        url = postBookmarkRoute.editUrl,
                        title = postBookmarkRoute.editTitle.orEmpty(),
                        categories = postBookmarkRoute.editCategories.orEmpty(),
                        comment = postBookmarkRoute.editComment.orEmpty())
                  } else {
                    postBookmarkViewModel.initializeForNew(
                        url = postBookmarkRoute.sharedUrl,
                        title = postBookmarkRoute.sharedTitle,
                        comment = postBookmarkRoute.sharedComment)
                  }
                }

                PostBookmarkScreen(
                    uiState = postBookmarkUiState,
                    onUrlChange = { postBookmarkViewModel.updateUrl(it) },
                    onTitleChange = { postBookmarkViewModel.updateTitle(it) },
                    onCategoriesChange = { postBookmarkViewModel.updateCategories(it) },
                    onCommentChange = { postBookmarkViewModel.updateComment(it) },
                    onPostClick = {
                      postBookmarkViewModel.prepareSignEventIntent { intent ->
                        intent?.let { signEventLauncher.launch(it) }
                      }
                    },
                    onNavigateBack = { navController.navigateUp() },
                    onDismissError = { postBookmarkViewModel.dismissError() })
              }

          composable<BookmarkDetail>(
              enterTransition = { defaultEnterTransition },
              exitTransition = { defaultExitTransition },
              popEnterTransition = { defaultPopEnterTransition },
              popExitTransition = { defaultPopExitTransition }) { backStackEntry ->
                val route = backStackEntry.toRoute<BookmarkDetail>()
                val detailViewModel: BookmarkDetailViewModel = hiltViewModel()
                val detailUiState by detailViewModel.uiState.collectAsStateWithLifecycle()

                val signCommentLauncher =
                    rememberLauncherForActivityResult(
                        contract = ActivityResultContracts.StartActivityForResult()) { result ->
                          detailViewModel.processSignedComment(result.resultCode, result.data)
                        }

                LaunchedEffect(mainUiState.userPubkey) {
                  mainUiState.userPubkey
                      ?: navController.navigate(Login) {
                        popUpTo<BookmarkDetail> { inclusive = true }
                      }
                }

                val loadComments = {
                  detailViewModel.loadComments(
                      rootPubkey = route.authorPubkey,
                      identifier = route.identifier,
                      rootEventId = route.eventId,
                      authorContent = route.content,
                      authorCreatedAt = route.createdAt)
                }

                LaunchedEffect(route) { loadComments() }

                LaunchedEffect(detailUiState.postSuccess) {
                  if (detailUiState.postSuccess) {
                    detailViewModel.resetPostSuccess()
                    loadComments()
                  }
                }

                BookmarkDetailScreen(
                    uiState = detailUiState,
                    bookmarkInfo =
                        BookmarkInfo(
                            title = route.title,
                            urls = route.urls,
                            createdAt = route.createdAt,
                            imageUrl = route.imageUrl,
                            authorPubkey = route.authorPubkey),
                    onCommentInputChange = { detailViewModel.updateCommentInput(it) },
                    onPostComment = {
                      detailViewModel.prepareSignCommentIntent(
                          rootPubkey = route.authorPubkey,
                          identifier = route.identifier,
                          rootEventId = route.eventId) { intent ->
                            intent?.let { signCommentLauncher.launch(it) }
                          }
                    },
                    onNavigateBack = { navController.navigateUp() },
                    onDismissError = { detailViewModel.dismissError() },
                    onOpenUrlFailed = { detailViewModel.onOpenUrlFailed() },
                    isReadOnly = mainUiState.isReadOnly,
                    onEditBookmark =
                        remember(mainUiState.isReadOnly, mainUiState.userPubkey, route) {
                          if (!mainUiState.isReadOnly &&
                              route.authorPubkey ==
                                  mainUiState.userPubkey?.let { Pubkey.parse(it)?.hex }) {
                            {
                              navController.navigate(
                                  PostBookmark(
                                      editUrl = route.identifier,
                                      editTitle = route.title,
                                      editCategories = route.categories,
                                      editComment = route.content,
                                  ))
                            }
                          } else {
                            null
                          }
                        })
              }

          composable<License>(
              enterTransition = { EnterTransition.None },
              exitTransition = { ExitTransition.None },
              popEnterTransition = { EnterTransition.None },
              popExitTransition = { ExitTransition.None }) {
                LicenseScreen(onNavigateUp = { navController.navigateUp() })
              }

          composable<AppInfo>(
              enterTransition = { EnterTransition.None },
              exitTransition = { ExitTransition.None },
              popEnterTransition = { EnterTransition.None },
              popExitTransition = { ExitTransition.None }) {
                AppInfoScreen(
                    uiState =
                        AppInfoUiState(
                            versionName = BuildConfig.VERSION_NAME,
                            commitHash = BuildConfig.COMMIT_HASH,
                        ),
                    onNavigateUp = { navController.navigateUp() },
                )
              }

          composable<Settings>(
              enterTransition = { EnterTransition.None },
              exitTransition = { ExitTransition.None },
              popEnterTransition = { EnterTransition.None },
              popExitTransition = { ExitTransition.None }) {
                val settingsViewModel: SettingsViewModel = hiltViewModel()
                val settingsUiState by settingsViewModel.uiState.collectAsStateWithLifecycle()

                SettingsScreen(
                    uiState = settingsUiState,
                    onNavigateUp = { navController.navigateUp() },
                    onDisplayModeChange = { mode -> settingsViewModel.setDisplayMode(mode) },
                    onThemeModeChange = { mode -> settingsViewModel.setThemeMode(mode) },
                    onLanguageModeChange = { mode -> settingsViewModel.setLanguageMode(mode) },
                    onAddBootstrapRelay = { url -> settingsViewModel.addBootstrapRelay(url) },
                    onRemoveBootstrapRelay = { url -> settingsViewModel.removeBootstrapRelay(url) },
                    onResetBootstrapRelays = { settingsViewModel.resetBootstrapRelays() },
                    onClientTagEnabledChange = { enabled ->
                      settingsViewModel.setClientTagEnabled(enabled)
                    },
                    onStartupScreenChange = { screen ->
                      settingsViewModel.setStartupScreen(screen)
                    })
              }
        }
      }
}

private fun StartupScreen.toRoute(): Route =
    when (this) {
      StartupScreen.Bookmarks -> Bookmark
      StartupScreen.Feeds -> Feed
    }

/**
 * Navigate to bookmark detail screen if the bookmark has valid event data
 *
 * @param navController Navigation controller for navigation
 * @param bookmark Bookmark item to navigate to
 */
private fun navigateToBookmarkDetail(
    navController: androidx.navigation.NavController,
    bookmark: io.github.omochice.pinosu.feature.bookmark.domain.model.BookmarkItem,
) {
  val event = bookmark.event ?: return
  val identifier =
      event.tags.firstOrNull { it.isNotEmpty() && it[0] == NipB0.Tag.IDENTIFIER }?.getOrNull(1)
          ?: return
  val eventId = bookmark.eventId ?: return
  val categories = event.tags.filter { it.size >= 2 && it[0] == NipB0.Tag.CATEGORY }.map { it[1] }
  navController.navigate(
      BookmarkDetail(
          eventId = eventId,
          authorPubkey = event.author,
          identifier = identifier,
          title = bookmark.title,
          content = event.content,
          createdAt = event.createdAt,
          urls = bookmark.urls,
          imageUrl = bookmark.imageUrl,
          categories = categories,
      ))
}
