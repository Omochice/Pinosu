package io.github.omochice.pinosu.feature.settings.data.repository

import io.github.omochice.pinosu.feature.settings.data.local.LocalStartupScreenDataSource
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.repository.StartupScreenRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.StateFlow

/**
 * Local implementation of [StartupScreenRepository].
 *
 * Delegates to [LocalStartupScreenDataSource] for startup screen preference persistence.
 */
@Singleton
class LocalStartupScreenRepository
@Inject
constructor(
    private val localStartupScreenDataSource: LocalStartupScreenDataSource,
) : StartupScreenRepository {

  override val startupScreenFlow: StateFlow<StartupScreen> =
      localStartupScreenDataSource.startupScreenFlow

  override fun setStartupScreen(screen: StartupScreen) {
    localStartupScreenDataSource.setStartupScreen(screen)
  }
}
