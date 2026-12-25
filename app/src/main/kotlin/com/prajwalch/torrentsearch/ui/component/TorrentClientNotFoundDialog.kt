package com.prajwalch.torrentsearch.ui.component

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

private val torrentClients = listOf(
    TorrentClient(
        name = R.string.torrent_client_libretorrent,
        isRecommended = true,
        sources = listOf(
            createPlayStoreSource("org.proninyaroslav.libretorrent"),
            createFDroidSource("org.proninyaroslav.libretorrent"),
        )
    ),
    TorrentClient(
        name = R.string.torrent_client_aria2,
        sources = listOf(createFDroidSource("com.gianlu.aria2app"))
    ),
    TorrentClient(
        name = R.string.torrent_client_gopeed,
        sources = listOf(createGithubReleaseSource("GopeedLab", "gopeed"))
    ),
    TorrentClient(
        name = R.string.torrent_client_pikatorrent,
        sources = listOf(
            createPlayStoreSource("com.pikatorrent.PikaTorrent"),
            createGithubReleaseSource("G-Ray", "pikatorrent"),
        )
    ),
    TorrentClient(
        name = R.string.torrent_client_torrserve,
        sources = listOf(createFDroidSource("ru.yourok.torrserve")),
    ),
    TorrentClient(
        name = R.string.torrent_client_torrent_player,
        sources = listOf(createFDroidSource("webtor.app")),
    )
)

private data class TorrentClient(
    @StringRes val name: Int,
    val isRecommended: Boolean = false,
    val sources: List<Source> = emptyList(),
)

private data class Source(
    @DrawableRes val logo: Int,
    val url: String,
)

@Composable
fun TorrentClientNotFoundDialog(
    onConfirmation: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        modifier = modifier,
        onDismissRequest = onConfirmation,
        confirmButton = {
            TextButton(onClick = onConfirmation) {
                Text(stringResource(R.string.button_done))
            }
        },
        icon = {
            Icon(
                painter = painterResource(R.drawable.ic_info),
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.torrent_client_not_found_title)) },
        text = { DialogContent() },
    )
}

@Composable
private fun DialogContent(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraLarge),
    ) {
        Text(stringResource(R.string.torrent_client_not_found_content))

        LazyColumn(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            itemsIndexed(items = torrentClients) { index, client ->
                TorrentClientListItem(
                    client = client,
                    shapes = ListItemDefaults.segmentedShapes(index, torrentClients.size),
                )
            }
        }
    }
}

@Composable
private fun TorrentClientListItem(
    client: TorrentClient,
    modifier: Modifier = Modifier,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
) {
    val colorScheme = MaterialTheme.colorScheme
    val primaryColors = ListItemDefaults.colors(
        containerColor = colorScheme.primaryContainer,
        headlineColor = colorScheme.onPrimaryContainer,
        supportingColor = colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
        trailingIconColor = colorScheme.onPrimaryContainer,
    )
    val secondaryColors = ListItemDefaults.colors(
        containerColor = colorScheme.secondaryContainer,
        headlineColor = colorScheme.onSecondaryContainer,
        trailingIconColor = colorScheme.onSecondaryContainer,
    )

    SegmentedListItem(
        modifier = modifier.height(60.dp),
        shapes = shapes,
        content = {
            Text(
                text = stringResource(client.name),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        trailingContent = { TorrentClientSourceRow(sources = client.sources) },
        supportingContent = {
            if (client.isRecommended) {
                Text(
                    text = stringResource(R.string.torrent_client_not_found_recommended_client_hint),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        },
        colors = if (client.isRecommended) primaryColors else secondaryColors,
    )
}

@Composable
private fun TorrentClientSourceRow(sources: List<Source>, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        sources.forEach {
            IconButton(onClick = { uriHandler.openUri(it.url) }) {
                Icon(
                    painter = painterResource(it.logo),
                    contentDescription = null,
                )
            }
        }
    }
}

private fun createFDroidSource(packageId: String): Source {
    return Source(
        logo = R.drawable.fdroid,
        url = "https://f-droid.org/en/packages/$packageId",
    )
}

private fun createGithubReleaseSource(username: String, repo: String): Source {
    return Source(
        logo = R.drawable.github,
        url = "https://github.com/$username/$repo/releases",
    )
}

private fun createPlayStoreSource(packageId: String): Source {
    return Source(
        logo = R.drawable.googleplay,
        url = "https://play.google.com/store/apps/details?id=$packageId"
    )
}