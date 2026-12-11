package app.pocketpdf

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.pocketpdf.core.ThemeMode
import app.pocketpdf.engine.pdf.ExternalPdfLaunch
import app.pocketpdf.engine.pdf.ExternalPdfSupport
import app.pocketpdf.ui.PocketPdfNav
import app.pocketpdf.ui.theme.PocketPdfTheme

class MainActivity : ComponentActivity() {

    private var pendingExternal by mutableStateOf<ExternalPdfLaunch?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Resolve the saved theme before the first frame so the bars and window are already right at
        // launch (SharedPreferences-backed, so this is a synchronous read, not a wait).
        val savedMode = (application as PocketPdfApp).container.settings.theme.value
        val systemDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        applySystemBars(
            when (savedMode) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            },
        )
        if (savedInstanceState == null) {
            handleIncomingIntent(intent)
        }
        setContent {
            val appSettings = (application as PocketPdfApp).container.settings
            val themeMode by appSettings.theme.collectAsState()
            val userReduceMotion by appSettings.reduceMotion.collectAsState()
            val systemAnimatorOff = runCatching {
                Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }.getOrDefault(false)
            val darkTheme = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            DisposableEffect(darkTheme) {
                applySystemBars(darkTheme)
                onDispose {}
            }
            PocketPdfTheme(
                darkTheme = darkTheme,
                reduceMotion = userReduceMotion || systemAnimatorOff,
            ) {
                PocketPdfNav(
                    externalLaunch = pendingExternal,
                    onExternalLaunchHandled = { token ->
                        if (pendingExternal?.token == token) {
                            pendingExternal = null
                        }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    /**
     * Edge-to-edge bars plus the window colour behind Compose. Keeping the window colour in step with
     * the in-app theme means overscroll, transitions and the first frame never flash the wrong
     * colour, e.g. a cream window under a forced-Dark app on a phone that is set to Light.
     */
    private fun applySystemBars(dark: Boolean) {
        val style = if (dark) {
            SystemBarStyle.dark(Color.TRANSPARENT)
        } else {
            SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        window.setBackgroundDrawable(ColorDrawable(if (dark) 0xFF000000.toInt() else 0xFFF5F3EE.toInt()))
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null || intent.action != Intent.ACTION_VIEW) return
        if ((intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return
        val uri = ExternalPdfSupport.extractViewUri(intent)
        val app = application as PocketPdfApp
        pendingExternal = if (uri != null) {
            app.container.externalPdfs.prepareFromIntent(this, uri, intent.flags)
        } else {
            app.container.externalPdfs.createErrorLaunch(
                title = "PDF Document",
                message = "No valid PDF location was provided by the opening app.",
            )
        }
    }
}
