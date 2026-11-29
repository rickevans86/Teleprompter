package dev.telepromptor

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.*
import dagger.hilt.android.AndroidEntryPoint
import dev.telepromptor.connection.LiveSession
import dev.telepromptor.ui.client.ClientRoute
import dev.telepromptor.ui.home.HomeScreen
import dev.telepromptor.ui.host.HostRoute
import dev.telepromptor.ui.settings.SettingsScreen
import dev.telepromptor.ui.theme.TelepromptorTheme
import dev.telepromptor.ui.update.UpdateModel
import dev.telepromptor.update.UpdateState
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject lateinit var live: LiveSession

    private var sharedScript by mutableStateOf<Intent?>(null)

    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (live.handleVolumeKey(event)) return true
        return super.dispatchKeyEvent(event)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null && intent.action == Intent.ACTION_SEND) sharedScript = intent
        enableEdgeToEdge()
        setContent {
            TelepromptorTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    TeleprompterNavigation(sharedScript) { sharedScript = null }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.action == Intent.ACTION_SEND) sharedScript = intent
    }
}

@Composable
private fun TeleprompterNavigation(
    sharedScript: Intent?,
    consumeSharedScript: () -> Unit,
) {
    val nav = rememberNavController()
    // Created here, above the NavHost, so the home banner and the Settings button share one update state.
    val updates: UpdateModel = hiltViewModel()
    val updateState: UpdateState by updates.state.collectAsStateWithLifecycle()
    LaunchedEffect(sharedScript) {
        if (sharedScript != null && nav.currentDestination?.route != "host") {
            nav.navigate("host") { launchSingleTop = true }
        }
    }
    NavHost(navController = nav, startDestination = "home") {
        composable("home") {
            HomeScreen(
                host = { nav.navigate("host") },
                client = { nav.navigate("client") },
                settings = { nav.navigate("settings") },
                update = updateState,
                onUpdate = updates::tap,
                dismissUpdate = updates::dismiss,
            )
        }
        composable("settings") { SettingsScreen(back = { nav.popBackStack() }, update = updateState, onUpdate = updates::tap) }
        composable("host") {
            HostRoute(back = { nav.popBackStack() }, sharedScript = sharedScript, consumeSharedScript = consumeSharedScript)
        }
        composable("client") { ClientRoute(back = { nav.popBackStack() }) }
    }
}
