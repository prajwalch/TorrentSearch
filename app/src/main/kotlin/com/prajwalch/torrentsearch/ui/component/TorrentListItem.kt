package com.prajwalch.torrentsearch.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.extension.toRelativeTimeSpanString
import com.prajwalch.torrentsearch.ui.iconResId
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme
import com.prajwalch.torrentsearch.ui.theme.TorrentSearchTheme

import java.time.Instant

private object TorrentListItemDefaults {
    val TorrentNameTextStyle: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)

    val MetadataTextStyle: TextStyle
        @Composable
        @ReadOnlyComposable
        get() = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium)

    val MetadataIconSize: Dp = 16.dp

    @Composable
    fun shapes(): ListItemShapes =
        ListItemDefaults.shapes(
            shape = MaterialTheme.shapes.large,
            selectedShape = MaterialTheme.shapes.large,
            pressedShape = MaterialTheme.shapes.large,
            focusedShape = MaterialTheme.shapes.large,
            hoveredShape = MaterialTheme.shapes.large,
            draggedShape = MaterialTheme.shapes.large,
        )

    @Composable
    fun colors(): ListItemColors =
        ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainer)

    @Composable
    fun MetadataIcon(
        @DrawableRes iconResId: Int,
        modifier: Modifier = Modifier,
        contentDescription: String? = null,
    ) {
        Icon(
            modifier = modifier.size(MetadataIconSize),
            painter = painterResource(iconResId),
            contentDescription = contentDescription,
        )
    }
}

@Composable
fun TorrentListItem(
    onClick: () -> Unit,
    name: String,
    size: String?,
    seeders: UInt?,
    peers: UInt?,
    uploadDate: Instant?,
    category: Category?,
    providerName: String,
    isNSFW: Boolean,
    modifier: Modifier = Modifier,
    shapes: ListItemShapes = TorrentListItemDefaults.shapes(),
    colors: ListItemColors = TorrentListItemDefaults.colors(),
) {
    ListItem(
        modifier = modifier,
        onClick = onClick,
        content = {
            Text(
                text = name,
                overflow = TextOverflow.Ellipsis,
                maxLines = 3,
                style = TorrentListItemDefaults.TorrentNameTextStyle,
            )
        },
        leadingContent = {
            Icon(
                painter = painterResource(category.iconResId()),
                contentDescription = null,
            )
        },
        overlineContent = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.small),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    uploadDate?.let { Text(it.toRelativeTimeSpanString()) }
                    if (isNSFW) NSFWBadge()
                }

                Text(providerName)
            }
        },
        supportingContent = {
            TorrentMetadataRow(
                size = size,
                seeders = seeders,
                peers = peers,
            )
        },
        shapes = shapes,
        colors = colors,
    )
}

@Composable
fun TorrentMetadataRow(
    size: String?,
    seeders: UInt?,
    peers: UInt?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        size?.let {
            TorrentMetadata(content = { Text(it) })
        }

        seeders?.let {
            if (size != null) {
                MetadataSeparator()
            }

            TorrentMetadata(
                icon = { TorrentListItemDefaults.MetadataIcon(R.drawable.ic_upload) },
                content = { Text(it.toString()) },
                color = ExtendedTheme.colorScheme.success.color,
            )
        }

        peers?.let {
            if (size != null || seeders != null) {
                MetadataSeparator()
            }

            TorrentMetadata(
                icon = { TorrentListItemDefaults.MetadataIcon(R.drawable.ic_download) },
                content = { Text(it.toString()) },
            )
        }
    }
}

@Composable
private fun TorrentMetadata(
    content: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
    color: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    textStyle: TextStyle = TorrentListItemDefaults.MetadataTextStyle,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CompositionLocalProvider(LocalContentColor provides color) {
            icon?.invoke()
            ProvideTextStyle(value = textStyle, content = content)
        }
    }
}

@Composable
private fun MetadataSeparator(modifier: Modifier = Modifier) {
    Text(
        modifier = modifier,
        text = "\u2022",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Preview
@Composable
private fun TorrentListItemDarkPreview() {
    TorrentSearchTheme(darkTheme = true) {
        TorrentListItem(
            onClick = {},
            name = "Sinners.2025.1080p [Yts] [H.265]",
            size = "2.1 GB",
            seeders = 200u,
            peers = 200u,
            uploadDate = Instant.now(),
            category = Category.Movies,
            providerName = "ProviderName",
            isNSFW = true,
        )
    }
}

@Preview
@Composable
private fun TorrentListItemLightPreview() {
    TorrentSearchTheme {
        TorrentListItem(
            onClick = {},
            name = "Sinners.2025.1080p [Yts] [H.265]",
            size = "2.1 GB",
            seeders = 200u,
            peers = 200u,
            uploadDate = Instant.now(),
            category = Category.Movies,
            providerName = "ProviderName",
            isNSFW = true,
        )
    }
}