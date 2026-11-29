package io.github.omochice.pinosu.feature.settings.domain.usecase

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen

/**
 * UseCase interface for saving startup screen preference.
 *
 * Provides abstraction for persisting startup screen setting.
 */
interface SetStartupScreenUseCase {

  /**
   * Save the startup screen preference.
   *
   * @param screen Screen to open the app on
   */
  operator fun invoke(screen: StartupScreen)
}
