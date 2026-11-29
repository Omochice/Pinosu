package io.github.omochice.pinosu

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.runner.RunWith

/**
 * Instrumented test, which will execute on an Android device.
 *
 * See [testing documentation](http://d.android.com/tools/testing).
 */
@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {
  @Test
  fun `debug build should use its own package name beside the release build`() {
    val appContext = InstrumentationRegistry.getInstrumentation().targetContext
    assertEquals("io.github.omochice.pinosu.debug", appContext.packageName)
  }
}
