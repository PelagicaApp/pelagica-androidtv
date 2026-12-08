package app.pelagica.androidtv.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.Server
import app.pelagica.androidtv.data.Session
import app.pelagica.androidtv.ui.components.Spinner
import app.pelagica.androidtv.ui.login.LoginFlow
import app.pelagica.androidtv.ui.main.MainShell
import app.pelagica.androidtv.ui.theme.Background
import app.pelagica.androidtv.ui.theme.TextMuted
import kotlinx.coroutines.launch

private sealed interface AppState {
    data object Restoring : AppState
    data class SignedOut(val server: Server?) : AppState
    data class SignedIn(val session: Session) : AppState
}

@Composable
fun PelagicaApp(jellyfin: JellyfinRepository) {
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf<AppState>(AppState.Restoring) }

    LaunchedEffect(Unit) {
        val restored = jellyfin.restore()
        state = when {
            restored == null -> AppState.SignedOut(server = null)
            restored.second != null -> AppState.SignedIn(restored.second!!)
            else -> AppState.SignedOut(restored.first)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Background),
    ) {
        AnimatedContent(
            targetState = state,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "appState",
        ) { current ->
            when (current) {
                AppState.Restoring -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Spinner(color = TextMuted)
                }
                is AppState.SignedOut -> LoginFlow(
                    jellyfin = jellyfin,
                    initialServer = current.server,
                    onSignedIn = { state = AppState.SignedIn(it) },
                )
                is AppState.SignedIn -> MainShell(
                    jellyfin = jellyfin,
                    session = current.session,
                    onSignOut = {
                        scope.launch {
                            jellyfin.signOut()
                            state = AppState.SignedOut(current.session.server)
                        }
                    },
                )
            }
        }
    }
}
