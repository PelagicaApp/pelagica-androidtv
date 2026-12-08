package app.pelagica.androidtv.ui.player

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.ui.components.Spinner
import app.pelagica.androidtv.ui.components.focusRing
import app.pelagica.androidtv.ui.theme.ButtonContainer
import app.pelagica.androidtv.ui.theme.ButtonContent
import app.pelagica.androidtv.ui.theme.NavItemActive
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import kotlinx.coroutines.delay
import java.util.Locale

private const val HIDE_DELAY_MS = 5_000L
private const val SEEK_STEP_MS = 10_000L

private enum class FocusTarget { Play, Seek }

private class TrackOption(val label: String, val selected: Boolean, val select: () -> Unit)

@Composable
internal fun PlayerControls(player: Player, title: String, subtitle: String?) {
    var isPlaying by remember { mutableStateOf(player.isPlaying) }
    var playWhenReady by remember { mutableStateOf(player.playWhenReady) }
    var buffering by remember { mutableStateOf(player.playbackState == Player.STATE_BUFFERING) }
    var tracks by remember { mutableStateOf(player.currentTracks) }
    var position by remember { mutableLongStateOf(player.currentPosition) }
    var buffered by remember { mutableLongStateOf(player.bufferedPosition) }
    var duration by remember { mutableLongStateOf(player.duration) }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                isPlaying = player.isPlaying
                playWhenReady = player.playWhenReady
                buffering = player.playbackState == Player.STATE_BUFFERING
                tracks = player.currentTracks
                position = player.currentPosition
                duration = player.duration
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    var visible by remember { mutableStateOf(true) }
    var focusTarget by remember { mutableStateOf(FocusTarget.Play) }
    var interactions by remember { mutableIntStateOf(0) }
    var panel by remember { mutableStateOf<Int?>(null) }
    var swallowKeyUp by remember { mutableStateOf<Key?>(null) }

    val rootFocus = remember { FocusRequester() }
    val playFocus = remember { FocusRequester() }
    val seekFocus = remember { FocusRequester() }

    LaunchedEffect(visible) {
        while (visible) {
            position = player.currentPosition
            buffered = player.bufferedPosition
            duration = player.duration
            delay(250)
        }
    }

    LaunchedEffect(visible, interactions, isPlaying, panel) {
        if (visible && isPlaying && panel == null) {
            delay(HIDE_DELAY_MS)
            visible = false
        }
    }

    LaunchedEffect(visible, panel) {
        if (panel != null) return@LaunchedEffect
        runCatching {
            when {
                !visible -> rootFocus.requestFocus()
                focusTarget == FocusTarget.Seek -> seekFocus.requestFocus()
                else -> playFocus.requestFocus()
            }
        }
    }

    fun back() {
        if (panel != null) panel = null else visible = false
    }

    // Newer Android versions also send the key to back callbacks; it was already handled below.
    BackHandler(enabled = visible) {
        if (swallowKeyUp != Key.Back) back()
    }

    fun show(target: FocusTarget) {
        focusTarget = target
        visible = true
        interactions++
    }

    fun seekBy(deltaMs: Long) {
        val target = (player.currentPosition + deltaMs).coerceIn(0, player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE)
        player.seekTo(target)
        position = target
    }

    fun handleKey(event: KeyEvent): Boolean {
        if (event.type == KeyEventType.KeyUp && event.key == swallowKeyUp) {
            swallowKeyUp = null
            return true
        }
        if (event.type != KeyEventType.KeyDown) return false
        interactions++

        // Compose would otherwise spend Back on moving focus out of the focused control.
        if (event.key == Key.Back && visible) {
            back()
            swallowKeyUp = Key.Back
            return true
        }

        val handled = when (event.key) {
            Key.MediaPlayPause -> { player.playWhenReady = !player.playWhenReady; show(FocusTarget.Play); true }
            Key.MediaPlay -> { player.play(); true }
            Key.MediaPause -> { player.pause(); show(FocusTarget.Play); true }
            Key.MediaFastForward -> { seekBy(30_000); show(FocusTarget.Seek); true }
            Key.MediaRewind -> { seekBy(-SEEK_STEP_MS); show(FocusTarget.Seek); true }
            else -> false
        }
        if (handled || visible) {
            if (handled) swallowKeyUp = event.key
            return handled
        }

        when (event.key) {
            Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                player.playWhenReady = !player.playWhenReady
                show(FocusTarget.Play)
            }
            Key.DirectionLeft -> { seekBy(-SEEK_STEP_MS); show(FocusTarget.Seek) }
            Key.DirectionRight -> { seekBy(SEEK_STEP_MS); show(FocusTarget.Seek) }
            Key.DirectionUp, Key.DirectionDown -> show(FocusTarget.Play)
            else -> return false
        }
        swallowKeyUp = event.key
        return true
    }

    Box(
        Modifier
            .fillMaxSize()
            .onPreviewKeyEvent(::handleKey)
            .focusRequester(rootFocus)
            .focusable(),
    ) {
        if (buffering) {
            Box(Modifier.align(Alignment.Center)) {
                Spinner(color = Color.White)
            }
        }

        AnimatedVisibility(visible = visible, enter = fadeIn(), exit = fadeOut()) {
            Box(Modifier.fillMaxSize()) {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.7f), Color.Transparent)))
                        .padding(start = 48.dp, end = 48.dp, top = 32.dp, bottom = 48.dp),
                ) {
                    Text(
                        text = title,
                        color = OnBackground,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    subtitle?.let { Text(text = it, color = TextMuted, fontSize = 13.sp, maxLines = 1) }
                }

                Column(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))))
                        .padding(start = 48.dp, end = 48.dp, top = 64.dp, bottom = 32.dp),
                ) {
                    SeekBar(
                        position = position,
                        buffered = buffered,
                        duration = duration,
                        onSeek = ::seekBy,
                        modifier = Modifier.focusRequester(seekFocus),
                    )
                    Spacer(Modifier.height(6.dp))
                    Row {
                        Text(text = formatTime(position), color = OnBackground, fontSize = 12.sp)
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = if (duration > 0) "-" + formatTime(duration - position) else "",
                            color = TextMuted,
                            fontSize = 12.sp,
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ControlButton(
                            icon = if (playWhenReady) R.drawable.ic_pause else R.drawable.ic_play,
                            label = null,
                            primary = true,
                            onClick = { player.playWhenReady = !player.playWhenReady },
                            modifier = Modifier.focusRequester(playFocus),
                        )
                        Spacer(Modifier.weight(1f))
                        if (trackCount(tracks, C.TRACK_TYPE_AUDIO) > 1) {
                            ControlButton(
                                icon = R.drawable.ic_audio,
                                label = "Audio",
                                onClick = { panel = C.TRACK_TYPE_AUDIO },
                            )
                        }
                        if (trackCount(tracks, C.TRACK_TYPE_TEXT) > 0) {
                            ControlButton(
                                icon = R.drawable.ic_captions,
                                label = "Subtitles",
                                onClick = { panel = C.TRACK_TYPE_TEXT },
                            )
                        }
                    }
                }

                panel?.let { type ->
                    TrackPanel(
                        title = if (type == C.TRACK_TYPE_AUDIO) "Audio" else "Subtitles",
                        options = trackOptions(player, tracks, type),
                        onDone = { panel = null },
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }
        }
    }
}

@Composable
private fun SeekBar(
    position: Long,
    buffered: Long,
    duration: Long,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val fraction = if (duration > 0) (position.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val bufferedFraction = if (duration > 0) (buffered.toFloat() / duration).coerceIn(0f, 1f) else 0f
    val height = if (focused) 6.dp else 4.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(16.dp)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionLeft -> { onSeek(-SEEK_STEP_MS); true }
                    Key.DirectionRight -> { onSeek(SEEK_STEP_MS); true }
                    else -> false
                }
            }
            .focusable(interactionSource = interactionSource),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(height)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.2f)),
        ) {
            Box(
                Modifier
                    .fillMaxWidth(bufferedFraction)
                    .fillMaxHeight()
                    .background(Color.White.copy(alpha = 0.3f)),
            )
            Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(Color.White),
            )
        }
        if (focused) {
            Row(Modifier.fillMaxWidth()) {
                Spacer(Modifier.fillMaxWidth(fraction))
                Box(
                    Modifier
                        .offset(x = (-7).dp)
                        .size(14.dp)
                        .clip(CircleShape)
                        .background(Color.White),
                )
            }
        }
    }
}

@Composable
private fun ControlButton(
    @DrawableRes icon: Int,
    label: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val highlighted = focused || primary
    val contentColor = if (highlighted) ButtonContent else OnBackground
    Row(
        modifier = modifier
            .focusRing(focused, radius = 22.dp)
            .clip(CircleShape)
            .background(if (highlighted) ButtonContainer else NavItemActive)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = if (label == null) 12.dp else 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Image(
            painter = painterResource(icon),
            contentDescription = label,
            colorFilter = ColorFilter.tint(contentColor),
            modifier = Modifier.size(16.dp),
        )
        label?.let { Text(text = it, color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
    }
}

@Composable
private fun TrackPanel(title: String, options: List<TrackOption>, onDone: () -> Unit, modifier: Modifier = Modifier) {
    val selectedFocus = remember { FocusRequester() }
    val selectedIndex = options.indexOfFirst { it.selected }.coerceAtLeast(0)
    Column(
        modifier = modifier
            .fillMaxHeight()
            .width(340.dp)
            .background(Color(0xF0151515))
            .padding(vertical = 32.dp, horizontal = 20.dp),
    ) {
        Text(
            text = title,
            color = OnBackground,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp, bottom = 12.dp),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            itemsIndexed(options) { index, option ->
                TrackRow(
                    option = option,
                    onClick = {
                        option.select()
                        onDone()
                    },
                    modifier = if (index == selectedIndex) Modifier.focusRequester(selectedFocus) else Modifier,
                )
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { selectedFocus.requestFocus() } }
}

@Composable
private fun TrackRow(option: TrackOption, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (focused) NavItemActive else Color.Transparent)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(if (option.selected) OnBackground else Color.Transparent),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = option.label,
            color = if (option.selected || focused) OnBackground else TextMuted,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private fun trackCount(tracks: Tracks, type: Int): Int =
    tracks.groups.filter { it.type == type }.sumOf { group -> (0 until group.length).count(group::isTrackSupported) }

private fun trackOptions(player: Player, tracks: Tracks, type: Int): List<TrackOption> {
    val options = mutableListOf<TrackOption>()
    val disabled = type in player.trackSelectionParameters.disabledTrackTypes
    if (type == C.TRACK_TYPE_TEXT) {
        options += TrackOption(
            label = "Off",
            selected = disabled || tracks.groups.none { it.type == type && it.isSelected },
            select = {
                player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                    .clearOverridesOfType(type)
                    .setTrackTypeDisabled(type, true)
                    .build()
            },
        )
    }
    tracks.groups.filter { it.type == type }.forEach { group ->
        for (index in 0 until group.length) {
            if (!group.isTrackSupported(index)) continue
            options += TrackOption(
                label = group.getTrackFormat(index).describe(options.size + 1),
                selected = !disabled && group.isTrackSelected(index),
                select = {
                    player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
                        .setTrackTypeDisabled(type, false)
                        .build()
                },
            )
        }
    }
    return options
}

private fun Format.describe(number: Int): String {
    val language = language
        ?.takeUnless { it == C.LANGUAGE_UNDETERMINED }
        ?.let { Locale.forLanguageTag(it).displayLanguage.takeIf(String::isNotBlank) }
    val name = listOfNotNull(language, label).distinct().joinToString(" · ").ifEmpty { "Track $number" }
    val codec = when (sampleMimeType) {
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "AC3"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_OPUS -> "Opus"
        else -> null
    }
    val channels = when (channelCount) {
        Format.NO_VALUE, 0 -> null
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$channelCount ch"
    }
    val forced = if (selectionFlags and C.SELECTION_FLAG_FORCED != 0) "Forced" else null
    return listOfNotNull(name, codec, channels, forced.takeUnless { label == it }).joinToString(" · ")
}

private fun formatTime(ms: Long): String {
    val totalSeconds = (ms.coerceAtLeast(0) / 1000)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%d:%02d", minutes, seconds)
    }
}
