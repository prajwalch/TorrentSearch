package com.prajwalch.torrentsearch.ui.torrentdetails.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.categoryStringResource
import com.prajwalch.torrentsearch.ui.extension.toRelativeTimeSpanString
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

import java.time.Instant

@Composable
fun TorrentAdditionalInfoCard(
    uploadDate: Instant?,
    category: Category?,
    provider: String,
    uploader: String?,
    lastChecked: Instant?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        border = BorderStroke(width = 1.0.dp, color = MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(ExtendedTheme.spaces.large),
            verticalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.small),
        ) {
            InfoItem(
                leadingIcon = R.drawable.ic_calendar_month,
                label = stringResource(R.string.torrent_details_label_upload_date),
                content = uploadDate?.toRelativeTimeSpanString()?.let {
                    @Composable { Text(it) }
                },
            )
            InfoItem(
                leadingIcon = R.drawable.ic_category,
                label = stringResource(R.string.torrent_details_label_category),
                content = category?.let {
                    @Composable {
                        Badge(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                            Text(categoryStringResource(it))
                        }
                    }
                },
            )
            InfoItem(
                leadingIcon = R.drawable.ic_hub,
                label = stringResource(R.string.torrent_details_label_provider),
                content = {
                    Badge(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
                        Text(provider)
                    }
                },
            )
            InfoItem(
                leadingIcon = R.drawable.ic_person,
                label = stringResource(R.string.torrent_details_label_uploader),
                content = uploader?.let {
                    @Composable { Text(it) }
                },
            )
            InfoItem(
                leadingIcon = R.drawable.ic_update,
                label = stringResource(R.string.torrent_details_label_last_checked),
                content = lastChecked?.toRelativeTimeSpanString()?.let {
                    @Composable { Text(it) }
                },
            )
        }
    }
}

@Composable
private fun InfoItem(
    @DrawableRes leadingIcon: Int,
    label: String,
    content: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.medium),
    ) {
        Icon(
            modifier = Modifier.size(20.dp),
            painter = painterResource(leadingIcon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
            Text(
                modifier = Modifier.weight(1f),
                text = label,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (content != null) {
                content()
            } else {
                Text(text = "-", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}