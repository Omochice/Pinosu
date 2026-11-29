package io.github.omochice.pinosu.feature.feed.presentation.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp

private val ContentPadding = 16.dp

/**
 * Centers [content] inside a scrollable list so that PullToRefreshBox still receives the pull
 *
 * The space [content] is centered in is at least as tall as the list and grows with [content]. It
 * is not pinned to the height of the list, because content taller than the list, as on a short
 * window with a large font, would then be squeezed or cut off with nothing to scroll.
 *
 * @param header Items listed above [content]
 * @param content What to center
 */
@Composable
internal fun ScrollableCenteredBox(
    header: LazyListScope.() -> Unit = {},
    content: @Composable () -> Unit,
) {
  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val heightOfList =
        with(LocalDensity.current) {
          (constraints.maxHeight - 2 * ContentPadding.roundToPx()).coerceAtLeast(0).toDp()
        }
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(ContentPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
          header()
          item {
            Box(
                modifier = Modifier.fillParentMaxWidth().heightIn(min = heightOfList),
                contentAlignment = Alignment.Center) {
                  content()
                }
          }
        }
  }
}
