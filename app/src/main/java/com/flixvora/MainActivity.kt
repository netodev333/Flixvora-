package com.flixvora

import com.flixvora.core.DeepLinkParser
import android.app.PictureInPictureParams
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

class MainActivity : AppCompatActivity() {

    private var deepLinkTitleId by mutableStateOf<String?>(null)
    private var deepLinkRoute by mutableStateOf<String?>(null)

    /**
     * Bumped for every intent. A repeat tap on the same widget row set the same
     * id again, Compose saw no state change and the app stayed where it was.
     */
    private var deepLinkSeq by mutableStateOf(0)

    /** The PiP window shows the picture only; the overlay hides every control while this is true. */
    private var inPip by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Notification permission for download progress on Android 13+
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 9101)
        }

        // The catalogue proxy belongs to the Application (see FlixvoraApplication):
        // owning it here meant every rotation cancelled in-flight requests and
        // minted a new LAN token.
        com.flixvora.cast.CastController.attach(this)

        // Resume pending downloads
        try {
            com.flixvora.download.DownloadService.resumePendingIfAny(applicationContext)
        } catch (_: Throwable) {}

        enableEdgeToEdge()
        applySystemBars()
        deepLinkTitleId = extractTitleId(intent?.data)
        deepLinkRoute = extractRoute(intent?.data)
        deepLinkSeq = 1

        setContent {
            FlixvoraApp(
                deepLinkTitleId = deepLinkTitleId,
                deepLinkRoute = deepLinkRoute,
                deepLinkSeq = deepLinkSeq,
                onEnterPictureInPicture = { enterPip() },
                isInPictureInPicture = inPip,
            )
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: android.content.res.Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        extractTitleId(intent.data)?.let { deepLinkTitleId = it }
        extractRoute(intent.data)?.let { deepLinkRoute = it }
        deepLinkSeq++
    }

    /** Widget and shortcut entry points: flixvora://shorts, flixvora://browse?tab=4&label=Music … */
    private fun extractRoute(uri: Uri?): String? =
        DeepLinkParser.route(uri?.scheme, uri?.host) { key -> uri?.getQueryParameter(key) }

    private fun extractTitleId(uri: Uri?): String? =
        DeepLinkParser.titleId(uri?.host, uri?.pathSegments.orEmpty()) { key ->
            uri?.getQueryParameter(key)
        }

    private fun enterPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)
        ) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {}
        }
    }

    private fun applySystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            // The bars stay visible for good: the app fills the display edge to edge, and a swipe
            // must not leave the status bar hidden behind a full-screen picture.
            show(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applySystemBars()
    }

    override fun onResume() {
        super.onResume()
        applySystemBars()
    }

}
