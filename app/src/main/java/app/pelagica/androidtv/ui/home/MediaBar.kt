package app.pelagica.androidtv.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.HomeItem
import app.pelagica.androidtv.data.HomeSection
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.details.IconButton
import app.pelagica.androidtv.ui.theme.Background
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import coil3.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.Locale

private const val SlideDurationMs = 25_000
private const val BackdropZoom = 1.08f

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun MediaBar(
    section: HomeSection.MediaBar,
    items: List<HomeItem>,
    index: Int,
    onIndexChange: (Int) -> Unit,
    autoAdvance: Boolean,
    watchFocus: FocusRequester,
    onOpen: (HomeItem) -> Unit,
    onToggleFavorite: suspend (HomeItem, Boolean) -> Boolean,
    onToggleWatchlist: suspend (HomeItem, Boolean) -> Boolean,
    onFocusChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val item = items[index.coerceIn(items.indices)]
    val advance = { onIndexChange((index + 1) % items.size) }

    LaunchedEffect(item.id, autoAdvance) {
        if (!autoAdvance || items.size < 2) return@LaunchedEffect
        delay(SlideDurationMs.toLong())
        advance()
    }

    Column(modifier.padding(start = 48.dp, end = 48.dp, bottom = 8.dp), verticalArrangement = Arrangement.Bottom) {
        AnimatedContent(
            targetState = item,
            transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(300)) },
            contentKey = { it.id },
            label = "mediaBarInfo",
        ) { current ->
            ItemInfo(current)
        }
        Spacer(Modifier.height(16.dp))
        Buttons(
            section = section,
            item = item,
            showNext = items.size > 1,
            watchFocus = watchFocus,
            onOpen = { onOpen(item) },
            onNext = advance,
            onToggleFavorite = onToggleFavorite,
            onToggleWatchlist = onToggleWatchlist,
            modifier = Modifier
                .focusRestorer(watchFocus)
                .onFocusChanged { onFocusChanged(it.hasFocus) },
        )
    }
}

@Composable
internal fun MediaBarBackdrop(item: HomeItem, modifier: Modifier = Modifier) {
    Box(modifier.clipToBounds()) {
        Crossfade(targetState = item, animationSpec = tween(600), label = "mediaBarBackdrop") { current ->
            Backdrop(current)
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Background.copy(alpha = 0.85f),
                        0.7f to Color.Transparent,
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.3f to Color.Transparent,
                        0.75f to Background.copy(alpha = 0.6f),
                        1f to Background,
                    ),
                ),
        )
    }
}

@Composable
private fun Backdrop(item: HomeItem) {
    val scale = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        scale.animateTo(BackdropZoom, tween(SlideDurationMs, easing = LinearEasing))
    }
    if (item.backdropUrl != null) {
        AsyncImage(
            model = item.backdropUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
        )
    }
}

@Composable
private fun ItemInfo(item: HomeItem) {
    Column(Modifier.widthIn(max = 520.dp)) {
        Box(Modifier.height(72.dp), contentAlignment = Alignment.BottomStart) {
            Title(item)
        }
        Spacer(Modifier.height(12.dp))
        MetadataRow(item)
        Spacer(Modifier.height(6.dp))
        Text(
            text = item.genres.joinToString("  ·  "),
            color = TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.overview.orEmpty(),
            color = OnBackground,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.height(52.dp),
        )
    }
}

@Composable
private fun Title(item: HomeItem) {
    var logoFailed by remember(item.logoUrl) { mutableStateOf(false) }
    if (item.logoUrl != null && !logoFailed) {
        AsyncImage(
            model = item.logoUrl,
            contentDescription = item.name,
            contentScale = ContentScale.Fit,
            alignment = Alignment.BottomStart,
            onError = { logoFailed = true },
            modifier = Modifier
                .heightIn(max = 72.dp)
                .widthIn(max = 280.dp),
        )
    } else {
        Text(
            text = item.name,
            color = OnBackground,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            lineHeight = 34.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun MetadataRow(item: HomeItem) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item.productionYear?.let { MetaText(it.toString()) }
        item.communityRating?.let { rating ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_star),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(OnBackground),
                    modifier = Modifier.size(12.dp),
                )
                Spacer(Modifier.width(4.dp))
                MetaText(String.format(Locale.US, "%.1f", rating))
            }
        }
        val duration = if (item.type == BaseItemKind.SERIES) {
            val seasons = item.childCount ?: 1
            if (seasons == 1) "1 Season" else "$seasons Seasons"
        } else {
            item.runtimeTicks?.let(::formatDuration)
        }
        duration?.let { MetaText(it) }
        item.officialRating?.let { rating ->
            Box(
                Modifier
                    .border(1.dp, InputBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                    .padding(horizontal = 5.dp),
            ) {
                MetaText(rating)
            }
        }
    }
}

@Composable
private fun MetaText(text: String) {
    Text(text = text, color = OnBackground, fontSize = 13.sp)
}

@Composable
private fun Buttons(
    section: HomeSection.MediaBar,
    item: HomeItem,
    showNext: Boolean,
    watchFocus: FocusRequester,
    onOpen: () -> Unit,
    onNext: () -> Unit,
    onToggleFavorite: suspend (HomeItem, Boolean) -> Boolean,
    onToggleWatchlist: suspend (HomeItem, Boolean) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val scope = rememberCoroutineScope()
    var isFavorite by remember(item.id) { mutableStateOf(item.isFavorite) }
    var isOnWatchlist by remember(item.id) { mutableStateOf(item.isOnWatchlist) }

    Row(modifier) {
        IconButton(
            icon = R.drawable.ic_play,
            text = "Watch Now",
            style = ButtonStyle.Primary,
            onClick = onOpen,
            modifier = Modifier.focusRequester(watchFocus),
        )
        if (section.showWatchlistButton) {
            IconButton(
                icon = if (isOnWatchlist) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                text = if (isOnWatchlist) "Remove from Watchlist" else "Add to Watchlist",
                style = ButtonStyle.Secondary,
                onClick = {
                    val target = !isOnWatchlist
                    isOnWatchlist = target
                    scope.launch {
                        isOnWatchlist = runCatching { onToggleWatchlist(item, target) }.getOrDefault(!target)
                    }
                },
            )
        }
        if (section.showFavoriteButton) {
            IconButton(
                icon = if (isFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart,
                text = if (isFavorite) "Favorite" else "Add to Favorites",
                style = ButtonStyle.Secondary,
                onClick = {
                    val target = !isFavorite
                    isFavorite = target
                    scope.launch {
                        isFavorite = runCatching { onToggleFavorite(item, target) }.getOrDefault(!target)
                    }
                },
            )
        }
        if (showNext) {
            PelagicaButton(
                onClick = onNext,
                style = ButtonStyle.Secondary,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
            ) {
                Image(
                    painter = painterResource(R.drawable.ic_chevron_right),
                    contentDescription = "Next",
                    colorFilter = ColorFilter.tint(OnBackground),
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
