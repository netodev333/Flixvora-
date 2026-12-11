package com.flixvora.ui.design

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The nav bar floats over every screen, so a list that only reserved its own breathing room left
 * its last row under the bar (the settings, rankings and inbox bug). The padding is now the bar's
 * measured height plus that room, which is what these cases pin down.
 */
class OverlayInsetsTest {

    @Test
    fun a_docked_bar_adds_nothing() {
        assertEquals(FlixDimen.overlayBreathing, FlixDimen.overlayBottom(0.dp))
    }

    @Test
    fun a_floating_bar_is_added_on_top_of_the_breathing_room() {
        assertEquals(96.dp + 80.dp, FlixDimen.overlayBottom(80.dp))
    }

    @Test
    fun the_padding_never_shrinks_below_the_breathing_room() {
        assertEquals(96.dp, FlixDimen.overlayBottom(0.dp))
        assertEquals(true, FlixDimen.overlayBottom(48.dp) > FlixDimen.overlayBreathing)
    }

    @Test
    fun a_three_button_bar_still_clears_the_last_row() {
        // 72dp bar plus a 48dp system nav bar is the worst case on a gesture-less device.
        assertEquals(96.dp + 120.dp, FlixDimen.overlayBottom(120.dp))
    }
}
