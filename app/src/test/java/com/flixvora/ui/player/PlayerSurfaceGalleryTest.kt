package com.flixvora.ui.player

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import com.flixvora.data.EpisodeItem
import com.flixvora.data.MediaCategory
import com.flixvora.data.MediaTitle
import com.flixvora.data.PlayerSession
import com.flixvora.data.SeasonItem
import com.flixvora.ui.components.FlixPlayerOverlay
import com.flixvora.ui.theme.FlixvoraTheme
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Renders the two player surfaces so the chrome can be eyeballed and diffed. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class PlayerSurfaceGalleryTest {

    @get:Rule
    val compose = createAndroidComposeRule<ComponentActivity>()

    private val session = PlayerSession(
        title = "Kalki 2898 AD",
        subtitle = "Hindi · 2024 · 3h 1m",
        backdropUrl = "",
        durationSeconds = 10_000,
        tmdbId = 1,
        audioTracks = emptyList(),
        streamUrl = "",
        subjectId = "1",
        season = 1,
        episode = 1,
    )

    private val title = MediaTitle(
        id = "1",
        tmdbId = 1,
        title = "Kalki 2898 AD",
        editorialTagline = "",
        category = MediaCategory.MOVIE,
        year = 2024,
        duration = "3h 1m",
        rating = "8.0",
        ageRating = "13+",
        quality = "1080p",
        genres = listOf("Sci-Fi"),
        ottProvider = "NF",
        synopsis = "",
        posterUrl = "",
        backdropUrl = "",
    )

    private fun seriesTitle() = title.copy(
        category = MediaCategory.ANIME,
        seasons = listOf(
            SeasonItem(
                seasonNumber = 1,
                label = "Season 1",
                episodes = listOf(
                    EpisodeItem(1, "One", "26m", "", 0),
                    EpisodeItem(2, "Two", "26m", "", 0),
                    EpisodeItem(3, "Three", "26m", "", 0),
                ),
            ),
        ),
    )

    private fun render(mode: PlayerMode, name: String, series: MediaTitle? = null) {
        compose.setContent {
            FlixvoraTheme {
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(Color(0xFF101014))
                        .then(if (mode == PlayerMode.STAGE) Modifier.statusBarsPadding() else Modifier),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    FlixPlayerOverlay(
                        session = session,
                        title = series ?: title,
                        mode = mode,
                        onClose = {},
                        onEnterPip = {},
                        onNotify = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/$name.png")
    }

    @Test
    fun stage() = render(PlayerMode.STAGE, "player-stage")

    /** A series in the stage: the episode pair sits under the progress line. */
    @Test
    fun stageSeries() = render(PlayerMode.STAGE, "player-stage-series", seriesTitle())

    /** A 2.39:1 picture inside the stage: the light lands on the page under the frame. */
    @Test
    fun ambient() {
        compose.setContent {
            FlixvoraTheme {
                Column(Modifier.fillMaxSize().background(Color(0xFF0E0E12))) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f),
                    ) {
                        com.flixvora.ui.player.ambient.VideoAmbientBackground(
                            frame = warmFrame(),
                            videoAspect = 2.39f,
                            modifier = Modifier.matchParentSize(),
                            bands = false,
                        )
                        Box(
                            Modifier
                                .align(Alignment.Center)
                                .fillMaxWidth()
                                .aspectRatio(2.39f)
                                .background(Color(0xFF1B2A38)),
                        )
                    }
                    com.flixvora.ui.player.ambient.AmbientSpill(
                        frame = warmFrame(),
                        height = 180.dp,
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/player-ambient.png")
    }

    /** The strip behind the clock: lit from the picture's top edge, out at the top of the screen. */
    @Test
    fun ambientTop() {
        compose.setContent {
            FlixvoraTheme {
                Column(Modifier.fillMaxSize().background(Color(0xFF0E0E12))) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(30.dp)
                            .background(Color.Black),
                    ) {
                        com.flixvora.ui.player.ambient.AmbientSpill(
                            frame = warmFrame(),
                            height = 30.dp,
                            fade = com.flixvora.ui.player.ambient.AmbientSpillFade.Up,
                            modifier = Modifier.matchParentSize(),
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .background(Color(0xFF1B2A38)),
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onRoot().captureRoboImage("build/screens/player-ambient-top.png")
    }

    private fun warmFrame(): ImageBitmap {
        val w = 32
        val h = 18
        val pixels = IntArray(w * h)
        for (y in 0 until h) {
            for (x in 0 until w) {
                val r = (0xC0 + x * 3).coerceAtMost(255)
                val g = (0x60 + y * 4).coerceAtMost(255)
                pixels[y * w + x] = (0xFF shl 24) or (r shl 16) or (g shl 8) or 0x40
            }
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888).asImageBitmap()
    }

    @Test
    fun fullscreen() = render(PlayerMode.FULLSCREEN, "player-fullscreen")

    /** A series in fullscreen: the episode pair sits under the timeline here too. */
    @Test
    fun fullscreenSeries() = render(PlayerMode.FULLSCREEN, "player-fullscreen-series", seriesTitle())
}
