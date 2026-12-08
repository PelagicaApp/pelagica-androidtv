package app.pelagica.androidtv.ui.details

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.Episode
import app.pelagica.androidtv.data.Season
import app.pelagica.androidtv.ui.components.Artwork
import app.pelagica.androidtv.ui.components.LandscapeRatio
import app.pelagica.androidtv.ui.components.focusRing
import app.pelagica.androidtv.ui.theme.ButtonContainer
import app.pelagica.androidtv.ui.theme.ButtonContent
import app.pelagica.androidtv.ui.theme.NavItemActive
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale
import java.util.UUID

private const val TicksPerMinute = 600_000_000L

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun EpisodesSection(
    seasons: List<Season>,
    selectedSeasonId: UUID?,
    onSelectSeason: (UUID) -> Unit,
    episodes: List<Episode>,
    onPlayEpisode: (Episode) -> Unit,
) {
    Column(Modifier.padding(top = 28.dp)) {
        SectionTitle("Episodes")

        if (seasons.size > 1) {
            val selectedFocus = remember { FocusRequester() }
            LazyRow(
                modifier = Modifier
                    .padding(bottom = 6.dp)
                    .focusRestorer(selectedFocus),
                contentPadding = PaddingValues(horizontal = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                itemsIndexed(seasons, key = { _, season -> season.id }) { _, season ->
                    val selected = season.id == selectedSeasonId
                    SeasonPill(
                        name = season.name,
                        selected = selected,
                        onClick = { onSelectSeason(season.id) },
                        modifier = if (selected) Modifier.focusRequester(selectedFocus) else Modifier,
                    )
                }
            }
        }

        // A new list per season, so switching seasons starts at the first episode.
        key(selectedSeasonId) {
            val firstFocus = remember { FocusRequester() }
            LazyRow(
                state = rememberLazyListState(),
                modifier = Modifier.focusRestorer(firstFocus),
                contentPadding = PaddingValues(horizontal = 42.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                itemsIndexed(episodes, key = { _, episode -> episode.id }) { index, episode ->
                    EpisodeCard(
                        episode = episode,
                        onClick = { onPlayEpisode(episode) },
                        modifier = if (index == 0) Modifier.focusRequester(firstFocus) else Modifier,
                    )
                }
            }
        }
    }
}

@Composable
internal fun SectionTitle(text: String) {
    Text(
        text = text,
        color = OnBackground,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(start = 48.dp, bottom = 6.dp),
    )
}

@Composable
private fun SeasonPill(name: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Box(
        modifier = modifier
            .focusRing(focused, radius = 16.dp)
            .clip(CircleShape)
            .background(if (selected) ButtonContainer else NavItemActive)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 7.dp),
    ) {
        Text(
            text = name,
            color = if (selected) ButtonContent else OnBackground,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun EpisodeCard(episode: Episode, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = modifier
            .width(222.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Artwork(
            imageUrl = episode.imageUrl,
            contentDescription = episode.name,
            aspectRatio = LandscapeRatio,
            focused = focused,
        ) {
            episode.runtimeTicks?.let { ticks ->
                Text(
                    text = "${ticks / TicksPerMinute}m",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.7f))
                        .padding(horizontal = 6.dp, vertical = 1.dp),
                )
            }
            episode.progress()?.let { progress ->
                Box(
                    Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(Color.Black.copy(alpha = 0.4f)),
                ) {
                    Box(
                        Modifier
                            .fillMaxWidth(progress)
                            .height(3.dp)
                            .background(Color.White),
                    )
                }
            }
        }
        Column(Modifier.padding(horizontal = 6.dp)) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = (episode.episodeNumber?.let { "$it. " } ?: "") + episode.name,
                color = OnBackground,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            episode.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                Spacer(Modifier.height(2.dp))
                Text(
                    text = overview,
                    color = TextMuted,
                    fontSize = 11.sp,
                    lineHeight = 15.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            EpisodeMeta(episode)
        }
    }
}

@Composable
private fun EpisodeMeta(episode: Episode) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (episode.seasonNumber != null && episode.episodeNumber != null) {
            MetaLabel("S${episode.seasonNumber} E${episode.episodeNumber}")
        }
        episode.communityRating?.let { rating ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.ic_star),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(TextMuted),
                    modifier = Modifier.size(10.dp),
                )
                Spacer(Modifier.width(3.dp))
                MetaLabel(String.format(Locale.US, "%.1f", rating))
            }
        }
        episode.premiereDate?.let { MetaLabel(it.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG))) }
    }
}

@Composable
private fun MetaLabel(text: String) {
    Text(text = text, color = TextMuted, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 1)
}

private fun Episode.progress(): Float? {
    val runtime = runtimeTicks ?: 0
    val fraction = when {
        played && positionTicks <= 0 -> 1f
        runtime > 0 -> positionTicks.toFloat() / runtime
        else -> 0f
    }
    return fraction.takeIf { it > 0f }?.coerceAtMost(1f)
}
