package app.pelagica.androidtv.ui.library

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.data.Genre
import app.pelagica.androidtv.data.ItemSort
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.Alignment
import kotlinx.coroutines.CancellationException
import app.pelagica.androidtv.data.ItemPage
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.Library
import app.pelagica.androidtv.data.LibraryItem
import app.pelagica.androidtv.data.Studio
import app.pelagica.androidtv.ui.components.ArtworkSkeleton
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.ItemCard
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.components.PosterRatio
import app.pelagica.androidtv.ui.main.TopBarInset
import app.pelagica.androidtv.ui.theme.ErrorRed
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import kotlinx.coroutines.flow.filter
import java.util.UUID

private const val PageSize = 60

private const val PrefetchDistance = 24

internal class LibraryBrowseState(
    val id: UUID,
    val title: String,
    val loadPage: suspend JellyfinRepository.(startIndex: Int, limit: Int, sort: ItemSort) -> ItemPage,
) {
    constructor(library: Library) : this(library.id, library.name, { start, limit, sort -> libraryItems(library, start, limit, sort) })
    constructor(studio: Studio) : this(studio.id, studio.name, { start, limit, sort -> studioItems(studio.id, start, limit, sort) })
    constructor(genre: Genre) : this(genre.id, genre.name, { start, limit, sort -> genreItems(genre.id, start, limit, sort) })

    var sort by mutableStateOf(ItemSort())
        private set

    fun changeSort(newSort: ItemSort) {
        if (newSort == sort) return
        sort = newSort
        items.clear()
        totalCount = null
        error = null
    }

    val items = mutableStateListOf<LibraryItem>()
    var totalCount by mutableStateOf<Int?>(null)
    var error by mutableStateOf<String?>(null)
    var initialFocusDone = false
    val gridState = LazyGridState()
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun LibraryScreen(
    jellyfin: JellyfinRepository,
    state: LibraryBrowseState,
    onOpenItem: (LibraryItem) -> Unit,
    onBack: () -> Unit,
    focusItemId: UUID? = null,
    onItemFocused: () -> Unit = {},
) {
    BackHandler(onBack = onBack)

    val items = state.items
    var totalCount by state::totalCount
    var error by state::error
    val gridState = state.gridState
    val targetFocus = remember { FocusRequester() }

    LaunchedEffect(state.id, state.sort) {
        val sort = state.sort
        snapshotFlow {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            val hasMore = totalCount.let { it == null || items.size < it }
            if (error == null && hasMore && lastVisible >= items.size - PrefetchDistance) items.size else -1
        }
            .filter { it >= 0 }
            .collect { loaded ->
                runCatching { state.loadPage(jellyfin, loaded, PageSize, sort) }
                    .onSuccess { page ->
                        val known = items.mapTo(HashSet()) { it.id }
                        items += page.items.filter { it.id !in known }
                        totalCount = if (page.items.isEmpty()) items.size else page.totalCount
                    }
                    .onFailure {
                        if (it is CancellationException) throw it
                        error = it.message ?: "Could not load items"
                    }
            }
    }

    val screenFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { screenFocus.requestFocus() }

    LazyVerticalGrid(
        state = gridState,
        columns = GridCells.Adaptive(minSize = 140.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(top = TopBarInset)
            .focusRestorer(targetFocus),
        contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, contentType = "header") {
            Row(verticalAlignment = Alignment.CenterVertically) {
            // Holds focus while the first page loads, so it doesn't fall back to the top bar.
            Column(
                Modifier
                    .weight(1f)
                    .focusRequester(screenFocus)
                    .focusProperties { canFocus = items.isEmpty() && error == null }
                    .focusable()
                    .padding(start = 6.dp, bottom = 4.dp),
            ) {
                Text(
                    text = state.title,
                    color = OnBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                totalCount?.let { count ->
                    Text(
                        text = if (count == 1) "1 item" else "$count items",
                        color = TextMuted,
                        fontSize = 14.sp,
                    )
                }
            }
            SortButton(
                sort = state.sort,
                onSortChange = state::changeSort,
            )
            }
        }

        if (totalCount == 0) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "This library is empty",
                    color = TextMuted,
                    fontSize = 16.sp,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }
        }

        itemsIndexed(items, key = { _, item -> item.id }, contentType = { _, _ -> "item" }) { index, item ->
            val isFirst = index == 0
            // The grid's focus restorer sends entering focus to this item, so it must be the one we want focused.
            val isTarget = if (focusItemId != null) item.id == focusItemId else isFirst
            ItemCard(
                item = item,
                onClick = { onOpenItem(item) },
                modifier = if (isTarget) Modifier.focusRequester(targetFocus) else Modifier,
            )
            if (isFirst && !state.initialFocusDone) {
                LaunchedEffect(Unit) {
                    targetFocus.requestFocus()
                    state.initialFocusDone = true
                }
            }
            if (item.id == focusItemId) {
                LaunchedEffect(Unit) {
                    targetFocus.requestFocus()
                    onItemFocused()
                }
            }
        }

        val loading = error == null && totalCount.let { it == null || items.size < it }
        if (loading) {
            val remaining = totalCount?.minus(items.size) ?: 12
            items(minOf(remaining, 12), contentType = { "skeleton" }) { ArtworkSkeleton(PosterRatio) }
        }

        error?.let { message ->
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.padding(start = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    Text(text = message, color = ErrorRed, fontSize = 16.sp)
                    val retryFocus = remember { FocusRequester() }
                    PelagicaButton(
                        text = "Retry",
                        onClick = { error = null },
                        style = ButtonStyle.Secondary,
                        modifier = Modifier.focusRequester(retryFocus),
                    )
                    if (items.isEmpty()) LaunchedEffect(message) { retryFocus.requestFocus() }
                }
            }
        }
    }
}
