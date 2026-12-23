package com.flixvora.ui.design

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import com.flixvora.core.sfx.LocalFeedback
import com.flixvora.core.sfx.Sfx
import kotlinx.coroutines.flow.drop

/**
 * One tick per step of a horizontal rail. The first value is dropped: a rail that appears already
 * scrolled (because its items were reloaded) must not sound like the user swiped it.
 *
 * No haptic here on purpose. A buzz per card while dragging feels like a faulty motor; the sound
 * alone carries the movement.
 */
@Composable
fun RailSwipeSound(
    state: LazyListState,
    event: Sfx = Sfx.RAIL_SWIPE,
) {
    val feedback = LocalFeedback.current
    LaunchedEffect(state, event) {
        snapshotFlow { state.firstVisibleItemIndex }
            .drop(1)
            .collect { feedback.play(event) }
    }
}

/** One tick per row of a vertical grid or feed, for the same reason and with the same first-value skip. */
@Composable
fun GridScrollSound(state: LazyGridState) {
    val feedback = LocalFeedback.current
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }
            .drop(1)
            .collect { feedback.play(Sfx.GRID_SCROLL) }
    }
}

/** Feed variant: the Home tab scrolls a single column, not a grid. */
@Composable
fun FeedScrollSound(state: LazyListState) {
    val feedback = LocalFeedback.current
    LaunchedEffect(state) {
        snapshotFlow { state.firstVisibleItemIndex }
            .drop(1)
            .collect { feedback.play(Sfx.GRID_SCROLL) }
    }
}
