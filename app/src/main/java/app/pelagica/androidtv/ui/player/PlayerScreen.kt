@file:androidx.annotation.OptIn(UnstableApi::class)

package app.pelagica.androidtv.ui.player

import android.content.Context
import android.net.Uri
import android.view.ViewGroup
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.Text
import app.pelagica.androidtv.data.ExternalSubtitle
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.PlaybackItem
import app.pelagica.androidtv.data.PlaybackState
import app.pelagica.androidtv.data.PlaybackStream
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.components.Spinner
import app.pelagica.androidtv.ui.theme.ErrorRed
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import java.util.UUID

private const val PROGRESS_REPORT_INTERVAL_MS = 10_000L

private sealed interface PlayerLoadState {
    data object Loading : PlayerLoadState
    data class Ready(val item: PlaybackItem, val stream: PlaybackStream) : PlayerLoadState
    data class Failed(val message: String) : PlayerLoadState
}

@Composable
internal fun PlayerScreen(jellyfin: JellyfinRepository, itemId: UUID, onExit: () -> Unit) {
    var state by remember { mutableStateOf<PlayerLoadState>(PlayerLoadState.Loading) }

    LaunchedEffect(itemId) {
        state = runCatching {
            coroutineScope {
                val item = async { jellyfin.playbackItem(itemId) }
                val stream = async { jellyfin.playbackStream(itemId) }
                PlayerLoadState.Ready(item.await(), stream.await())
            }
        }.getOrElse { PlayerLoadState.Failed(it.message ?: "Could not start playback") }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        when (val current = state) {
            PlayerLoadState.Loading -> {
                val focus = remember { FocusRequester() }
                Box(
                    Modifier
                        .fillMaxSize()
                        .focusRequester(focus)
                        .focusable(),
                    contentAlignment = Alignment.Center,
                ) {
                    Spinner(color = Color.White)
                }
                LaunchedEffect(Unit) { focus.requestFocus() }
            }
            is PlayerLoadState.Failed -> PlaybackError(current.message, onExit)
            is PlayerLoadState.Ready -> Playback(jellyfin, current.item, current.stream, onExit)
        }
    }
}

@Composable
private fun Playback(jellyfin: JellyfinRepository, item: PlaybackItem, stream: PlaybackStream, onExit: () -> Unit) {
    val context = LocalContext.current
    val player = remember(stream) { createPlayer(context, jellyfin.streamHeaders()) }
    var error by remember(stream) { mutableStateOf<String?>(null) }

    DisposableEffect(player) {
        player.setMediaItem(stream.toMediaItem(), item.resumePositionMs)
        player.playWhenReady = true
        player.prepare()

        fun state() = PlaybackState(positionMs = player.currentPosition, isPaused = !player.playWhenReady)
        var started = false
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY && !started) {
                    started = true
                    jellyfin.reportPlaybackStart(stream, state())
                }
                if (playbackState == Player.STATE_ENDED) onExit()
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (started) jellyfin.reportPlaybackProgress(stream, state())
            }

            override fun onPlayerError(e: PlaybackException) {
                error = "Playback failed: ${e.errorCodeName}"
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            if (started) {
                val position = if (player.playbackState == Player.STATE_ENDED) player.duration else player.currentPosition
                jellyfin.reportPlaybackStopped(stream, position)
            }
            player.release()
        }
    }

    LaunchedEffect(player) {
        while (true) {
            delay(PROGRESS_REPORT_INTERVAL_MS)
            if (player.isPlaying) {
                jellyfin.reportPlaybackProgress(stream, PlaybackState(player.currentPosition, isPaused = false))
            }
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, player) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) player.pause()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                useController = false
                keepScreenOn = true
                isFocusable = false
                descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                setShutterBackgroundColor(android.graphics.Color.BLACK)
                this.player = player
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize(),
    )

    val message = error
    if (message != null) {
        PlaybackError(message, onExit)
    } else {
        PlayerControls(player = player, title = item.title, subtitle = item.subtitle)
    }
}

@Composable
private fun PlaybackError(message: String, onExit: () -> Unit) {
    val focus = remember { FocusRequester() }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.8f)),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        Text(text = message, color = ErrorRed, fontSize = 16.sp)
        PelagicaButton(
            text = "Back",
            onClick = onExit,
            style = ButtonStyle.Secondary,
            modifier = Modifier.focusRequester(focus),
        )
    }
    LaunchedEffect(Unit) { focus.requestFocus() }
}

private fun createPlayer(context: Context, headers: Map<String, String>): ExoPlayer {
    val dataSource = DefaultHttpDataSource.Factory()
        .setDefaultRequestProperties(headers)
        .setAllowCrossProtocolRedirects(true)
    val renderers = DefaultRenderersFactory(context)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON)
        .setEnableDecoderFallback(true)
    return ExoPlayer.Builder(context, renderers)
        .setMediaSourceFactory(DefaultMediaSourceFactory(dataSource))
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build(),
            true,
        )
        .setHandleAudioBecomingNoisy(true)
        .setSeekBackIncrementMs(10_000)
        .setSeekForwardIncrementMs(30_000)
        .build()
}

private fun PlaybackStream.toMediaItem(): MediaItem =
    MediaItem.Builder()
        .setUri(url)
        .setMediaId(itemId.toString())
        .apply { if (isHls) setMimeType(MimeTypes.APPLICATION_M3U8) }
        .setSubtitleConfigurations(externalSubtitles.map { it.toConfiguration() })
        .build()

private fun ExternalSubtitle.toConfiguration(): MediaItem.SubtitleConfiguration =
    MediaItem.SubtitleConfiguration.Builder(Uri.parse(url))
        .setMimeType(
            when (codec?.lowercase()) {
                "ass", "ssa" -> MimeTypes.TEXT_SSA
                "vtt", "webvtt" -> MimeTypes.TEXT_VTT
                "ttml" -> MimeTypes.APPLICATION_TTML
                else -> MimeTypes.APPLICATION_SUBRIP
            },
        )
        .setLanguage(language)
        .setLabel(label)
        .setSelectionFlags(
            (if (isDefault) C.SELECTION_FLAG_DEFAULT else 0) or (if (isForced) C.SELECTION_FLAG_FORCED else 0),
        )
        .build()
