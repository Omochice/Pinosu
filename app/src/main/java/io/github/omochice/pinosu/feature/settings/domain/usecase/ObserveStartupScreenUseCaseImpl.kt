package io.github.omochice.pinosu.feature.settings.domain.usecase

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.repository.StartupScreenRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.StateFlow

/**
 * Implementation of ObserveStartupScreenUseCase.
 *
 * Provides reactive observation of startup screen preference changes via StateFlow.
 */
class ObserveStartupScreenUseCaseImpl
@Inject
constructor(
    private val startupScreenRepository: StartupScreenRepository,
) : ObserveStartupScreenUseCase {

  override fun invoke(): StateFlow<StartupScreen> = startupScreenRepository.startupScreenFlow
}
