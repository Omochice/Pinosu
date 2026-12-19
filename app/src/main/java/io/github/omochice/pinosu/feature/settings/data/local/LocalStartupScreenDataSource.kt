package io.github.omochice.pinosu.feature.settings.data.local

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Local data source for the startup screen setting.
 *
 * Stores the preference in the same SharedPreferences file as [LocalSettingsDataSource] and
 * provides an observable StateFlow for reactive updates.
 */
@Singleton
class LocalStartupScreenDataSource
@Inject
constructor(
    @param:ApplicationContext private val context: Context,
) {
  private val sharedPreferences: SharedPreferences by lazy {
    context.getSharedPreferences(LocalSettingsDataSource.PREFS_NAME, Context.MODE_PRIVATE)
  }

  private val _startupScreenFlow = MutableStateFlow(getStartupScreen())

  /** Observable StateFlow of startup screen preference */
  val startupScreenFlow: StateFlow<StartupScreen> = _startupScreenFlow.asStateFlow()

  /**
   * Retrieve startup screen preference.
   *
   * @return Stored startup screen, defaults to Bookmarks if not set or invalid
   */
  fun getStartupScreen(): StartupScreen {
    val value = sharedPreferences.getString(KEY_STARTUP_SCREEN, null)
    return try {
      value?.let { StartupScreen.valueOf(it) } ?: StartupScreen.Bookmarks
    } catch (_: IllegalArgumentException) {
      StartupScreen.Bookmarks
    }
  }

  /**
   * Save startup screen preference and emit to observers.
   *
   * @param screen Startup screen to save
   */
  fun setStartupScreen(screen: StartupScreen) {
    sharedPreferences.edit { putString(KEY_STARTUP_SCREEN, screen.name) }
    _startupScreenFlow.value = screen
  }

  companion object {
    internal const val KEY_STARTUP_SCREEN = "startup_screen"
  }
}
