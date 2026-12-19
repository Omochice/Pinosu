package io.github.omochice.pinosu.architecture

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.verify.assertFalse
import kotlin.test.Test

class TimeSourceTest {

  @Test
  fun `production code reads the current time from an injected Clock`() {
    Konsist.scopeFromProduction().files.assertFalse {
      it.hasTextContaining("System.currentTimeMillis")
    }
  }
}
