package br.com.thiagojose.flamingo

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import br.com.thiagojose.flamingo.diary.Appearance
import br.com.thiagojose.flamingo.diary.DiaryViewModel
import br.com.thiagojose.flamingo.reminders.ReminderScheduler
import br.com.thiagojose.flamingo.ui.FlamingoApp
import br.com.thiagojose.flamingo.ui.FlamingoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

class MainActivity : ComponentActivity() {
    private val model by viewModels<DiaryViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= 33) setRecentsScreenshotEnabled(false)
        if (savedInstanceState == null) consume(intent)
        setContent {
            val state by model.state.collectAsStateWithLifecycle()
            val dark = when (state.profile.appearance) {
                Appearance.LIGHT -> false
                Appearance.DARK -> true
                Appearance.SYSTEM -> isSystemInDarkTheme()
            }
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            LaunchedEffect(model) {
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    while (isActive) {
                        model.refreshDate()
                        delay(30_000)
                    }
                }
            }
            FlamingoTheme(dark) { FlamingoApp(model, state) }
        }
    }

    override fun onResume() {
        super.onResume()
        model.activate()
    }

    override fun onStop() {
        model.deactivate()
        super.onStop()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        consume(intent)
    }

    private fun consume(intent: Intent) {
        if (intent.action == ReminderScheduler.ACTION_WEIGH_IN) {
            intent.action = null
            model.openFromReminder()
        }
    }
}
