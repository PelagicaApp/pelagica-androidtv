package app.pelagica.androidtv.ui.details

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.animation.core.animate
import androidx.compose.foundation.MutatePriority
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.ItemPageSettings
import app.pelagica.androidtv.data.Episode
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.LibraryItem
import app.pelagica.androidtv.data.MovieDetails
import app.pelagica.androidtv.data.Season
import app.pelagica.androidtv.ui.components.Artwork
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.ItemCard
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.components.PosterRatio
import app.pelagica.androidtv.ui.components.Spinner
import app.pelagica.androidtv.ui.main.TopBarInset
import app.pelagica.androidtv.ui.player.PlayerActivity
import app.pelagica.androidtv.ui.theme.Background
import app.pelagica.androidtv.ui.theme.ButtonContent
import app.pelagica.androidtv.ui.theme.ErrorRed
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import coil3.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import org.jellyfin.sdk.model.api.BaseItemKind
import java.util.UUID

private sealed interface DetailsState {
    data object Loading : DetailsState
    data class Loaded(val details: MovieDetails, val settings: ItemPageSettings) : DetailsState
    data class Failed(val message: String) : DetailsState
}

@Composable
internal fun MovieDetailsScreen(
    jellyfin: JellyfinRepository,
    itemId: UUID,
    onOpenItem: (UUID) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var attempt by remember { mutableIntStateOf(0) }
    var state by remember(itemId) { mutableStateOf<DetailsState>(DetailsState.Loading) }

    // Reload quietly after playback, so resume points and watched state are current.
    var playbackFinished by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val player = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        playbackFinished++
    }
    LaunchedEffect(playbackFinished) {
        val loaded = state as? DetailsState.Loaded ?: return@LaunchedEffect
        runCatching { jellyfin.movieDetails(itemId) }.onSuccess { state = loaded.copy(details = it) }
    }

    LaunchedEffect(itemId, attempt) {
        state = DetailsState.Loading
        state = runCatching {
            coroutineScope {
                val config = async { jellyfin.pelagicaConfig() }
                jellyfin.movieDetails(itemId) to config.await()
            }
        }.fold(
            onSuccess = { (details, config) -> DetailsState.Loaded(details, config.itemPage) },
            onFailure = { DetailsState.Failed(it.message ?: "Could not load details") },
        )
    }

    when (val current = state) {
        DetailsState.Loading -> {
            val focus = remember { FocusRequester() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .focusRequester(focus)
                    .focusable(),
                contentAlignment = Alignment.Center,
            ) {
                Spinner(color = TextMuted)
            }
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        is DetailsState.Failed -> {
            val focus = remember { FocusRequester() }
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                Text(text = current.message, color = ErrorRed, fontSize = 16.sp)
                PelagicaButton(
                    text = "Retry",
                    onClick = { attempt++ },
                    style = ButtonStyle.Secondary,
                    modifier = Modifier.focusRequester(focus),
                )
            }
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        is DetailsState.Loaded -> MovieDetailsContent(
            details = current.details,
            settings = current.settings,
            onToggleFavorite = { jellyfin.setFavorite(current.details.id, it) },
            onToggleWatchlist = { jellyfin.setOnWatchlist(current.details.id, it) },
            jellyfin = jellyfin,
            onOpenItem = onOpenItem,
            onPlay = { player.launch(PlayerActivity.intent(context, it)) },
            refreshKey = playbackFinished,
        )
    }
}

@Composable
private fun MovieDetailsContent(
    details: MovieDetails,
    settings: ItemPageSettings,
    onToggleFavorite: suspend (Boolean) -> Boolean,
    onToggleWatchlist: suspend (Boolean) -> Boolean,
    jellyfin: JellyfinRepository,
    onOpenItem: (UUID) -> Unit,
    onPlay: (UUID) -> Unit,
    refreshKey: Int,
) {
    val scope = rememberCoroutineScope()
    var isFavorite by remember(details.id) { mutableStateOf(details.isFavorite) }
    var isOnWatchlist by remember(details.id) { mutableStateOf(details.isOnWatchlist) }
    val isMovieOrSeries = details.type == BaseItemKind.MOVIE || details.type == BaseItemKind.SERIES
    val showWatchlist = isMovieOrSeries && settings.showWatchlistButton
    val showFavorite = (isMovieOrSeries || details.type == BaseItemKind.BOX_SET) &&
        settings.favoriteButtonTypes?.contains(details.type.serialName) != false
    val playFocus = remember { FocusRequester() }
    val scrollState = rememberScrollState()

    LaunchedEffect(details.id) { playFocus.requestFocus() }

    val isSeries = details.type == BaseItemKind.SERIES
    var nextEpisode by remember(details.id) { mutableStateOf<Episode?>(null) }
    var seasons by remember(details.id) { mutableStateOf<List<Season>>(emptyList()) }
    var selectedSeasonId by remember(details.id) { mutableStateOf<UUID?>(null) }
    var episodes by remember(details.id) { mutableStateOf<List<Episode>>(emptyList()) }
    LaunchedEffect(details.id, refreshKey) {
        if (!isSeries) return@LaunchedEffect
        val next = runCatching { jellyfin.nextEpisode(details.id) }.getOrNull()
        nextEpisode = next
        val loaded = runCatching { jellyfin.seasons(details.id) }.getOrDefault(emptyList())
        seasons = loaded
        selectedSeasonId = loaded.firstOrNull { next != null && it.number == next.seasonNumber }?.id
            ?: loaded.firstOrNull()?.id
    }
    LaunchedEffect(selectedSeasonId, refreshKey) {
        val season = selectedSeasonId ?: return@LaunchedEffect
        episodes = runCatching { jellyfin.episodes(details.id, season) }.getOrDefault(emptyList())
    }

    var similar by remember(details.id) { mutableStateOf<List<LibraryItem>>(emptyList()) }
    LaunchedEffect(details.id) {
        if (isMovieOrSeries) similar = runCatching { jellyfin.similarItems(details.id) }.getOrDefault(emptyList())
    }

    Box(Modifier.fillMaxSize()) {
        if (details.backdropUrl != null) {
            AsyncImage(
                model = details.backdropUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        0f to Background.copy(alpha = 0.95f),
                        0.6f to Background.copy(alpha = 0.8f),
                        1f to Background.copy(alpha = 0.6f),
                    ),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.6f to Color.Transparent, 1f to Background)),
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(top = TopBarInset)
                .fadeAtTop()
                .verticalScroll(scrollState)
                .padding(bottom = 40.dp),
        ) {
            Row(
                modifier = Modifier.padding(start = 42.dp, end = 48.dp, top = 40.dp),
            ) {
                Box(Modifier.width(212.dp)) {
                    Artwork(
                        imageUrl = details.posterUrl,
                        contentDescription = details.name,
                        aspectRatio = PosterRatio,
                        focused = false,
                    )
                }
                Spacer(Modifier.width(24.dp))
                Column(Modifier.padding(top = 8.dp)) {
                    Title(details)
                    Spacer(Modifier.height(14.dp))
                    MetaRow(settings.detailBadges.mapNotNull { details.badgeValue(it) })
                    if (details.genres.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = details.genres.joinToString("  ·  "),
                            color = TextMuted,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    details.overview?.let { overview ->
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = overview,
                            color = OnBackground,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 600.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.onFocusChanged {
                            if (it.hasFocus) scope.launch { scrollState.scrollToTopOverridingFocus() }
                        },
                    ) {
                        IconButton(
                            icon = R.drawable.ic_play,
                            text = playLabel(details, nextEpisode),
                            style = ButtonStyle.Primary,
                            onClick = {
                                when (details.type) {
                                    BaseItemKind.SERIES -> nextEpisode?.let { onPlay(it.id) }
                                    BaseItemKind.BOX_SET -> Unit
                                    else -> onPlay(details.id)
                                }
                            },
                            modifier = Modifier.focusRequester(playFocus),
                        )
                        if (details.hasTrailer) {
                            IconButton(
                                icon = R.drawable.ic_film,
                                text = "Trailer",
                                style = ButtonStyle.Secondary,
                                onClick = { /* TODO: play trailer */ },
                            )
                        }
                        if (showWatchlist) {
                            IconButton(
                                icon = if (isOnWatchlist) R.drawable.ic_bookmark_filled else R.drawable.ic_bookmark,
                                text = if (isOnWatchlist) "Remove from Watchlist" else "Add to Watchlist",
                                style = ButtonStyle.Secondary,
                                onClick = {
                                    val target = !isOnWatchlist
                                    isOnWatchlist = target
                                    scope.launch {
                                        isOnWatchlist = runCatching { onToggleWatchlist(target) }.getOrDefault(!target)
                                    }
                                },
                            )
                        }
                        if (showFavorite) {
                            IconButton(
                                icon = if (isFavorite) R.drawable.ic_heart_filled else R.drawable.ic_heart,
                                text = if (isFavorite) "Favorite" else "Add to Favorites",
                                style = ButtonStyle.Secondary,
                                onClick = {
                                    val target = !isFavorite
                                    isFavorite = target
                                    scope.launch {
                                        isFavorite = runCatching { onToggleFavorite(target) }.getOrDefault(!target)
                                    }
                                },
                            )
                        }
                    }
                }
            }
            if (isSeries && episodes.isNotEmpty()) {
                EpisodesSection(
                    seasons = seasons,
                    selectedSeasonId = selectedSeasonId,
                    onSelectSeason = { selectedSeasonId = it },
                    episodes = episodes,
                    onPlayEpisode = { onPlay(it.id) },
                )
            }
            if (similar.isNotEmpty()) {
                SimilarRow(items = similar, onOpenItem = onOpenItem)
            }
        }
    }
}

@Composable
private fun Title(details: MovieDetails) {
    var logoFailed by remember(details.logoUrl) { mutableStateOf(false) }
    if (details.logoUrl != null && !logoFailed) {
        AsyncImage(
            model = details.logoUrl,
            contentDescription = details.name,
            contentScale = ContentScale.Fit,
            alignment = Alignment.CenterStart,
            onError = { logoFailed = true },
            modifier = Modifier
                .heightIn(max = 64.dp)
                .widthIn(max = 300.dp),
        )
    } else {
        Text(
            text = details.name,
            color = OnBackground,
            fontSize = 30.sp,
            fontWeight = FontWeight.SemiBold,
            lineHeight = 34.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 640.dp),
        )
    }
}

@Composable
private fun MetaRow(badges: List<BadgeValue>) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        badges.forEach { badge ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (badge.outlined) {
                    Modifier
                        .border(1.dp, InputBorder.copy(alpha = 0.5f), RoundedCornerShape(4.dp))
                        .padding(horizontal = 5.dp)
                } else {
                    Modifier
                },
            ) {
                badge.icon?.let { icon ->
                    Image(
                        painter = painterResource(icon),
                        contentDescription = null,
                        colorFilter = ColorFilter.tint(OnBackground),
                        modifier = Modifier.size(12.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                }
                MetaText(badge.text)
            }
        }
    }
}

@Composable
private fun MetaText(text: String) {
    Text(text = text, color = OnBackground, fontSize = 13.sp)
}

@Composable
internal fun IconButton(
    @DrawableRes icon: Int,
    text: String,
    style: ButtonStyle,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor = if (style == ButtonStyle.Primary) ButtonContent else OnBackground
    PelagicaButton(
        onClick = onClick,
        modifier = modifier,
        style = style,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Image(
                painter = painterResource(icon),
                contentDescription = null,
                colorFilter = ColorFilter.tint(contentColor),
                modifier = Modifier.size(14.dp),
            )
            Text(text = text, color = contentColor, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
private fun SimilarRow(items: List<LibraryItem>, onOpenItem: (UUID) -> Unit) {
    val firstFocus = remember { FocusRequester() }
    Column(Modifier.padding(top = 28.dp)) {
        SectionTitle("More Like This")
        LazyRow(
            modifier = Modifier.focusRestorer(firstFocus),
            contentPadding = PaddingValues(horizontal = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                ItemCard(
                    item = item,
                    onClick = { onOpenItem(item.id) },
                    modifier = Modifier
                        .width(132.dp)
                        .then(if (index == 0) Modifier.focusRequester(firstFocus) else Modifier),
                )
            }
        }
    }
}

internal fun Modifier.fadeAtTop(): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        drawRect(
            brush = Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black, endY = 32.dp.toPx()),
            blendMode = BlendMode.DstIn,
        )
    }

// Focus brings only the focused button into view; scroll at a higher priority so the whole hero shows.
private suspend fun ScrollState.scrollToTopOverridingFocus() {
    scroll(MutatePriority.PreventUserInput) {
        var previous = value.toFloat()
        animate(previous, 0f) { current, _ ->
            scrollBy(current - previous)
            previous = current
        }
    }
}

private fun playLabel(details: MovieDetails, nextEpisode: Episode?): String = when {
    details.type == BaseItemKind.SERIES && nextEpisode != null ->
        "Play S${nextEpisode.seasonNumber ?: 1} E${nextEpisode.episodeNumber ?: 1}"
    details.resumeMinutes != null -> "Resume"
    else -> "Play"
}
