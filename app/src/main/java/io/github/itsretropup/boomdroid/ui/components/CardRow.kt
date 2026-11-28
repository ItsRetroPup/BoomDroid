package io.github.itsretropup.boomdroid.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Space before the first card, matching the hero's left edge. */
private val ROW_START = 56.dp

/**
 * A horizontal row of cards that scrolls like a console dashboard: the focused card always
 * slides to the same spot at the start of the row, and the row glides under it.
 *
 * How: when focus moves, Compose asks a BringIntoViewSpec "this item is [offset] from the
 * row's start; how far should we scroll?". Android's default answer is "only as little as
 * needed to make it fit", so the row sits still and then lurches once the cursor hits the
 * edge. Our answer is "scroll until the item sits at ROW_START". Every move then scrolls the
 * same, steady amount, which reads as smooth. Near the end of the list the row simply can't
 * scroll further, so the last cards are reached without leaving empty space.
 *
 * It is marked experimental in Compose (the API may still change), hence the OptIn.
 *
 * @param topRoom space above the cards for the focused card to grow into without being cut off.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CardRow(
    topRoom: Dp,
    verticalAlignment: Alignment.Vertical = Alignment.Bottom,
    state: LazyListState = rememberLazyListState(),
    start: Dp = ROW_START,
    content: LazyListScope.() -> Unit,
) {
    val startPx = with(LocalDensity.current) { start.toPx() }
    val pivot = remember(startPx) {
        object : BringIntoViewSpec {
            override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
                offset - startPx
        }
    }
    CompositionLocalProvider(LocalBringIntoViewSpec provides pivot) {
        LazyRow(
            state = state,
            contentPadding = PaddingValues(start = start, end = ROW_START, top = topRoom, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
            verticalAlignment = verticalAlignment,
            content = content,
        )
    }
}
