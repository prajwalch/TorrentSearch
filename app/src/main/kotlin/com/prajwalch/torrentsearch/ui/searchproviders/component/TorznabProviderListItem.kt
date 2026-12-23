package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.component.RoundedDropdownMenu
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme
import com.prajwalch.torrentsearch.ui.theme.TorrentSearchTheme

@Composable
fun TorznabProviderListItem(
    name: String,
    url: String,
    supportedCategories: Set<Category>,
    isEnabled: Boolean,
    onEnable: (Boolean) -> Unit,
    onEditConfig: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
) {
    var showOverflowMenu by rememberSaveable { mutableStateOf(false) }

    SegmentedListItem(
        modifier = modifier,
        onClick = { onEnable(!isEnabled) },
        content = { Text(name) },
        supportingContent = {
            Column(verticalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall)) {
                Text(text = url, maxLines = 2, overflow = TextOverflow.Ellipsis)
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
                Switch(checked = isEnabled, onCheckedChange = onEnable)

                Box {
                    IconButton(onClick = { showOverflowMenu = true }) {
                        Icon(
                            painter = painterResource(R.drawable.ic_more_vert),
                            contentDescription = null,
                        )
                    }
                    OverflowMenu(
                        expanded = showOverflowMenu,
                        onDismiss = { showOverflowMenu = false },
                        onEditConfiguration = onEditConfig,
                        onDelete = onDelete,
                    )
                }
            }
        },
        shapes = shapes,
        colors = colors,
    )
}

@Composable
private fun OverflowMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    onEditConfiguration: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RoundedDropdownMenu(
        modifier = modifier,
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        DropdownMenuItem(
            onClick = onEditConfiguration,
            leadingIcon = {
                Icon(
                    modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                    painter = painterResource(R.drawable.ic_edit),
                    contentDescription = null,
                )
            },
            text = { Text(stringResource(R.string.search_providers_list_action_edit)) },
        )
        DropdownMenuItem(
            onClick = onDelete,
            leadingIcon = {
                Icon(
                    modifier = Modifier.size(MenuDefaults.LeadingIconSize),
                    painter = painterResource(R.drawable.ic_delete),
                    contentDescription = null,
                )
            },
            text = { Text(stringResource(R.string.search_providers_list_action_delete)) },
            colors = MenuDefaults.itemColors(
                textColor = MaterialTheme.colorScheme.error,
                leadingIconColor = MaterialTheme.colorScheme.error,
            ),
        )
    }
}

@Preview
@Composable
private fun TorznabProviderListItemPreview() {
    TorrentSearchTheme(darkTheme = false) {
        TorznabProviderListItem(
            name = "ThePirateBay - Jackett",
            url = "http://192.168.1.1:9117/api/v2.0/indexers/thepiratebay/results/api",
            supportedCategories = Category.entries.toSet(),
            isEnabled = true,
            onEnable = {},
            onEditConfig = {},
            onDelete = {},
        )
    }
}