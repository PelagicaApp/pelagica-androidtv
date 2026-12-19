package app.pelagica.androidtv.data

import org.json.JSONArray
import org.json.JSONObject

/** Settings an admin configures in the Pelagica server plugin, served at `/Pelagica/Config`. */
data class PelagicaConfig(
    val itemPage: ItemPageSettings = ItemPageSettings(),
    val homeSections: List<HomeSection> = HomeSection.Defaults,
    val streamystatsUrl: String? = null,
) {
    companion object {
        val Fallback = PelagicaConfig()

        fun parse(json: String): PelagicaConfig {
            val root = JSONObject(json)
            val homeSections = root.optJSONArray("homeScreenSections")?.let(HomeSection::parseList) ?: HomeSection.Defaults
            val streamystatsUrl = root.optString("streamystatsUrl").trim().ifEmpty { null }
            val itemPage = root.optJSONObject("itemPage")
                ?: return PelagicaConfig(homeSections = homeSections, streamystatsUrl = streamystatsUrl)
            return PelagicaConfig(
                homeSections = homeSections,
                streamystatsUrl = streamystatsUrl,
                itemPage = ItemPageSettings(
                    detailBadges = itemPage.optJSONArray("detailBadges")
                        ?.strings()
                        ?.mapNotNull { key -> DetailBadge.entries.firstOrNull { it.key == key } }
                        ?: DetailBadge.Defaults,
                    favoriteButtonTypes = itemPage.optJSONArray("favoriteButton")?.strings(),
                    showWatchlistButton = itemPage.optBoolean("showWatchlistButton", false),
                ),
            )
        }

        private fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull { optString(it, null) }
    }
}

data class ItemPageSettings(
    val detailBadges: List<DetailBadge> = DetailBadge.Defaults,
    /** Item types (e.g. "Movie") that get a favorite button; null means all of them. */
    val favoriteButtonTypes: List<String>? = null,
    val showWatchlistButton: Boolean = false,
)

enum class DetailBadge(val key: String) {
    ReleaseYear("ReleaseYear"),
    ReleaseYearAndMonth("ReleaseYearAndMonth"),
    ReleaseDate("ReleaseDate"),
    CommunityRating("CommunityRating"),
    CriticsRating("CriticsRating"),
    PlayDuration("PlayDuration"),
    PlayEnd("PlayEnd"),
    SeasonCount("SeasonCount"),
    EpisodeCount("EpisodeCount"),
    AgeRating("AgeRating"),
    EpisodeNumber("EpisodeNumber"),
    Duration("Duration"),
    VideoQuality("VideoQuality");

    companion object {
        val Defaults = listOf(ReleaseYear, CommunityRating, AgeRating, EpisodeNumber)
    }
}
