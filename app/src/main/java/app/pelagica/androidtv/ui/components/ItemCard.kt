package app.pelagica.androidtv.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.data.LibraryItem
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted

@Composable
internal fun ItemCard(item: LibraryItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    MediaCard(
        title = item.name,
        subtitle = item.year?.toString().orEmpty(),
        imageUrl = item.imageUrl,
        onClick = onClick,
        modifier = modifier,
    )
}

@Composable
internal fun MediaCard(
    title: String,
    subtitle: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    aspectRatio: Float = PosterRatio,
    overlay: @Composable BoxScope.() -> Unit = {},
) {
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
            imageUrl = imageUrl,
            contentDescription = title,
            aspectRatio = aspectRatio,
            focused = focused,
            overlay = overlay,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = title,
            color = if (focused) OnBackground else TextMuted,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
        Text(
            text = subtitle,
            color = TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp),
        )
    }
}
