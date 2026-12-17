package com.sky22333.frpandroid

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalView
import com.sky22333.frpandroid.runtime.FrpForegroundService
import com.sky22333.frpandroid.ui.FrpAndroidTheme
import com.sky22333.frpandroid.ui.FrpApp
import com.sky22333.frpandroid.ui.findActivity
import io.github.suqi8.coui.kmp.theme.COUITheme

class MainActivity : ComponentActivity() {
    private var startDestination by mutableStateOf<String?>(null)

    override fun attachBaseContext(newBase: Context) {
        val languageMode = LocaleController.readLanguageMode(newBase)
        super.attachBaseContext(LocaleController.wrap(newBase, languageMode))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startDestination = intent?.getStringExtra(FrpForegroundService.EXTRA_START_DESTINATION)
        setContent {
            FrpAndroidTheme {
                ApplySystemBars()
                FrpApp(
                    startDestination = startDestination,
                    onDestinationConsumed = { startDestination = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        startDestination = intent.getStringExtra(FrpForegroundService.EXTRA_START_DESTINATION)
    }
}

/** Transparent system bars; the navigation bar tint setter is still required for three-button navigation on OEMs. */
@Suppress("DEPRECATION")
@Composable
private fun ApplySystemBars() {
    val view = LocalView.current
    if (view.isInEditMode) return
    val activity = view.context.findActivity() ?: return
    val darkMode = COUITheme.colorScheme.isDark
    DisposableEffect(activity, darkMode) {
        activity.enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(TRANSPARENT_BAR, TRANSPARENT_BAR) { darkMode },
            navigationBarStyle = SystemBarStyle.auto(TRANSPARENT_BAR, TRANSPARENT_BAR) { darkMode },
        )
        activity.window.apply {
            navigationBarColor = TRANSPARENT_BAR
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                isNavigationBarContrastEnforced = false
            }
        }
        onDispose {}
    }
}

private const val TRANSPARENT_BAR = 0
