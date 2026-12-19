package app.pelagica.androidtv.data

import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class ItemsQuery(
    val sortBy: List<ItemSortBy> = listOf(ItemSortBy.RANDOM),
    val libraryId: UUID? = null,
    val types: List<BaseItemKind> = emptyList(),
    val genres: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    val sortOrder: SortOrder = SortOrder.DESCENDING,
    val limit: Int? = null,
    val isFavorite: Boolean? = null,
    val isOnWatchlist: Boolean = false,
    val isUnplayed: Boolean = false,
)

enum class ProgressRowKind { ContinueWatching, NextUp, Resume }

enum class TitleLine(val key: String) {
    ItemTitle("ItemTitle"),
    ParentTitle("ParentTitle"),
    ItemTitleWithEpisodeInfo("ItemTitleWithEpisodeInfo"),
}

enum class DetailLine(val key: String) {
    ProgressPercentage("ProgressPercentage"),
    TimeRemaining("TimeRemaining"),
    EpisodeInfo("EpisodeInfo"),
    EndsAt("EndsAt"),
    ParentTitle("ParentTitle"),
    None("None"),
}

enum class DetailField(val key: String) {
    ReleaseYear("ReleaseYear"),
    ReleaseYearAndMonth("ReleaseYearAndMonth"),
    ReleaseDate("ReleaseDate"),
    CommunityRating("CommunityRating"),
    PlayDuration("PlayDuration"),
    PlayEnd("PlayEnd"),
    SeasonCount("SeasonCount"),
    EpisodeCount("EpisodeCount"),
    AgeRating("AgeRating"),
}

sealed interface HomeSection {
    data class MediaBar(
        val items: ItemsQuery = ItemsQuery(),
        val showFavoriteButton: Boolean = false,
        val showWatchlistButton: Boolean = false,
    ) : HomeSection

    data class Progress(
        val kind: ProgressRowKind,
        val title: String?,
        val titleLine: TitleLine = TitleLine.ItemTitleWithEpisodeInfo,
        val detailLines: List<DetailLine> = listOf(DetailLine.TimeRemaining),
        val limit: Int? = null,
        val useSeriesImage: Boolean = false,
    ) : HomeSection

    data class Items(
        val title: String?,
        val items: ItemsQuery = ItemsQuery(),
        val detailFields: List<DetailField> = emptyList(),
        val useThumbImage: Boolean = false,
    ) : HomeSection

    data class Libraries(val title: String?) : HomeSection

    data class Genres(val title: String?, val limit: Int?) : HomeSection

    data class Recommended(val title: String?, val type: String, val limit: Int?, val showSimilarity: Boolean) : HomeSection

    data class Studios(val title: String?, val limit: Int?) : HomeSection

    data class RecentlyAdded(val title: String?, val limit: Int?, val libraryIds: List<UUID>) : HomeSection

    companion object {
        val Defaults: List<HomeSection> = listOf(
            MediaBar(
                items = ItemsQuery(types = listOf(BaseItemKind.MOVIE, BaseItemKind.SERIES)),
                showFavoriteButton = true,
                showWatchlistButton = true,
            ),
            Progress(kind = ProgressRowKind.ContinueWatching, title = "Continue Watching", limit = 20),
            Items(title = "Favorites", items = ItemsQuery(limit = 10, isFavorite = true)),
            Items(title = "Watchlist", items = ItemsQuery(limit = 10, isOnWatchlist = true)),
            Items(
                title = "Recently Released Movies",
                items = ItemsQuery(
                    sortBy = listOf(ItemSortBy.PREMIERE_DATE),
                    types = listOf(BaseItemKind.MOVIE),
                    limit = 10,
                ),
                detailFields = listOf(DetailField.ReleaseYearAndMonth),
                useThumbImage = true,
            ),
            RecentlyAdded(title = "Recently Added", limit = 20, libraryIds = emptyList()),
        )

        fun parseList(array: JSONArray): List<HomeSection> =
            (0 until array.length()).mapNotNull { array.optJSONObject(it)?.let(::parse) }

        private fun parse(json: JSONObject): HomeSection? {
            if (!json.optBoolean("enabled", true)) return null
            val title = json.optStringOrNull("title")
            val progressKind = when (json.optString("type")) {
                "mediaBar" -> return MediaBar(
                    items = parseQuery(json.optJSONObject("items")),
                    showFavoriteButton = json.optBoolean("showFavoriteButton", false),
                    showWatchlistButton = json.optBoolean("showWatchlistButton", false),
                )
                "items" -> return Items(
                    title = title,
                    items = parseQuery(json.optJSONObject("items")),
                    detailFields = json.optJSONArray("detailFields")?.enums(DetailField.entries) { it.key }.orEmpty(),
                    useThumbImage = json.optBoolean("useThumbImage", false),
                )
                "libraries" -> return Libraries(title)
                "genres" -> return Genres(title, json.optPositiveInt("limit"))
                "streamystatsRecommended" -> return Recommended(
                    title = title,
                    type = json.optStringOrNull("recommendationType") ?: "all",
                    limit = json.optPositiveInt("limit"),
                    showSimilarity = json.optBoolean("showSimilarity", true),
                )
                "studios" -> return Studios(title, json.optPositiveInt("limit"))
                "recentlyAdded" -> return RecentlyAdded(
                    title = title,
                    limit = json.optPositiveInt("limit"),
                    libraryIds = json.optJSONArray("libraryIds")?.strings()?.mapNotNull { it.toUuidOrNull() }.orEmpty(),
                )
                "continueWatching" -> ProgressRowKind.ContinueWatching
                "nextUp" -> ProgressRowKind.NextUp
                "resume" -> ProgressRowKind.Resume
                else -> return null
            }
            return Progress(
                kind = progressKind,
                title = title,
                titleLine = json.optStringOrNull("titleLine")
                    ?.let { key -> TitleLine.entries.firstOrNull { it.key == key } }
                    ?: TitleLine.ItemTitleWithEpisodeInfo,
                detailLines = json.optJSONArray("detailLine")
                    ?.enums(DetailLine.entries) { it.key }
                    ?.ifEmpty { null }
                    ?: listOf(DetailLine.TimeRemaining),
                limit = json.optPositiveInt("limit"),
                useSeriesImage = json.optBoolean("useSeriesImage", false),
            )
        }

        private fun parseQuery(json: JSONObject?): ItemsQuery {
            json ?: return ItemsQuery()
            return ItemsQuery(
                sortBy = json.optJSONArray("sortBy")?.strings()
                    ?.mapNotNull { ItemSortBy.fromNameOrNull(it) }
                    ?.ifEmpty { null }
                    ?: listOf(ItemSortBy.RANDOM),
                libraryId = json.optStringOrNull("libraryId")?.toUuidOrNull(),
                types = json.optJSONArray("types")?.strings()?.mapNotNull { BaseItemKind.fromNameOrNull(it) }.orEmpty(),
                genres = json.optJSONArray("genres")?.strings().orEmpty(),
                tags = json.optJSONArray("tags")?.strings().orEmpty(),
                sortOrder = json.optStringOrNull("sortOrder")?.let { SortOrder.fromNameOrNull(it) } ?: SortOrder.DESCENDING,
                limit = json.optPositiveInt("limit"),
                isFavorite = if (json.has("isFavorite") && !json.isNull("isFavorite")) json.optBoolean("isFavorite") else null,
                isOnWatchlist = json.optBoolean("isInKefinTweaksWatchlist", false),
                isUnplayed = json.optBoolean("isUnplayed", false),
            )
        }

        private fun JSONObject.optStringOrNull(name: String): String? =
            if (isNull(name)) null else optString(name).ifEmpty { null }

        private fun JSONObject.optPositiveInt(name: String): Int? = optInt(name, 0).takeIf { it > 0 }

        private fun JSONArray.strings(): List<String> = (0 until length()).mapNotNull { optString(it, null) }

        private fun <T> JSONArray.enums(entries: List<T>, key: (T) -> String): List<T> =
            strings().mapNotNull { value -> entries.firstOrNull { key(it) == value } }

    }
}

internal fun String.toUuidOrNull(): UUID? {
    val dashed = if (length == 32 && !contains('-')) {
        "${substring(0, 8)}-${substring(8, 12)}-${substring(12, 16)}-${substring(16, 20)}-${substring(20)}"
    } else {
        this
    }
    return runCatching { UUID.fromString(dashed) }.getOrNull()
}
