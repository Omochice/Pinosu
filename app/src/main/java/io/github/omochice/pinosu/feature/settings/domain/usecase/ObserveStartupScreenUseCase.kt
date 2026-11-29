package io.github.omochice.pinosu.feature.settings.domain.usecase

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import kotlinx.coroutines.flow.StateFlow

/**
 * UseCase interface for observing startup screen preference changes.
 *
 * Provides reactive updates when startup screen setting changes.
 */
interface ObserveStartupScreenUseCase {

  /**
   * Observe startup screen preference changes.
   *
   * @return StateFlow that emits startup screen changes
   */
  operator fun invoke(): StateFlow<StartupScreen>
}
