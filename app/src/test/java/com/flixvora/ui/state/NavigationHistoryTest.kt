package com.flixvora.ui.state

import androidx.test.core.app.ApplicationProvider
import com.flixvora.core.AppOverlay
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.MainNavTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Back walks the trail one step at a time instead of dropping the user at the feed. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class NavigationHistoryTest {

    private fun viewModel() = FlixvoraViewModel(ApplicationProvider.getApplicationContext())

    private fun title(id: String) = MediaTitle(
        id = id,
        tmdbId = id.hashCode(),
        title = "Title $id",
        editorialTagline = "",
        category = MediaCategory.MOVIE,
        year = 2024,
        duration = "1h 40m",
        rating = "7.0",
        ageRating = "13+",
        quality = "1080p",
        genres = listOf("Horror"),
        ottProvider = "NF",
        synopsis = "",
        posterUrl = "",
        backdropUrl = "",
    )

    @Test
    fun `back from a recommendation returns to the title it was opened from`() {
        val vm = viewModel()
        vm.openDetail(title("a"))
        vm.openDetail(title("b"))

        assertTrue(vm.handleBack())
        assertEquals("a", vm.uiState.value.selectedDetail?.id)

        assertTrue(vm.handleBack())
        assertNull("the feed is the last step", vm.uiState.value.selectedDetail)
    }

    @Test
    fun `a deeper trail unwinds one title at a time`() {
        val vm = viewModel()
        vm.openDetail(title("a"))
        vm.openDetail(title("b"))
        vm.openDetail(title("c"))

        vm.handleBack()
        assertEquals("b", vm.uiState.value.selectedDetail?.id)
        vm.handleBack()
        assertEquals("a", vm.uiState.value.selectedDetail?.id)
        vm.handleBack()
        assertNull(vm.uiState.value.selectedDetail)
    }

    @Test
    fun `back returns to the tab the user came from`() {
        val vm = viewModel()
        vm.selectTab(MainNavTab.DOWNLOADS)
        vm.selectTab(MainNavTab.ME)

        assertTrue(vm.handleBack())
        assertEquals(MainNavTab.DOWNLOADS, vm.uiState.value.activeTab)

        assertTrue(vm.handleBack())
        assertEquals(MainNavTab.HOME, vm.uiState.value.activeTab)
    }

    @Test
    fun `back from a title opened in another tab lands on that tab, not home`() {
        val vm = viewModel()
        vm.selectTab(MainNavTab.DOWNLOADS)
        vm.openDetail(title("a"))

        vm.handleBack()
        assertNull(vm.uiState.value.selectedDetail)
        assertEquals(MainNavTab.DOWNLOADS, vm.uiState.value.activeTab)
    }

    @Test
    fun `back closes an overlay before it touches the tab`() {
        val vm = viewModel()
        vm.selectTab(MainNavTab.ME)
        vm.openOverlay(AppOverlay.SETTINGS)

        vm.handleBack()
        assertEquals(AppOverlay.NONE, vm.uiState.value.overlay)
        assertEquals(MainNavTab.ME, vm.uiState.value.activeTab)

        vm.handleBack()
        assertEquals(MainNavTab.HOME, vm.uiState.value.activeTab)
    }

    @Test
    fun `the root still hands back to the caller so the app can ask to exit`() {
        val vm = viewModel()
        assertTrue(!vm.handleBack())
    }
}
