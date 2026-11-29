package io.github.omochice.pinosu.feature.settings.domain.usecase

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.repository.StartupScreenRepository
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.BeforeTest
import kotlin.test.Test

class SetStartupScreenUseCaseTest {

  private lateinit var startupScreenRepository: StartupScreenRepository
  private lateinit var useCase: SetStartupScreenUseCase

  @BeforeTest
  fun setup() {
    startupScreenRepository = mockk(relaxed = true)
    useCase = SetStartupScreenUseCaseImpl(startupScreenRepository)
  }

  @Test
  fun `invoke saves Bookmarks to repository`() {
    useCase(StartupScreen.Bookmarks)

    verify { startupScreenRepository.setStartupScreen(StartupScreen.Bookmarks) }
  }

  @Test
  fun `invoke saves Feeds to repository`() {
    useCase(StartupScreen.Feeds)

    verify { startupScreenRepository.setStartupScreen(StartupScreen.Feeds) }
  }
}
