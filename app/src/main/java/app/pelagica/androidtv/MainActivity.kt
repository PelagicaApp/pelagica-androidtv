package app.pelagica.androidtv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.pelagica.androidtv.ui.PelagicaApp
import app.pelagica.androidtv.ui.theme.PelagicaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        setTheme(R.style.Theme_Pelagica)
        super.onCreate(savedInstanceState)
        setContent {
            PelagicaTheme(isInDarkTheme = true) {
                PelagicaApp(jellyfin = (application as PelagicaApplication).jellyfin)
            }
        }
    }
}
