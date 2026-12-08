package app.pelagica.androidtv.ui.login

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.Server
import app.pelagica.androidtv.data.Session

private sealed interface LoginStep {
    data object SelectServer : LoginStep
    data class LoginMethod(val server: Server) : LoginStep
    data class QuickConnect(val server: Server) : LoginStep
    data class Credentials(val server: Server) : LoginStep
}

@Composable
fun LoginFlow(
    jellyfin: JellyfinRepository,
    initialServer: Server?,
    onSignedIn: (Session) -> Unit,
) {
    var step by remember {
        mutableStateOf(if (initialServer == null) LoginStep.SelectServer else LoginStep.LoginMethod(initialServer))
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedContent(
            targetState = step,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "loginStep",
        ) { current ->
            when (current) {
                LoginStep.SelectServer -> ServerScreen(
                    jellyfin = jellyfin,
                    onConnected = { step = LoginStep.LoginMethod(it) },
                )
                is LoginStep.LoginMethod -> LoginMethodScreen(
                    server = current.server,
                    onQuickConnect = { step = LoginStep.QuickConnect(current.server) },
                    onPassword = { step = LoginStep.Credentials(current.server) },
                    onChangeServer = { step = LoginStep.SelectServer },
                )
                is LoginStep.QuickConnect -> QuickConnectScreen(
                    jellyfin = jellyfin,
                    server = current.server,
                    onSignedIn = onSignedIn,
                    onBack = { step = LoginStep.LoginMethod(current.server) },
                )
                is LoginStep.Credentials -> CredentialsScreen(
                    jellyfin = jellyfin,
                    server = current.server,
                    onSignedIn = onSignedIn,
                    onBack = { step = LoginStep.LoginMethod(current.server) },
                )
            }
        }
    }
}
