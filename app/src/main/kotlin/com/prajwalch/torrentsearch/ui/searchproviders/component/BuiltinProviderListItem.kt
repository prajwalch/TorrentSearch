package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Badge
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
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
import com.prajwalch.torrentsearch.domain.model.SearchProviderLockStatus
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme
import com.prajwalch.torrentsearch.ui.theme.TorrentSearchTheme

@Composable
fun SearchProviderListItem(
    onClick: () -> Unit,
    name: String,
    url: String,
    supportedCategories: Set<Category>,
    lockStatus: SearchProviderLockStatus,
    isUnsafe: Boolean,
    onShowUnsafeReason: () -> Unit,
    enabled: Boolean,
    onEnable: (Boolean) -> Unit,
    onUnlock: () -> Unit,
    modifier: Modifier = Modifier,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
) {
    SegmentedListItem(
        modifier = modifier,
        shapes = shapes,
        onClick = onClick,
        content = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
            ) {
                Text(name)
                LockStatusIcon(lockStatus)
            }
        },
        overlineContent = {
            val uriHandler = LocalUriHandler.current
            val simplifiedUrl = remember(url) { url.removePrefix("https://").removePrefix("www.") }

            Text(
                modifier = Modifier
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { uriHandler.openUri(url) },
                text = simplifiedUrl,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.primary,
            )
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall)) {
                if (isUnsafe) UnsafeBadge()
                SupportedCategoryBadgeRow(
                    categories = supportedCategories,
                    overflowIndicatorColor = colors.containerColor,
                )
            }
        },
        trailingContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isUnsafe) {
                    QuestionMarkButton(onClick = onShowUnsafeReason)
                }

                Crossfade(lockStatus) { targetLockStatus ->
                    when (targetLockStatus) {
                        SearchProviderLockStatus.Locked -> LockOpenButton(onClick = onUnlock)
                        else -> Switch(checked = enabled, onCheckedChange = onEnable)
                    }
                }
            }
        },
        colors = colors,
    )
}

@Composable
private fun LockStatusIcon(lockStatus: SearchProviderLockStatus, modifier: Modifier = Modifier) {
    Crossfade(modifier = modifier, targetState = lockStatus) { status ->
        when (status) {
            SearchProviderLockStatus.Locked -> Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(R.drawable.ic_lock),
                contentDescription = null,
                tint = ExtendedTheme.colorScheme.warning.color,
            )

            SearchProviderLockStatus.Unlocked -> Icon(
                modifier = Modifier.size(20.dp),
                painter = painterResource(R.drawable.ic_lock_open_right),
                contentDescription = null,
                tint = ExtendedTheme.colorScheme.success.color,
            )

            else -> {}
        }
    }
}

@Composable
private fun UnsafeBadge(modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier,
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Icon(
            modifier = Modifier.size(12.dp),
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
        )
        Spacer(Modifier.width(2.dp))
        Text(stringResource(R.string.safety_status_unsafe))
    }
}

@Composable
private fun QuestionMarkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        modifier = modifier,
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_question_mark),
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
private fun SearchProviderListItemPreview() {
    TorrentSearchTheme(darkTheme = false) {
        SearchProviderListItem(
            onClick = {},
            name = "ThePirateBay",
            url = "https://thepiratebay.org",
            supportedCategories = Category.entries.toSet(),
            lockStatus = SearchProviderLockStatus.Locked,
            isUnsafe = true,
            onShowUnsafeReason = {},
            enabled = true,
            onEnable = {},
            onUnlock = {},
        )
    }
}