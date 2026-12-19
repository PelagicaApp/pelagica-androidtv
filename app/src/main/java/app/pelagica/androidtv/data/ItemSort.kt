package app.pelagica.androidtv.data

import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder

enum class ItemSortField(val label: String, val sortBy: ItemSortBy, val defaultOrder: SortOrder = SortOrder.DESCENDING) {
    Name("Name", ItemSortBy.SORT_NAME, SortOrder.ASCENDING),
    Random("Random", ItemSortBy.RANDOM),
    CommunityRating("Rating", ItemSortBy.COMMUNITY_RATING),
    DateAdded("Date Added", ItemSortBy.DATE_CREATED),
    ReleaseDate("Release Date", ItemSortBy.PREMIERE_DATE),
}

data class ItemSort(
    val field: ItemSortField = ItemSortField.DateAdded,
    val order: SortOrder = SortOrder.DESCENDING,
) {
    val sortBy: List<ItemSortBy>
        get() = if (this.field == ItemSortField.Name) {
            listOf(ItemSortBy.SORT_NAME)
        } else {
            listOf(this.field.sortBy, ItemSortBy.SORT_NAME)
        }
}
