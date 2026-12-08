package app.pelagica.androidtv.ui.settings

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.Session
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.main.PlaceholderScreen

@Composable
internal fun SettingsScreen(session: Session, onSignOut: () -> Unit) {
    PlaceholderScreen(
        icon = R.drawable.ic_settings,
        title = "Settings",
        message = "Signed in as ${session.username} on ${session.server.name}",
    ) {
        Spacer(Modifier.height(28.dp))
        PelagicaButton(text = "Sign Out", onClick = onSignOut, style = ButtonStyle.Secondary)
    }
}
