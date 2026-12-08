package app.pelagica.androidtv.ui.library

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.JellyfinRepository
import app.pelagica.androidtv.data.Library
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.CornerRadius
import app.pelagica.androidtv.ui.components.PelagicaButton
import app.pelagica.androidtv.ui.components.focusRing
import app.pelagica.androidtv.ui.theme.ErrorRed
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.SurfaceMuted
import app.pelagica.androidtv.ui.theme.TextMuted
import coil3.compose.AsyncImage

private sealed interface LibrariesState {
    data object Loading : LibrariesState
    data class Loaded(val libraries: List<Library>) : LibrariesState
    data class Failed(val message: String) : LibrariesState
}

@Composable
internal fun LibrariesScreen(jellyfin: JellyfinRepository) {
    var attempt by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<LibrariesState>(LibrariesState.Loading) }

    LaunchedEffect(attempt) {
        state = LibrariesState.Loading
        state = runCatching { jellyfin.libraries() }.fold(
            onSuccess = { LibrariesState.Loaded(it) },
            onFailure = { LibrariesState.Failed(it.message ?: "Could not load libraries") },
        )
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 200.dp),
        modifier = Modifier.fillMaxSize(),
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
            LibrariesState.Loading -> items(6) { LibraryCardSkeleton() }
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
                    LibraryCard(library = library, onClick = { /* TODO: open library */ })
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

@Composable
private fun LibraryCard(library: Library, onClick: () -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    var imageFailed by remember(library.imageUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(CornerRadius)

    Column(
        modifier = Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick,
        ),
    ) {
        Box(
            modifier = Modifier
                .focusRing(focused)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(shape)
                .background(SurfaceMuted)
                .border(1.dp, InputBorder, shape),
            contentAlignment = Alignment.Center,
        ) {
            if (library.imageUrl == null || imageFailed) {
                Image(
                    painter = painterResource(R.drawable.ic_image_off),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(TextMuted),
                    modifier = Modifier.size(32.dp),
                )
            } else {
                AsyncImage(
                    model = library.imageUrl,
                    contentDescription = library.name,
                    contentScale = ContentScale.Crop,
                    onError = { imageFailed = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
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

@Composable
private fun LibraryCardSkeleton() {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 800), RepeatMode.Reverse),
        label = "skeletonAlpha",
    )
    Box(
        modifier = Modifier
            .focusRing(false)
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .alpha(alpha)
            .clip(RoundedCornerShape(CornerRadius))
            .background(SurfaceMuted),
    )
}
