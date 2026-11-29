package io.github.omochice.pinosu.feature.settings.domain.repository

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import kotlinx.coroutines.flow.StateFlow

/**
 * Repository interface for the startup screen setting.
 *
 * Provides access to the startup screen preference with reactive updates.
 */
interface StartupScreenRepository {

  /** Observable StateFlow of startup screen preference */
  val startupScreenFlow: StateFlow<StartupScreen>

  /**
   * Save startup screen preference.
   *
   * @param screen Screen to open the app on
   */
  fun setStartupScreen(screen: StartupScreen)
}
