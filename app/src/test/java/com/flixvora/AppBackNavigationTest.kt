package com.flixvora

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.ui.state.FlixvoraViewModel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** System back must pop one layer at a time and leave the app running. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class AppBackNavigationTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private fun title(id: String = "1") = MediaTitle(
        id = id,
        tmdbId = id.toIntOrNull() ?: 1,
        title = "Test $id",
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
    fun `back from a title returns to the feed and keeps the app open`() {
        val viewModel = FlixvoraViewModel(ApplicationProvider.getApplicationContext())
        compose.setContent { FlixvoraApp(viewModel = viewModel) }
        // A published release newer than this build would raise the full-screen update gate,
        // which owns the back press on purpose. Send it away so the test measures navigation.
        compose.runOnIdle {
            val update = viewModel.uiState.value.update
            if (update.isUpdateAvailable) update.latestVersion?.let(viewModel::skipUpdate)
        }
        compose.waitForIdle()

        compose.runOnIdle { viewModel.openDetail(title()) }
        compose.waitForIdle()
        assertNotNull(viewModel.uiState.value.selectedDetail)

        compose.runOnIdle { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()

        assertNull("the title should have popped", viewModel.uiState.value.selectedDetail)
        assertFalse("the app must not finish", compose.activity.isFinishing)
    }
}
