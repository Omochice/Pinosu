package io.github.omochice.pinosu.feature.bookmark.presentation.ui

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NearEndTest {

  @Test
  fun `nothing visible is not near the end`() {
    assertFalse(isNearEnd(lastVisibleIndex = null, totalItemsCount = 0))
  }

  @Test
  fun `the second to last item is near the end`() {
    assertTrue(isNearEnd(lastVisibleIndex = 8, totalItemsCount = 10))
  }

  @Test
  fun `the third to last item is not near the end`() {
    assertFalse(isNearEnd(lastVisibleIndex = 7, totalItemsCount = 10))
  }
}
