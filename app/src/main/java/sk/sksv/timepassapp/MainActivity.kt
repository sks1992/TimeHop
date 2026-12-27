package sk.sksv.timepassapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dagger.hilt.android.AndroidEntryPoint
import sk.sksv.timepassapp.core.designsystem.theme.TimeHopTheme
import sk.sksv.timepassapp.core.model.ThemePreference
import sk.sksv.timepassapp.ui.TimeHopApp
import sk.sksv.timepassapp.ui.TimeHopMainShell
import sk.sksv.timepassapp.ui.TimeHopSessionViewModel

/** Single-activity host for the TimeHop Jetpack Compose app. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    private val sessionViewModel: TimeHopSessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        sessionViewModel.onDeepLinkReceived(intent?.dataString)
        enableEdgeToEdge()
        setContent {
            val themePreference by sessionViewModel.themePreference.collectAsStateWithLifecycle()
            val isDarkTheme = when (themePreference) {
                ThemePreference.SYSTEM -> isSystemInDarkTheme()
                ThemePreference.LIGHT -> false
                ThemePreference.DARK -> true
            }

            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle,
                )
            }

            TimeHopTheme(themePreference = themePreference) {
                TimeHopApp(sessionViewModel = sessionViewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        sessionViewModel.onDeepLinkReceived(intent.dataString)
    }
}

@Preview(showBackground = true)
@Composable
fun TimeHopAppPreview() {
    TimeHopTheme {
        TimeHopMainShell()
    }
}
