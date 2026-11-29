package io.github.omochice.pinosu.feature.settings.data.local

import android.content.Context
import android.content.SharedPreferences
import io.github.omochice.pinosu.feature.settings.domain.model.StartupScreen
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class LocalStartupScreenDataSourceTest {

  private lateinit var context: Context
  private lateinit var sharedPreferences: SharedPreferences
  private lateinit var editor: SharedPreferences.Editor
  private lateinit var dataSource: LocalStartupScreenDataSource

  @BeforeTest
  fun setup() {
    context = mockk(relaxed = true)
    sharedPreferences = mockk(relaxed = true)
    editor = mockk(relaxed = true)

    every { context.getSharedPreferences("pinosu_settings", Context.MODE_PRIVATE) } returns
        sharedPreferences
    every { sharedPreferences.edit() } returns editor
    every { editor.putString(any(), any()) } returns editor

    dataSource = LocalStartupScreenDataSource(context)
  }

  @Test
  fun `getStartupScreen returns Bookmarks when no value is stored`() {
    every { sharedPreferences.getString("startup_screen", null) } returns null

    val result = dataSource.getStartupScreen()

    assertEquals(StartupScreen.Bookmarks, result)
  }

  @Test
  fun `getStartupScreen returns Feeds when stored value is Feeds`() {
    every { sharedPreferences.getString("startup_screen", null) } returns "Feeds"

    val result = dataSource.getStartupScreen()

    assertEquals(StartupScreen.Feeds, result)
  }

  @Test
  fun `getStartupScreen returns Bookmarks when stored value is invalid`() {
    every { sharedPreferences.getString("startup_screen", null) } returns "InvalidValue"

    val result = dataSource.getStartupScreen()

    assertEquals(StartupScreen.Bookmarks, result)
  }

  @Test
  fun `setStartupScreen saves Feeds value`() {
    dataSource.setStartupScreen(StartupScreen.Feeds)

    verify { editor.putString("startup_screen", "Feeds") }
    verify { editor.apply() }
  }

  @Test
  fun `setStartupScreen updates startupScreenFlow with new value`() {
    dataSource.setStartupScreen(StartupScreen.Feeds)

    assertEquals(StartupScreen.Feeds, dataSource.startupScreenFlow.value)
  }

  @Test
  fun `startupScreenFlow is initialized with stored value on construction`() {
    every { sharedPreferences.getString("startup_screen", null) } returns "Feeds"

    val newDataSource = LocalStartupScreenDataSource(context)

    assertEquals(StartupScreen.Feeds, newDataSource.startupScreenFlow.value)
  }
}
