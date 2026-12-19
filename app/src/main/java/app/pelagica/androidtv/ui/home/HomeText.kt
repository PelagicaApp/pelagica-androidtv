package app.pelagica.androidtv.ui.home

import android.text.format.DateFormat
import app.pelagica.androidtv.data.DetailField
import app.pelagica.androidtv.data.DetailLine
import app.pelagica.androidtv.data.HomeItem
import app.pelagica.androidtv.data.TitleLine
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

private const val TicksPerSecond = 10_000_000L
private const val Separator = "  ·  "

internal fun HomeItem.episodeCode(): String? =
    if (seasonNumber != null && episodeNumber != null) "S$seasonNumber:E$episodeNumber" else null

internal fun HomeItem.titleLineText(line: TitleLine): String = when (line) {
    TitleLine.ItemTitle -> name
    TitleLine.ParentTitle -> seriesName ?: name
    TitleLine.ItemTitleWithEpisodeInfo -> episodeCode()?.let { "$it - $name" } ?: name
}

internal fun HomeItem.detailLineText(lines: List<DetailLine>): String =
    lines.mapNotNull { line ->
        val runtime = runtimeTicks?.takeIf { it > 0 }
        val remaining = runtime?.let { (it - positionTicks).coerceAtLeast(0) }
        when (line) {
            DetailLine.ProgressPercentage -> runtime?.let { "${positionTicks * 100 / it}% watched" }
            DetailLine.TimeRemaining -> remaining?.let { "${formatDuration(it)} left" }
            DetailLine.EndsAt -> remaining?.let { "Ends at ${endsAt(it)}" }
            DetailLine.EpisodeInfo -> episodeCode()
            DetailLine.ParentTitle -> seriesName
            DetailLine.None -> null
        }
    }.joinToString(Separator)

internal fun HomeItem.detailFieldsText(fields: List<DetailField>): String {
    if (fields.isEmpty()) return productionYear?.toString().orEmpty()
    return fields.mapNotNull { field ->
        when (field) {
            DetailField.ReleaseYear -> premiereDate?.year?.toString() ?: productionYear?.toString()
            DetailField.ReleaseYearAndMonth -> premiereDate?.format(localizedPattern("MMMMyyyy"))
            DetailField.ReleaseDate -> premiereDate?.format(localizedPattern("MMMMdyyyy"))
            DetailField.CommunityRating -> communityRating?.let { String.format(Locale.US, "★ %.1f", it) }
            DetailField.PlayDuration -> runtimeTicks?.let(::formatDuration)
            DetailField.PlayEnd -> runtimeTicks?.let { "Ends at ${endsAt(it)}" }
            DetailField.SeasonCount -> childCount?.let { if (it == 1) "1 Season" else "$it Seasons" }
            DetailField.EpisodeCount -> recursiveItemCount?.let { if (it == 1) "1 Episode" else "$it Episodes" }
            DetailField.AgeRating -> officialRating
        }
    }.joinToString(Separator)
}

internal val HomeItem.progress: Float?
    get() {
        val runtime = runtimeTicks?.takeIf { it > 0 } ?: return null
        if (positionTicks <= 0) return null
        return (positionTicks.toFloat() / runtime).coerceIn(0f, 1f)
    }

internal fun formatDuration(ticks: Long): String {
    val totalMinutes = ticks / TicksPerSecond / 60
    val hours = totalMinutes / 60
    val minutes = totalMinutes % 60
    return when {
        hours == 0L -> "${minutes}m"
        minutes == 0L -> "${hours}h"
        else -> "${hours}h ${minutes}m"
    }
}

private fun endsAt(remainingTicks: Long): String =
    LocalTime.now().plusSeconds(remainingTicks / TicksPerSecond)
        .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))

private fun localizedPattern(skeleton: String): DateTimeFormatter =
    DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(Locale.getDefault(), skeleton))
