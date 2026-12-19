package app.pelagica.androidtv.ui.components

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.unit.dp
import app.pelagica.androidtv.R
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.SurfaceMuted
import app.pelagica.androidtv.ui.theme.TextMuted
import coil3.compose.AsyncImage

internal const val LandscapeRatio = 16f / 9f
internal const val PosterRatio = 2f / 3f

@Composable
internal fun Artwork(
    imageUrl: String?,
    contentDescription: String?,
    aspectRatio: Float,
    focused: Boolean,
    modifier: Modifier = Modifier,
    colorFilter: ColorFilter? = null,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
    var imageFailed by remember(imageUrl) { mutableStateOf(false) }
    val shape = RoundedCornerShape(CornerRadius)

    Box(
        modifier = modifier
            .focusRing(focused)
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .clip(shape)
            .background(SurfaceMuted)
            .border(1.dp, InputBorder, shape),
        contentAlignment = Alignment.Center,
    ) {
        if (imageUrl == null || imageFailed) {
            Image(
                painter = painterResource(R.drawable.ic_image_off),
                contentDescription = null,
                colorFilter = ColorFilter.tint(TextMuted),
                modifier = Modifier.size(32.dp),
            )
        } else {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { imageFailed = true },
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
        }
        overlay()
    }
}

@Composable
internal fun ArtworkSkeleton(aspectRatio: Float) {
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
            .aspectRatio(aspectRatio)
            .alpha(alpha)
            .clip(RoundedCornerShape(CornerRadius))
            .background(SurfaceMuted),
    )
}
