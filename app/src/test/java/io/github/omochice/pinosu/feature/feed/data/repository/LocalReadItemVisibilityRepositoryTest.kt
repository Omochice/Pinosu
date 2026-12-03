package io.github.omochice.pinosu.feature.feed.data.repository

import android.content.Context
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LocalReadItemVisibilityRepositoryTest {

  private val context: Context = RuntimeEnvironment.getApplication()

  /** A repository of a fresh run of the app, which knows only what earlier runs stored */
  private fun repository() = LocalReadItemVisibilityRepository(context)

  @Test
  fun `read items are hidden until the user chooses otherwise`() {
    assertFalse(repository().showsReadItems.value)
  }

  @Test
  fun `the choice to show read items is remembered by a later run of the app`() {
    repository().setShowsReadItems(true)

    assertTrue(repository().showsReadItems.value)
  }

  @Test
  fun `the choice to hide read items again is remembered by a later run of the app`() {
    repository().setShowsReadItems(true)
    repository().setShowsReadItems(false)

    assertFalse(repository().showsReadItems.value)
  }
}
