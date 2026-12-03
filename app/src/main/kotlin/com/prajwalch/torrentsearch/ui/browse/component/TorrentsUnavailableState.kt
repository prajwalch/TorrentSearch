package com.prajwalch.torrentsearch.ui.browse.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.ui.component.ContentState
import com.prajwalch.torrentsearch.ui.component.ContentStateDefaults

@Composable
fun TorrentsUnavailableState(
    onNavigateToProviders: () -> Unit,
    onTryAgain: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ContentState(
        modifier = modifier,
        icon = {
            ContentStateDefaults.LeadingIcon(
                painter = painterResource(R.drawable.ic_cloud_off),
                contentDescription = null,
            )
        },
        title = { Text(stringResource(R.string.browse_state_unavailable_title)) },
        description = {
            Text(
                text = stringResource(R.string.browse_state_unavailable_description),
                textAlign = TextAlign.Center,
            )
        },
        primaryButton = {
            FilledTonalButton(
                onClick = onNavigateToProviders,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                    painter = painterResource(R.drawable.ic_settings),
                    contentDescription = null,
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.browse_button_go_to_providers))
            }
        },
        secondaryButton = {
            OutlinedButton(
                onClick = onTryAgain,
                contentPadding = ButtonDefaults.ButtonWithIconContentPadding,
            ) {
                Icon(
                    modifier = Modifier.size(ButtonDefaults.IconSize),
                    painter = painterResource(R.drawable.ic_refresh),
                    contentDescription = null,
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.browse_button_try_again))
            }
        },
    )
}