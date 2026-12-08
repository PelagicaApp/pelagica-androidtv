package app.pelagica.androidtv.ui.main

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusRestorer
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Text
import app.pelagica.androidtv.R
import app.pelagica.androidtv.ui.theme.Background
import app.pelagica.androidtv.ui.theme.ButtonContainer
import app.pelagica.androidtv.ui.theme.ButtonContent
import app.pelagica.androidtv.ui.theme.InputBorder
import app.pelagica.androidtv.ui.theme.NavBarBackground
import app.pelagica.androidtv.ui.theme.NavItemActive
import app.pelagica.androidtv.ui.theme.OnBackground
import app.pelagica.androidtv.ui.theme.TextMuted

/**
 * Centered, pill-shaped navigation bar with the app logo and one item per [MainTab].
 * Entering the bar from below restores focus to the last focused item, falling back to
 * the selected tab.
 */
private val BarPadding = 20.dp
private val BarHeight = 38.dp

/** Space the bar covers at the top of the screen; content drawn behind it should start below this. */
val TopBarInset = BarPadding * 2 + BarHeight

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal fun TopBar(
    selected: MainTab,
    onSelect: (MainTab) -> Unit,
    tabFocusRequesters: Map<MainTab, FocusRequester>,
    onFocusChanged: (hasFocus: Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Background.copy(alpha = 0.7f), Color.Transparent)))
            .padding(vertical = BarPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .height(BarHeight)
                .clip(CircleShape)
                .background(NavBarBackground)
                .border(1.dp, InputBorder, CircleShape)
                .padding(horizontal = 5.dp)
                .onFocusChanged { onFocusChanged(it.hasFocus) }
                .focusRestorer(tabFocusRequesters.getValue(selected)),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Image(
                painter = painterResource(R.drawable.pelagica_logo),
                contentDescription = "Pelagica",
                modifier = Modifier
                    .padding(start = 6.dp, end = 6.dp)
                    .size(20.dp),
            )
            MainTab.entries.forEach { tab ->
                NavItem(
                    tab = tab,
                    active = tab == selected,
                    onClick = { onSelect(tab) },
                    modifier = Modifier.focusRequester(tabFocusRequesters.getValue(tab)),
                )
            }
        }
    }
}

@Composable
private fun NavItem(
    tab: MainTab,
    active: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val focused by interactionSource.collectIsFocusedAsState()
    val container by animateColorAsState(
        targetValue = when {
            focused -> ButtonContainer
            active -> NavItemActive
            else -> Color.Transparent
        },
        label = "navItemContainer",
    )
    val content by animateColorAsState(
        targetValue = when {
            focused -> ButtonContent
            active -> OnBackground
            else -> TextMuted
        },
        label = "navItemContent",
    )

    Row(
        modifier = modifier
            .height(28.dp)
            .clip(CircleShape)
            .background(container)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Image(
            painter = painterResource(tab.icon),
            contentDescription = null,
            colorFilter = ColorFilter.tint(content),
            modifier = Modifier.size(14.dp),
        )
        Text(text = tab.label, color = content, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
