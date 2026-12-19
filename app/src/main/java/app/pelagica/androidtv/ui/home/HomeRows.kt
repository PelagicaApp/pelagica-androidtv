package app.pelagica.androidtv.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import app.pelagica.androidtv.data.Genre
import app.pelagica.androidtv.data.Studio
import app.pelagica.androidtv.data.Recommendation
import app.pelagica.androidtv.R
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import androidx.compose.foundation.Image
import kotlin.math.roundToInt
import app.pelagica.androidtv.ui.components.CornerRadius
import app.pelagica.androidtv.ui.components.focusRing
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.SurfaceMuted
import app.pelagica.androidtv.ui.theme.TextMuted
import coil3.compose.AsyncImage
import app.pelagica.androidtv.ui.components.Artwork
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.data.HomeItem
import app.pelagica.androidtv.data.HomeSection
import app.pelagica.androidtv.data.ProgressRowKind
import app.pelagica.androidtv.ui.components.ArtworkSkeleton
import app.pelagica.androidtv.ui.components.LandscapeRatio
import app.pelagica.androidtv.ui.components.MediaCard
import app.pelagica.androidtv.ui.components.PosterRatio
import app.pelagica.androidtv.ui.theme.OnBackground
import java.util.UUID

internal val PosterCardWidth = 132.dp
internal val LandscapeCardWidth = 220.dp

internal val RowTitleHeight = 32.dp

internal val HomeSection.isLandscape: Boolean
    get() = this is HomeSection.Progress || this is HomeSection.Libraries || this is HomeSection.Genres || this is HomeSection.Studios || (this is HomeSection.Items && useThumbImage)

/** A titled, horizontally scrolling row; [items] is null while loading. */
@Composable
internal fun <T> HomeRow(
    section: HomeSection,
    items: List<T>?,
    key: (T) -> UUID,
    rowState: LazyListState,
    focusItemId: UUID?,
    onItemFocused: () -> Unit,
    scrollToStart: Boolean,
    onScrolledToStart: () -> Unit,
    card: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    val title = section.rowTitle
    val landscape = section.isLandscape
    val cardWidth = if (landscape) LandscapeCardWidth else PosterCardWidth
    val returnFocus = remember { FocusRequester() }

    if (scrollToStart) {
        LaunchedEffect(Unit) {
            withFrameNanos {}
            rowState.scrollToItem(0)
            onScrolledToStart()
        }
    }

    Column(Modifier.padding(top = 8.dp)) {
        if (title != null) {
            Text(
                text = title,
                color = OnBackground,
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(start = 48.dp, bottom = 6.dp),
            )
        }
        if (items == null) {
            LazyRow(
                userScrollEnabled = false,
                contentPadding = PaddingValues(horizontal = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items(8) {
                    Box(Modifier.width(cardWidth)) {
                        ArtworkSkeleton(if (landscape) LandscapeRatio else PosterRatio)
                    }
                }
            }
            return@Column
        }
        LazyRow(
            state = rowState,
            contentPadding = PaddingValues(horizontal = 42.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items, key = key) { item ->
                val isReturnTarget = key(item) == focusItemId
                card(
                    item,
                    Modifier
                        .width(cardWidth)
                        .then(if (isReturnTarget) Modifier.focusRequester(returnFocus) else Modifier),
                )
                if (isReturnTarget) {
                    LaunchedEffect(Unit) {
                        returnFocus.requestFocus()
                        onItemFocused()
                    }
                }
            }
        }
    }
}

@Composable
internal fun GenreCard(genre: Genre, onClick: () -> Unit, modifier: Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val tint = remember(genre.id) { genre.tint() }
    Artwork(
        imageUrl = genre.imageUrl,
        contentDescription = genre.name,
        aspectRatio = LandscapeRatio,
        focused = focused,
        colorFilter = Grayscale,
        modifier = modifier.clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.4f), Color.Black.copy(alpha = 0.8f))))
                .background(tint.copy(alpha = 0.35f)),
        )
        Text(
            text = genre.name,
            color = if (focused) Color.White else Color.White.copy(alpha = 0.8f),
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(12.dp),
        )
    }
}

@Composable
internal fun StudioCard(studio: Studio, onClick: () -> Unit, modifier: Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var logoFailed by remember(studio.logoUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(CornerRadius)
    Box(
        modifier = modifier
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .focusRing(focused)
            .fillMaxWidth()
            .aspectRatio(LandscapeRatio)
            .clip(shape)
            .background(SurfaceMuted)
            .border(1.dp, InputBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (studio.logoUrl != null && !logoFailed) {
            AsyncImage(
                model = studio.logoUrl,
                contentDescription = studio.name,
                contentScale = ContentScale.Fit,
                onError = { logoFailed = true },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(28.dp),
            )
        } else {
            Text(
                text = studio.name,
                color = if (focused) OnBackground else TextMuted,
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

private val Grayscale = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })

private fun Genre.tint(): Color {
    var hash = -0x340d631b7bdddcdbL
    for (byte in id.toString().toByteArray()) {
        hash = (hash xor (byte.toLong() and 0xff)) * 0x100000001b3L
    }
    val hue = java.lang.Long.remainderUnsigned(hash, 360).toFloat()
    val saturation = 0.35f + java.lang.Long.remainderUnsigned(hash ushr 16, 10) / 100f
    val lightness = 0.42f + java.lang.Long.remainderUnsigned(hash ushr 32, 8) / 100f
    return Color.hsl(hue, saturation, lightness)
}

@Composable
internal fun RecommendationCard(
    section: HomeSection.Recommended,
    recommendation: Recommendation,
    onClick: () -> Unit,
    modifier: Modifier,
) {
    val item = recommendation.item
    MediaCard(
        title = item.name,
        subtitle = item.productionYear?.toString().orEmpty(),
        imageUrl = item.posterUrl,
        onClick = onClick,
        modifier = modifier,
    ) {
        if (section.showSimilarity) {
            SimilarityBadge(recommendation.similarity, Modifier.align(Alignment.TopStart).padding(8.dp))
        }
    }
}

@Composable
private fun SimilarityBadge(similarity: Double, modifier: Modifier = Modifier) {
    val color = when {
        similarity >= 0.6 -> Color(0xFF4ADE80)
        similarity >= 0.3 -> Color(0xFFFACC15)
        else -> Color(0xFFF87171)
    }
    Row(
        modifier = modifier
            .background(Color.Black.copy(alpha = 0.7f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Image(
            painter = painterResource(R.drawable.ic_trending_up),
            contentDescription = null,
            colorFilter = ColorFilter.tint(color),
            modifier = Modifier.size(14.dp),
        )
        Text(text = "${(similarity * 100).roundToInt()}%", color = color, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun ItemsCard(section: HomeSection.Items, item: HomeItem, onClick: () -> Unit, modifier: Modifier) {
    MediaCard(
        title = item.name,
        subtitle = item.detailFieldsText(section.detailFields),
        imageUrl = if (section.useThumbImage) item.landscapeUrl else item.posterUrl,
        aspectRatio = if (section.useThumbImage) LandscapeRatio else PosterRatio,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
internal fun ProgressCard(section: HomeSection.Progress, item: HomeItem, onClick: () -> Unit, modifier: Modifier) {
    val imageUrl = (if (section.useSeriesImage) item.seriesLandscapeUrl else null) ?: item.landscapeUrl
    MediaCard(
        title = item.titleLineText(section.titleLine),
        subtitle = item.detailLineText(section.detailLines),
        imageUrl = imageUrl,
        aspectRatio = LandscapeRatio,
        onClick = onClick,
        modifier = modifier,
    ) {
        item.progress?.let { progress ->
            ProgressBar(progress, Modifier.align(Alignment.BottomStart))
        }
    }
}

@Composable
private fun ProgressBar(progress: Float, modifier: Modifier = Modifier, height: Dp = 4.dp) {
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .background(Color.Black.copy(alpha = 0.4f)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(progress)
                .background(Color.White),
        )
    }
}

private val HomeSection.rowTitle: String?
    get() = when (this) {
        is HomeSection.Progress -> title ?: when (kind) {
            ProgressRowKind.ContinueWatching -> "Continue Watching"
            ProgressRowKind.NextUp -> "Next Up"
            ProgressRowKind.Resume -> "Resume"
        }
        is HomeSection.Items -> title
        is HomeSection.Libraries -> title ?: "Libraries"
        is HomeSection.RecentlyAdded -> title
        is HomeSection.Genres -> title ?: "Genres"
        is HomeSection.Recommended -> title ?: "Recommended for You"
        is HomeSection.Studios -> title ?: "Studios"
        is HomeSection.MediaBar -> null
    }
