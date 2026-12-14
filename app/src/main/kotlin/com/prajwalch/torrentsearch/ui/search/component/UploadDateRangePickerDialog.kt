package com.prajwalch.torrentsearch.ui.search.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.ui.search.TorrentFilter
import com.prajwalch.torrentsearch.ui.theme.spaces

@Composable
fun UploadDateRangePickerDialog(
    onDismiss: () -> Unit,
    onConfirm: (TorrentFilter.UploadDate.CustomRange) -> Unit,
    modifier: Modifier = Modifier,
) {
    val dateRangePickerState = rememberDateRangePickerState()
    val enableConfirmButton by remember {
        derivedStateOf {
            dateRangePickerState.selectedStartDateMillis != null &&
                    dateRangePickerState.selectedEndDateMillis != null
        }
    }
    val confirmIfNotNull = {
        val startDate = dateRangePickerState.selectedStartDateMillis
        val endDate = dateRangePickerState.selectedEndDateMillis

        if (startDate != null && endDate != null) {
            onConfirm(TorrentFilter.UploadDate.CustomRange(startDate, endDate))
        }
    }

    DatePickerDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = confirmIfNotNull,
                enabled = enableConfirmButton,
            ) {
                Text(stringResource(R.string.button_done))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.button_cancel))
            }
        },
    ) {
        DateRangePicker(
            modifier = Modifier.fillMaxWidth(),
            state = dateRangePickerState,
            title = {
                Text(
                    modifier = Modifier.padding(MaterialTheme.spaces.large),
                    text = stringResource(R.string.search_filter_upload_date_range_title),
                )
            },
            showModeToggle = true,
        )
    }
}