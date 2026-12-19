package app.pelagica.androidtv.ui.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.Library
import app.pelagica.androidtv.ui.components.Artwork
import app.pelagica.androidtv.ui.components.ArtworkSkeleton
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.LandscapeRatio
import app.pelagica.androidtv.ui.details.MovieDetailsScreen
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.main.TopBarInset
import app.pelagica.androidtv.ui.theme.ErrorRed
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import java.util.UUID

private sealed interface LibrariesState {
    data object Loading : LibrariesState
    data class Loaded(val libraries: List<Library>) : LibrariesState
    data class Failed(val message: String) : LibrariesState
}

@Composable
internal fun LibrariesScreen(jellyfin: JellyfinRepository) {
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<LibrariesState>(LibrariesState.Loading) }
    var browsing by remember { mutableStateOf<LibraryBrowseState?>(null) }
    // Saved so the screen survives the activity being recreated while the player is open.
    var browsedLibraryId by rememberSaveable { mutableStateOf<String?>(null) }
    val openItems = rememberSaveable(saver = UuidListSaver) { mutableStateListOf() }
    var returnToItem by remember { mutableStateOf<UUID?>(null) }
    var returnTo by remember { mutableStateOf<UUID?>(null) }
    val gridState = rememberLazyGridState()

    LaunchedEffect(attempt) {
        state = LibrariesState.Loading
        state = runCatching { jellyfin.libraries() }.fold(
            onSuccess = { libraries ->
                if (browsing == null) {
                    browsing = libraries.firstOrNull { it.id.toString() == browsedLibraryId }?.let(::LibraryBrowseState)
                }
                LibrariesState.Loaded(libraries)
            },
            onFailure = { LibrariesState.Failed(it.message ?: "Could not load libraries") },
        )
    }

    val browse = browsing
    val item = openItems.lastOrNull()
    if (item != null) {
        key(openItems.size) {
            MovieDetailsScreen(
                jellyfin = jellyfin,
                itemId = item,
                onOpenItem = { openItems += it },
                onBack = {
                    openItems.removeAt(openItems.lastIndex)
                    if (openItems.isEmpty()) returnToItem = item
                },
            )
        }
    } else if (browse != null) {
        LibraryScreen(
            jellyfin = jellyfin,
            state = browse,
            onOpenItem = { openItems += it.id },
            onBack = {
                returnTo = browse.library.id
                browsing = null
                browsedLibraryId = null
            },
            focusItemId = returnToItem,
            onItemFocused = { returnToItem = null },
        )
    } else {
        LazyVerticalGrid(
            state = gridState,
            columns = GridCells.Adaptive(minSize = 200.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(top = TopBarInset),
            contentPadding = PaddingValues(start = 48.dp, end = 48.dp, top = 8.dp, bottom = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    text = "Libraries",
                    color = OnBackground,
                    fontSize = 28.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(start = 6.dp, bottom = 4.dp),
                )
            }
            when (val current = state) {
                LibrariesState.Loading -> items(6) { ArtworkSkeleton(LandscapeRatio) }
                is LibrariesState.Loaded -> {
                    if (current.libraries.isEmpty()) {
                        item(span = { GridItemSpan(maxLineSpan) }) {
                            Text(
                                text = "No libraries found",
                                color = TextMuted,
                                fontSize = 16.sp,
                                modifier = Modifier.padding(start = 6.dp),
                            )
                        }
                    }
                    items(current.libraries, key = { it.id }) { library ->
                        val focusRequester = remember { FocusRequester() }
                        LibraryCard(
                            library = library,
                            onClick = {
                                browsing = LibraryBrowseState(library)
                                browsedLibraryId = library.id.toString()
                            },
                            modifier = Modifier.focusRequester(focusRequester),
                        )
                        if (returnTo == library.id) {
                            LaunchedEffect(Unit) {
                                focusRequester.requestFocus()
                                returnTo = null
                            }
                        }
                    }
                }
                is LibrariesState.Failed -> item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(
                        modifier = Modifier.padding(start = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Text(text = current.message, color = ErrorRed, fontSize = 16.sp)
                        PelagicaButton(text = "Retry", onClick = { attempt++ }, style = ButtonStyle.Secondary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LibraryCard(library: Library, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()

    Column(
        modifier = modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        ),
    ) {
        Artwork(
            imageUrl = library.imageUrl,
            contentDescription = library.name,
            aspectRatio = LandscapeRatio,
            focused = focused,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = library.name,
            color = if (focused) OnBackground else TextMuted,
            fontSize = 16.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}

internal val UuidListSaver = listSaver<SnapshotStateList<UUID>, String>(
    save = { list -> list.map(UUID::toString) },
    restore = { saved -> mutableStateListOf(*saved.map(UUID::fromString).toTypedArray()) },
)
