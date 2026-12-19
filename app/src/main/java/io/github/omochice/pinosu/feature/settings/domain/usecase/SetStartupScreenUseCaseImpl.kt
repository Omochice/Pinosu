package io.github.omochice.pinosu.feature.settings.domain.usecase

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.repository.StartupScreenRepository
import javax.inject.Inject

/**
 * Implementation of SetStartupScreenUseCase.
 *
 * Delegates to StartupScreenRepository for startup screen persistence.
 */
class SetStartupScreenUseCaseImpl
@Inject
constructor(
    private val startupScreenRepository: StartupScreenRepository,
) : SetStartupScreenUseCase {

  override fun invoke(screen: StartupScreen) {
    startupScreenRepository.setStartupScreen(screen)
  }
}
