package app.pelagica.androidtv.data

import org.jellyfin.sdk.model.api.PlayMethod
import java.util.UUID

data class PlaybackItem(
    val id: UUID,
    val title: String,
    /** E.g. "Series · S1 E2" for episodes. */
    val subtitle: String?,
    val resumePositionMs: Long,
)

data class PlaybackStream(
    val itemId: UUID,
    val url: String,
    val isHls: Boolean,
    val playMethod: PlayMethod,
    val mediaSourceId: String?,
    val playSessionId: String?,
    val externalSubtitles: List<ExternalSubtitle>,
)

data class ExternalSubtitle(
    val url: String,
    val codec: String?,
    val language: String?,
    val label: String?,
    val isDefault: Boolean,
    val isForced: Boolean,
)

data class PlaybackState(
    val positionMs: Long,
    val isPaused: Boolean,
)
