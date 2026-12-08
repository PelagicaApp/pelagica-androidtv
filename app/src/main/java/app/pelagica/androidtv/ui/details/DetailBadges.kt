package app.pelagica.androidtv.ui.details

import android.text.format.DateFormat
import androidx.annotation.DrawableRes
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.DetailBadge
import app.pelagica.androidtv.data.MovieDetails
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

internal data class BadgeValue(
    val text: String,
    @DrawableRes val icon: Int? = null,
    val outlined: Boolean = false,
)

private const val TicksPerSecond = 10_000_000L

internal fun MovieDetails.badgeValue(badge: DetailBadge): BadgeValue? = when (badge) {
    DetailBadge.ReleaseYear -> premiereDate?.let { BadgeValue(it.year.toString()) }
    DetailBadge.ReleaseYearAndMonth -> premiereDate?.let { BadgeValue(it.format(localizedPattern("MMMMyyyy"))) }
    DetailBadge.ReleaseDate -> premiereDate?.let { BadgeValue(it.format(localizedPattern("MMMMdyyyy"))) }
    DetailBadge.CommunityRating -> communityRating?.let {
        BadgeValue(String.format(Locale.US, "%.1f", it), icon = R.drawable.ic_star)
    }
    DetailBadge.CriticsRating -> criticRating?.let { BadgeValue("${Math.round(it)}%", icon = R.drawable.ic_award) }
    DetailBadge.PlayDuration, DetailBadge.Duration -> runtimeTicks?.let { BadgeValue(formatRuntime(it)) }
    DetailBadge.PlayEnd -> runtimeTicks?.let {
        val endsAt = LocalTime.now().plusSeconds(it / TicksPerSecond)
        BadgeValue("Ends at ${endsAt.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))}")
    }
    DetailBadge.SeasonCount -> seasonCount?.let { BadgeValue(if (it == 1) "1 Season" else "$it Seasons") }
    DetailBadge.EpisodeCount -> episodeCount?.let { BadgeValue(if (it == 1) "1 Episode" else "$it Episodes") }
    DetailBadge.AgeRating -> officialRating?.let { BadgeValue(it, outlined = true) }
    DetailBadge.EpisodeNumber -> if (seasonNumber != null && episodeNumber != null) {
        BadgeValue("S$seasonNumber E$episodeNumber")
    } else {
        null
    }
    DetailBadge.VideoQuality -> videoHeight?.let { BadgeValue(videoQualityLabel(it)) }
}

private fun localizedPattern(skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton))

private fun formatRuntime(ticks: Long): String {
    val totalMinutes = ticks / TicksPerSecond / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0L -> "${minutes}m"
        minutes == 0L -> "${hours}h"
        else -> "${hours}h ${minutes}m"
    }
}

private fun videoQualityLabel(height: Int): String = when {
    height >= 2160 -> "4K"
    height >= 1440 -> "2K"
    height >= 1080 -> "Full HD"
    height >= 720 -> "HD"
    height >= 480 -> "SD"
    height > 0 -> "Potato Quality"
    else -> "Unknown"
}
