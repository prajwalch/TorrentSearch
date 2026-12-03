package com.prajwalch.torrentsearch.ui.searchhistory.component

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.ui.component.ContentState
import com.prajwalch.torrentsearch.ui.component.ContentStateDefaults.LeadingIcon

@Composable
fun EmptySearchHistoryState(modifier: Modifier = Modifier) {
    ContentState(
        modifier = modifier,
        icon = {
            LeadingIcon(
                painter = painterResource(R.drawable.ic_history),
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.search_history_empty_message)) },
    )
}