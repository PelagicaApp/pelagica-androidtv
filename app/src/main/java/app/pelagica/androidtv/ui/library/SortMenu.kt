package app.pelagica.androidtv.ui.library

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.data.ItemSort
import app.pelagica.androidtv.data.ItemSortField
import app.pelagica.androidtv.ui.components.ButtonStyle
import app.pelagica.androidtv.ui.components.CornerRadius
import app.pelagica.androidtv.ui.details.IconButton
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted
import org.jellyfin.sdk.model.api.SortOrder

private val MenuBackground = Color(0xFF1C1C1C)

@Composable
internal fun SortButton(sort: ItemSort, onSortChange: (ItemSort) -> Unit, modifier: Modifier = Modifier) {
    var open by remember { mutableStateOf(false) }
    var refocusButton by remember { mutableStateOf(false) }
    var buttonHeight by remember { mutableIntStateOf(0) }
    val buttonFocus = remember { FocusRequester() }

    fun close() {
        open = false
        refocusButton = true
    }

    if (refocusButton) {
        LaunchedEffect(Unit) {
            withFrameNanos {}
            buttonFocus.requestFocus()
            refocusButton = false
        }
    }

    Box(modifier) {
        IconButton(
            icon = R.drawable.ic_arrow_up_down,
            text = sort.field.label,
            style = ButtonStyle.Secondary,
            onClick = { open = true },
            modifier = Modifier
                .focusRequester(buttonFocus)
                .onSizeChanged { buttonHeight = it.height },
        )
        if (open) {
            Popup(
                alignment = Alignment.TopEnd,
                offset = IntOffset(0, buttonHeight + 8),
                onDismissRequest = ::close,
                properties = PopupProperties(focusable = true),
            ) {
                SortMenu(
                    sort = sort,
                    onSelect = {
                        onSortChange(it)
                        close()
                    },
                )
            }
        }
    }
}

@Composable
private fun SortMenu(sort: ItemSort, onSelect: (ItemSort) -> Unit) {
    val selectedFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { selectedFocus.requestFocus() }

    val shape = RoundedCornerShape(CornerRadius)
    Column(
        Modifier
            .width(240.dp)
            .background(MenuBackground, shape)
            .border(1.dp, InputBorder, shape)
            .padding(8.dp),
    ) {
        MenuHeading("Sort By")
        ItemSortField.entries.forEach { field ->
            MenuOption(
                label = field.label,
                selected = field == sort.field,
                onClick = { onSelect(if (field == sort.field) sort else ItemSort(field, field.defaultOrder)) },
                modifier = if (field == sort.field) Modifier.focusRequester(selectedFocus) else Modifier,
            )
        }
        Spacer(
            Modifier
                .padding(vertical = 6.dp)
                .fillMaxWidth()
                .height(1.dp)
                .background(InputBorder),
        )
        MenuHeading("Order")
        MenuOption("Ascending", sort.order == SortOrder.ASCENDING, { onSelect(sort.copy(order = SortOrder.ASCENDING)) })
        MenuOption("Descending", sort.order == SortOrder.DESCENDING, { onSelect(sort.copy(order = SortOrder.DESCENDING)) })
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(
        text = text,
        color = TextMuted,
        fontSize = 12.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.padding(start = 12.dp, top = 4.dp, bottom = 4.dp),
    )
}

@Composable
private fun MenuOption(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(if (focused) Color(0x1FFFFFFF) else Color.Transparent, RoundedCornerShape(8.dp))
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(16.dp)) {
            if (selected) {
                Image(
                    painter = painterResource(R.drawable.ic_check),
                    contentDescription = null,
                    colorFilter = ColorFilter.tint(OnBackground),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
        Text(
            text = label,
            color = if (focused || selected) OnBackground else TextMuted,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
        )
    }
}
