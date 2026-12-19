package app.pelagica.androidtv.ui.home

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.tv.material3.Text
import app.pelagica.androidtv.data.HomeItem
import app.pelagica.androidtv.data.HomeSection
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.ProgressRowKind
import app.pelagica.androidtv.ui.components.Spinner
import app.pelagica.androidtv.ui.details.MovieDetailsScreen
import app.pelagica.androidtv.ui.details.fadeAtTop
import app.pelagica.androidtv.data.Genre
import app.pelagica.androidtv.data.Recommendation
import app.pelagica.androidtv.data.Studio
import app.pelagica.androidtv.data.ItemsQuery
import app.pelagica.androidtv.data.Library
import app.pelagica.androidtv.ui.library.LibraryBrowseState
import app.pelagica.androidtv.ui.library.LibraryCard
import app.pelagica.androidtv.ui.library.LibraryScreen
import app.pelagica.androidtv.ui.library.UuidListSaver
import app.pelagica.androidtv.ui.main.TopBarInset
import app.pelagica.androidtv.ui.player.PlayerActivity
import app.pelagica.androidtv.ui.theme.TextMuted
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import org.jellyfin.sdk.model.api.BaseItemKind
import org.jellyfin.sdk.model.api.CollectionType
import org.jellyfin.sdk.model.api.ItemSortBy
import org.jellyfin.sdk.model.api.SortOrder
import kotlinx.coroutines.launch
import java.util.UUID

private const val DefaultRowLimit = 20
private const val DefaultMediaBarLimit = 10
private const val DefaultRecentlyAddedLimit = 10
private const val DefaultGenreLimit = 20
private const val DefaultStudioLimit = 20

private data class RowSlot(
    val section: HomeSection,
    val items: List<HomeItem>? = null,
    val libraries: List<Library>? = null,
    val genres: List<Genre>? = null,
    val studios: List<Studio>? = null,
    val recommendations: List<Recommendation>? = null,
) {
    private val content: List<*>?
        get() = when (section) {
            is HomeSection.Libraries -> libraries
            is HomeSection.Genres -> genres
            is HomeSection.Studios -> studios
            is HomeSection.Recommended -> recommendations
            else -> items
        }
    val loaded: Boolean get() = content != null
    val isEmpty: Boolean get() = content?.isEmpty() == true
}

private data class FocusTarget(val row: Int, val itemId: UUID)

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HomeScreen(jellyfin: JellyfinRepository) {
    val scope = rememberCoroutineScope()
    var configLoaded by remember { mutableStateOf(false) }
    var mediaBar by remember { mutableStateOf<HomeSection.MediaBar?>(null) }
    var mediaBarItems by remember { mutableStateOf<List<HomeItem>?>(null) }
    var mediaBarIndex by rememberSaveable { mutableIntStateOf(0) }
    val rows = remember { mutableStateListOf<RowSlot>() }
    val listState = rememberLazyListState()
    val rowStates = remember { mutableMapOf<Int, LazyListState>() }
    val scrollToStart = remember { mutableStateListOf<Int>() }
    val watchFocus = remember { FocusRequester() }

    val openItems = rememberSaveable(saver = UuidListSaver) { mutableStateListOf() }
    var lastOpened by remember { mutableStateOf<FocusTarget?>(null) }
    var returnFocus by remember { mutableStateOf<FocusTarget?>(null) }

    var browsing by remember { mutableStateOf<LibraryBrowseState?>(null) }
    var browsedId by rememberSaveable { mutableStateOf<String?>(null) }
    var returnToLibraryItem by remember { mutableStateOf<UUID?>(null) }

    suspend fun load(section: HomeSection): List<HomeItem> = runCatching {
        when (section) {
            is HomeSection.MediaBar -> jellyfin.homeItems(section.items, DefaultMediaBarLimit)
            is HomeSection.Items -> jellyfin.homeItems(section.items, DefaultRowLimit)
            is HomeSection.Libraries, is HomeSection.Genres, is HomeSection.Studios, is HomeSection.Recommended, is HomeSection.RecentlyAdded -> emptyList()
            is HomeSection.Progress -> {
                val limit = section.limit ?: DefaultRowLimit
                when (section.kind) {
                    ProgressRowKind.ContinueWatching -> jellyfin.continueWatching(limit)
                    ProgressRowKind.NextUp -> jellyfin.nextUp(limit, includeResumable = false)
                    ProgressRowKind.Resume -> jellyfin.resumeItems(limit)
                }
            }
        }
    }.getOrDefault(emptyList())

    fun refreshProgressRows() {
        rows.forEachIndexed { index, slot ->
            if (slot.section !is HomeSection.Progress) return@forEachIndexed
            scope.launch {
                val items = load(slot.section)
                if (index >= rows.size || rows[index].section != slot.section) return@launch
                val previousFirst = rows[index].items?.firstOrNull()?.id
                rows[index] = slot.copy(items = items)
                if (items.firstOrNull()?.id != previousFirst) scrollToStart += index
            }
        }
    }

    LaunchedEffect(Unit) {
        val libraries = async { runCatching { jellyfin.libraries() }.getOrDefault(emptyList()) }
        val config = jellyfin.pelagicaConfig()
        val sections = config.homeSections
        val bar = sections.filterIsInstance<HomeSection.MediaBar>().firstOrNull()
        val rowSections = if (sections.any { it is HomeSection.RecentlyAdded }) {
            sections.flatMap { if (it is HomeSection.RecentlyAdded) recentlyAddedRows(it, libraries.await()) else listOf(it) }
        } else {
            sections
        }
        mediaBar = bar
        rows.clear()
        rows += rowSections.filter { it !is HomeSection.MediaBar }.map { RowSlot(it) }
        configLoaded = true
        coroutineScope {
            if (bar != null) launch { mediaBarItems = load(bar) }
            rows.toList().forEachIndexed { index, slot ->
                launch {
                    rows[index] = when (val section = slot.section) {
                        is HomeSection.Libraries -> {
                            val loaded = libraries.await()
                            if (browsing == null) {
                                browsing = loaded.firstOrNull { it.id.toString() == browsedId }?.let { LibraryBrowseState(it) }
                            }
                            slot.copy(libraries = loaded)
                        }
                        is HomeSection.Genres -> {
                            val loaded = runCatching { jellyfin.genres(section.limit ?: DefaultGenreLimit) }.getOrDefault(emptyList())
                            if (browsing == null) {
                                browsing = loaded.firstOrNull { it.id.toString() == browsedId }?.let { LibraryBrowseState(it) }
                            }
                            slot.copy(genres = loaded)
                        }
                        is HomeSection.Recommended -> {
                            val url = config.streamystatsUrl
                            val loaded = if (url == null) {
                                emptyList()
                            } else {
                                runCatching {
                                    jellyfin.recommendations(url, section.type, section.limit ?: DefaultRowLimit)
                                }.getOrDefault(emptyList())
                            }
                            slot.copy(recommendations = loaded)
                        }
                        is HomeSection.Studios -> {
                            val loaded = runCatching { jellyfin.studios(section.limit ?: DefaultStudioLimit) }.getOrDefault(emptyList())
                            if (browsing == null) {
                                browsing = loaded.firstOrNull { it.id.toString() == browsedId }?.let { LibraryBrowseState(it) }
                            }
                            slot.copy(studios = loaded)
                        }
                        else -> slot.copy(items = load(section))
                    }
                }
            }
        }
    }

    val context = LocalContext.current
    val player = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        refreshProgressRows()
    }
    fun play(id: UUID) = player.launch(PlayerActivity.intent(context, id))

    val openItem = openItems.lastOrNull()
    if (openItem != null) {
        key(openItems.size) {
            MovieDetailsScreen(
                jellyfin = jellyfin,
                itemId = openItem,
                onOpenItem = { openItems += it },
                onBack = {
                    openItems.removeAt(openItems.lastIndex)
                    if (openItems.isEmpty()) {
                        if (browsing != null) returnToLibraryItem = openItem else returnFocus = lastOpened
                        refreshProgressRows()
                    }
                },
            )
        }
        return
    }

    browsing?.let { browse ->
        LibraryScreen(
            jellyfin = jellyfin,
            state = browse,
            onOpenItem = { openItems += it.id },
            onBack = {
                returnFocus = lastOpened
                browsing = null
                browsedId = null
            },
            focusItemId = returnToLibraryItem,
            onItemFocused = { returnToLibraryItem = null },
        )
        return
    }

    if (!configLoaded) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Spinner(color = TextMuted) }
        return
    }

    val lifecycleState by LocalLifecycleOwner.current.lifecycle.currentStateAsState()
    val mediaBarOnScreen by remember {
        derivedStateOf { listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset < 200 }
    }

    val density = LocalDensity.current
    val defaultSpec = LocalBringIntoViewSpec.current
    val columnSpec = remember(density) {
        HomeBringIntoViewSpec(with(density) { RowTitleHeight.toPx() }, listState)
    }
    val bar = mediaBar
    val barItems = mediaBarItems
    val visibleRows = rows.withIndex().filter { !it.value.isEmpty }

    val holdFocus = remember { FocusRequester() }
    val nothingFocusable = (bar == null || barItems.isNullOrEmpty()) && visibleRows.none { it.value.loaded }

    var barHeightPx by remember { mutableIntStateOf(0) }
    val barScrolledOff by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    if (bar != null && !barItems.isNullOrEmpty() && barHeightPx > 0) {
        MediaBarBackdrop(
            item = barItems[mediaBarIndex.coerceIn(barItems.indices)],
            modifier = Modifier
                .fillMaxWidth()
                .height(TopBarInset + with(density) { barHeightPx.toDp() })
                .graphicsLayer {
                    translationY = -listState.firstVisibleItemScrollOffset.toFloat()
                    alpha = if (barScrolledOff) 0f else 1f
                },
        )
    }

    CompositionLocalProvider(LocalBringIntoViewSpec provides columnSpec) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = TopBarInset)
                .fadeAtTop()
                .focusProperties {
                    onEnter = {
                        val fromTopBar = requestedFocusDirection == FocusDirection.Down
                        if (fromTopBar && listState.firstVisibleItemIndex == 0 && !barItems.isNullOrEmpty()) {
                            watchFocus.requestFocus()
                        }
                    }
                }
                .focusGroup(),
            contentPadding = PaddingValues(bottom = 48.dp),
        ) {
            if (bar != null && barItems?.isEmpty() != true) {
                item(key = "mediaBar") {
                    val barModifier = Modifier
                        .fillParentMaxHeight(0.78f)
                        .fillMaxWidth()
                        .onSizeChanged { barHeightPx = it.height }
                    if (barItems == null) {
                        Box(barModifier, contentAlignment = Alignment.Center) { Spinner(color = TextMuted) }
                    } else {
                        MediaBar(
                            section = bar,
                            items = barItems,
                            index = mediaBarIndex,
                            onIndexChange = { mediaBarIndex = it },
                            autoAdvance = mediaBarOnScreen && lifecycleState.isAtLeast(Lifecycle.State.RESUMED),
                            watchFocus = watchFocus,
                            onOpen = { item ->
                                lastOpened = FocusTarget(-1, item.id)
                                openItems += item.id
                            },
                            onToggleFavorite = { item, favorite -> jellyfin.setFavorite(item.id, favorite) },
                            onToggleWatchlist = { item, watchlist -> jellyfin.setOnWatchlist(item.id, watchlist) },
                            onFocusChanged = { columnSpec.mediaBarFocused = it },
                            modifier = barModifier,
                        )
                        if (returnFocus?.row == -1) {
                            LaunchedEffect(Unit) {
                                watchFocus.requestFocus()
                                returnFocus = null
                            }
                        }
                    }
                }
            }

            itemsIndexed(visibleRows, key = { _, row -> row.index }) { _, (index, slot) ->
                CompositionLocalProvider(LocalBringIntoViewSpec provides defaultSpec) {
                    val rowState = rowStates.getOrPut(index) { LazyListState() }
                    val focusItemId = returnFocus?.takeIf { it.row == index }?.itemId
                    val onItemFocused = { returnFocus = null }
                    fun open(id: UUID) {
                        lastOpened = FocusTarget(index, id)
                        openItems += id
                    }
                    when (val section = slot.section) {
                        is HomeSection.Libraries -> HomeRow(
                            section = section,
                            items = slot.libraries,
                            key = { it.id },
                            rowState = rowState,
                            focusItemId = focusItemId,
                            onItemFocused = onItemFocused,
                            scrollToStart = false,
                            onScrolledToStart = {},
                        ) { library, modifier ->
                            LibraryCard(
                                library = library,
                                onClick = {
                                    lastOpened = FocusTarget(index, library.id)
                                    browsing = LibraryBrowseState(library)
                                    browsedId = library.id.toString()
                                },
                                modifier = modifier,
                            )
                        }
                        is HomeSection.Genres -> HomeRow(
                            section = section,
                            items = slot.genres,
                            key = { it.id },
                            rowState = rowState,
                            focusItemId = focusItemId,
                            onItemFocused = onItemFocused,
                            scrollToStart = false,
                            onScrolledToStart = {},
                        ) { genre, modifier ->
                            GenreCard(
                                genre = genre,
                                onClick = {
                                    lastOpened = FocusTarget(index, genre.id)
                                    browsing = LibraryBrowseState(genre)
                                    browsedId = genre.id.toString()
                                },
                                modifier = modifier,
                            )
                        }
                        is HomeSection.Recommended -> HomeRow(
                            section = section,
                            items = slot.recommendations,
                            key = { it.item.id },
                            rowState = rowState,
                            focusItemId = focusItemId,
                            onItemFocused = onItemFocused,
                            scrollToStart = false,
                            onScrolledToStart = {},
                        ) { recommendation, modifier ->
                            RecommendationCard(section, recommendation, { open(recommendation.item.id) }, modifier)
                        }
                        is HomeSection.Studios -> HomeRow(
                            section = section,
                            items = slot.studios,
                            key = { it.id },
                            rowState = rowState,
                            focusItemId = focusItemId,
                            onItemFocused = onItemFocused,
                            scrollToStart = false,
                            onScrolledToStart = {},
                        ) { studio, modifier ->
                            StudioCard(
                                studio = studio,
                                onClick = {
                                    lastOpened = FocusTarget(index, studio.id)
                                    browsing = LibraryBrowseState(studio)
                                    browsedId = studio.id.toString()
                                },
                                modifier = modifier,
                            )
                        }
                        else -> HomeRow(
                            section = section,
                            items = slot.items,
                            key = { it.id },
                            rowState = rowState,
                            focusItemId = focusItemId,
                            onItemFocused = onItemFocused,
                            scrollToStart = index in scrollToStart,
                            onScrolledToStart = { scrollToStart -= index },
                        ) { item, modifier ->
                            when (section) {
                                is HomeSection.Progress -> ProgressCard(section, item, { play(item.id) }, modifier)
                                is HomeSection.Items -> ItemsCard(section, item, { open(item.id) }, modifier)
                                else -> Unit
                            }
                        }
                    }
                }
            }

            if (nothingFocusable) {
                item(key = "placeholder") {
                    val allLoaded = (bar == null || barItems != null) && rows.all { it.loaded }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 48.dp, top = 24.dp)
                            .focusRequester(holdFocus)
                            .focusable(),
                    ) {
                        if (allLoaded) Text(text = "Nothing to show yet", color = TextMuted, fontSize = 16.sp)
                    }
                }
            }
        }
    }
}

private fun recentlyAddedRows(section: HomeSection.RecentlyAdded, libraries: List<Library>): List<HomeSection.Items> =
    libraries
        .filter { section.libraryIds.isEmpty() || it.id in section.libraryIds }
        .mapNotNull { library ->
            val type = when (library.collectionType) {
                CollectionType.MOVIES -> BaseItemKind.MOVIE
                CollectionType.TVSHOWS -> BaseItemKind.SERIES
                CollectionType.BOXSETS -> BaseItemKind.BOX_SET
                else -> return@mapNotNull null
            }
            HomeSection.Items(
                title = "Recently Added in ${library.name}",
                items = ItemsQuery(
                    sortBy = listOf(ItemSortBy.DATE_CREATED),
                    libraryId = library.id,
                    types = listOf(type),
                    sortOrder = SortOrder.DESCENDING,
                    limit = section.limit ?: DefaultRecentlyAddedLimit,
                ),
            )
        }

@OptIn(ExperimentalFoundationApi::class)
private class HomeBringIntoViewSpec(
    private val topInsetPx: Float,
    private val listState: LazyListState,
) : BringIntoViewSpec {
    var mediaBarFocused = false

    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        if (mediaBarFocused && listState.firstVisibleItemIndex == 0) {
            return -listState.firstVisibleItemScrollOffset.toFloat()
        }
        val aboveTop = offset - topInsetPx
        val belowBottom = offset + size - containerSize
        return when {
            aboveTop < 0 -> aboveTop
            belowBottom > 0 -> minOf(belowBottom, aboveTop)
            else -> 0f
        }
    }
}
