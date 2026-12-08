package app.pelagica.androidtv.ui.main

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.Session
import app.pelagica.androidtv.ui.home.HomeScreen
import app.pelagica.androidtv.ui.library.LibrariesScreen
import app.pelagica.androidtv.ui.search.SearchScreen
import app.pelagica.androidtv.ui.settings.SettingsScreen

internal enum class MainTab(val label: String, @DrawableRes val icon: Int) {
    Home("Home", R.drawable.ic_home),
    Libraries("Libraries", R.drawable.ic_library),
    Search("Search", R.drawable.ic_search),
    Settings("Settings", R.drawable.ic_settings),
}

/** The signed-in app */
@Composable
fun MainShell(
    jellyfin: JellyfinRepository,
    session: Session,
    onSignOut: () -> Unit,
) {
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }
    var topBarFocused by remember { mutableStateOf(false) }
    val tabFocusRequesters = remember { MainTab.entries.associateWith { FocusRequester() } }

    LaunchedEffect(Unit) { tabFocusRequesters.getValue(tab).requestFocus() }

    // Back first returns to the navigation bar, then to Home, then leaves the app.
    BackHandler(enabled = !topBarFocused || tab != MainTab.Home) {
        if (!topBarFocused) {
            tabFocusRequesters.getValue(tab).requestFocus()
        } else {
            tab = MainTab.Home
            tabFocusRequesters.getValue(MainTab.Home).requestFocus()
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(
            selected = tab,
            onSelect = { tab = it },
            tabFocusRequesters = tabFocusRequesters,
            onFocusChanged = { topBarFocused = it },
        )
        Crossfade(
            targetState = tab,
            label = "mainTab",
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) { current ->
            Box(Modifier.fillMaxSize()) {
                when (current) {
                    MainTab.Home -> HomeScreen()
                    MainTab.Libraries -> LibrariesScreen(jellyfin = jellyfin)
                    MainTab.Search -> SearchScreen()
                    MainTab.Settings -> SettingsScreen(session = session, onSignOut = onSignOut)
                }
            }
        }
    }
}
