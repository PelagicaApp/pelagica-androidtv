package app.pelagica.androidtv.ui.player

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import app.pelagica.androidtv.PelagicaApplication
import app.pelagica.androidtv.ui.theme.PelagicaTheme
import java.util.UUID

class PlayerActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val itemId = intent.getStringExtra(EXTRA_ITEM_ID)?.let(UUID::fromString) ?: return finish()
        setContent {
            PelagicaTheme(isInDarkTheme = true) {
                PlayerScreen(
                    jellyfin = (application as PelagicaApplication).jellyfin,
                    itemId = itemId,
                    onExit = ::finish,
                )
            }
        }
    }

    companion object {
        private const val EXTRA_ITEM_ID = "item_id"

        fun intent(context: Context, itemId: UUID): Intent =
            Intent(context, PlayerActivity::class.java).putExtra(EXTRA_ITEM_ID, itemId.toString())
    }
}
