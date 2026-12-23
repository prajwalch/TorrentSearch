package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Badge
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme
import com.prajwalch.torrentsearch.ui.theme.TorrentSearchTheme

@Composable
fun BuiltinProviderListItem(
    name: String,
    url: String,
    supportedCategories: Set<Category>,
    isUnsafe: Boolean,
    onShowUnsafeReason: () -> Unit,
    isLocked: Boolean,
    onUnlock: () -> Unit,
    isEnabled: Boolean,
    onEnable: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
) {
    SegmentedListItem(
        modifier = modifier,
        onClick = { if (isLocked) onUnlock() else onEnable(!isEnabled) },
        content = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.small),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name)
                if (isUnsafe) UnsafeBadge(onClick = onShowUnsafeReason)
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall)) {
                HomepageUrl(url)
                SupportedCategoryBadgeRow(
                    categories = supportedCategories,
                    overflowIndicatorColor = colors.containerColor,
                )
            }
        },
        trailingContent = {
            Crossfade(isLocked) { locked ->
                if (locked) {
                    LockOpenButton(onClick = onUnlock)
                } else {
                    Switch(checked = isEnabled, onCheckedChange = onEnable)
                }
            }
        },
        shapes = shapes,
        colors = colors,
    )
}

@Composable
private fun UnsafeBadge(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier
            .clip(CircleShape)
            .clickable(onClick = onClick),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Text(stringResource(R.string.safety_status_unsafe))
        Spacer(Modifier.width(2.dp))
        Icon(
            modifier = Modifier.size(12.dp),
            painter = painterResource(R.drawable.ic_info),
            contentDescription = null,
        )
    }
}

@Composable
private fun HomepageUrl(url: String, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val simplifiedUrl = remember(url) { url.removePrefix("https://").removePrefix("www.") }

    Row(
        modifier = modifier
            .clip(MaterialTheme.shapes.extraSmall)
            .clickable { uriHandler.openUri(url) },
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = simplifiedUrl,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Icon(
            modifier = Modifier.size(12.dp),
            painter = painterResource(R.drawable.ic_arrow_outward),
            contentDescription = null,
        )
    }
}

@Composable
private fun LockOpenButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(modifier = modifier, onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_lock_open),
            contentDescription = null,
        )
    }
}

@Preview
@Composable
private fun BuiltinProviderListItemPreview() {
    TorrentSearchTheme(darkTheme = true) {
        BuiltinProviderListItem(
            name = "ThePirateBay",
            url = "https://thepiratebay.org",
            supportedCategories = Category.entries.toSet(),
            isUnsafe = true,
            onShowUnsafeReason = {},
            isLocked = true,
            onUnlock = {},
            isEnabled = true,
            onEnable = {},
        )
    }
}