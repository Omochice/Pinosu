package io.github.omochice.pinosu.feature.settings.domain.usecase

import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.github.omochice.pinosu.feature.settings.domain.repository.StartupScreenRepository
import io.mockk.every
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.MutableStateFlow

class ObserveStartupScreenUseCaseTest {

  @Test
  fun `invoke returns startupScreenFlow from repository`() {
    val startupScreenRepository: StartupScreenRepository = mockk(relaxed = true)
    val flow = MutableStateFlow(StartupScreen.Feeds)
    every { startupScreenRepository.startupScreenFlow } returns flow

    val useCase = ObserveStartupScreenUseCaseImpl(startupScreenRepository)

    assertEquals(StartupScreen.Feeds, useCase().value)
  }

  @Test
  fun `invoke returns Bookmarks as default from repository`() {
    val startupScreenRepository: StartupScreenRepository = mockk(relaxed = true)
    val flow = MutableStateFlow(StartupScreen.Bookmarks)
    every { startupScreenRepository.startupScreenFlow } returns flow

    val useCase = ObserveStartupScreenUseCaseImpl(startupScreenRepository)

    assertEquals(StartupScreen.Bookmarks, useCase().value)
  }
}
