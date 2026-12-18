package com.prajwalch.torrentsearch.ui.search.component

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexDirection
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.ui.search.TorrentFilter
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadDateFilterBottomSheet(
    onDismiss: () -> Unit,
    selectedDate: TorrentFilter.UploadDate,
    onDateSelected: (TorrentFilter.UploadDate) -> Unit,
    onCustomRangeClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(modifier = modifier, onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .padding(horizontal = ExtendedTheme.spaces.large)
                .padding(bottom = ExtendedTheme.spaces.large)
                .animateContentSize(),
            verticalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.large)
        ) {
            Text(
                text = stringResource(R.string.search_filter_upload_date_title),
                style = MaterialTheme.typography.titleMedium,
            )

            UploadDateChipRow(
                selectedDate = selectedDate,
                onDateSelected = onDateSelected,
            )

            OutlinedButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = onCustomRangeClick,
            ) {
                Text(stringResource(R.string.search_button_custom_range))
            }
        }
    }
}

@Composable
private fun UploadDateChipRow(
    selectedDate: TorrentFilter.UploadDate,
    onDateSelected: (TorrentFilter.UploadDate.Predefined) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlexBox(
        modifier = modifier,
        config = {
            direction(FlexDirection.Row)
            wrap(FlexWrap.Wrap)
            columnGap(ExtendedTheme.spaces.small)
        },
    ) {
        TorrentFilter.UploadDate.Predefined.entries.forEach {
            FilterChip(
                onClick = { onDateSelected(it) },
                selected = it == selectedDate,
                leadingIcon = {
                    Icon(
                        modifier = Modifier.size(FilterChipDefaults.IconSize),
                        painter = it.chipLeadingIcon(),
                        contentDescription = null,
                    )
                },
                label = { Text(it.chipLabel()) },
                shapes = FilterChipDefaults.shapes(),
            )
        }

        AnimatedContent(selectedDate) { targetState ->
            if (targetState is TorrentFilter.UploadDate.CustomRange) {
                InputChip(
                    modifier = Modifier.animateEnterExit(),
                    onClick = { onDateSelected(TorrentFilter.UploadDate.Predefined.AnyTime) },
                    selected = true,
                    label = { Text(targetState.chipLabel()) },
                    leadingIcon = {
                        Icon(
                            modifier = Modifier.size(InputChipDefaults.IconSize),
                            painter = targetState.chipLeadingIcon(),
                            contentDescription = null,
                        )
                    },
                    trailingIcon = {
                        Icon(
                            modifier = Modifier.size(InputChipDefaults.IconSize),
                            painter = painterResource(R.drawable.ic_close),
                            contentDescription = null,
                        )
                    },
                    shapes = InputChipDefaults.shapes(),
                )
            }
        }
    }
}

@Composable
@ReadOnlyComposable
private fun TorrentFilter.UploadDate.chipLabel(): String {
    val stringResId = when (this) {
        TorrentFilter.UploadDate.Predefined.AnyTime -> R.string.search_filter_upload_date_any_time
        TorrentFilter.UploadDate.Predefined.Today -> R.string.search_filter_upload_date_today
        TorrentFilter.UploadDate.Predefined.Yesterday -> R.string.search_filter_upload_date_yesterday
        TorrentFilter.UploadDate.Predefined.LastWeek -> R.string.search_filter_upload_date_last_week
        TorrentFilter.UploadDate.Predefined.LastMonth -> R.string.search_filter_upload_date_last_month
        TorrentFilter.UploadDate.Predefined.LastYear -> R.string.search_filter_upload_date_last_year
        is TorrentFilter.UploadDate.CustomRange -> return toFormattedString()
    }
    return stringResource(stringResId)
}

@Composable
private fun TorrentFilter.UploadDate.chipLeadingIcon(): Painter {
    val iconResId = when (this) {
        TorrentFilter.UploadDate.Predefined.Today -> R.drawable.ic_today
        is TorrentFilter.UploadDate.CustomRange -> R.drawable.ic_date_range
        else -> R.drawable.ic_calendar_month
    }
    return painterResource(iconResId)
}