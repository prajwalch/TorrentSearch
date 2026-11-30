package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Badge
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.BuiltinSearchProviderInfo
import com.prajwalch.torrentsearch.domain.model.SearchProviderLockStatus
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.ui.theme.spaces

@Composable
fun BuiltinProviderList(
    readyProviders: List<BuiltinSearchProviderInfo>,
    lockedProviders: List<BuiltinSearchProviderInfo>,
    onEnableProvider: (SearchProviderId, Boolean) -> Unit,
    onUnlockProvider: (id: SearchProviderId, solverUrl: String) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        contentPadding = contentPadding,
    ) {
        if (lockedProviders.isNotEmpty()) {
            item {
                GroupLabel(
                    modifier = Modifier.padding(bottom = 6.dp),
                    label = stringResource(R.string.search_providers_group_locked),
                    itemsCount = lockedProviders.size,
                )
            }

            providers(
                items = lockedProviders,
                onEnableProvider = onEnableProvider,
                onUnlockProvider = onUnlockProvider,
            )

            item { Spacer(Modifier.height(MaterialTheme.spaces.medium)) }
        }

        if (readyProviders.isNotEmpty()) {
            item {
                GroupLabel(
                    modifier = Modifier.padding(bottom = 6.dp),
                    label = stringResource(R.string.search_providers_group_ready),
                    itemsCount = readyProviders.size,
                )
            }

            providers(
                items = readyProviders,
                onEnableProvider = onEnableProvider,
                onUnlockProvider = onUnlockProvider,
            )
        }
    }
}

private fun LazyListScope.providers(
    items: List<BuiltinSearchProviderInfo>,
    onEnableProvider: (SearchProviderId, Boolean) -> Unit,
    onUnlockProvider: (id: SearchProviderId, solverUrl: String) -> Unit,
) {
    itemsIndexed(
        items = items,
        key = { _, provider -> provider.id },
    ) { index, provider ->
        var showUnsafeReason by rememberSaveable { mutableStateOf<Int?>(null) }

        showUnsafeReason?.let { reasonResId ->
            SearchProviderUnsafeDetailsDialog(
                onDismissRequest = { showUnsafeReason = null },
                providerName = provider.name,
                url = provider.url,
                unsafeReason = stringResource(reasonResId),
            )
        }

        val onClickHandler: () -> Unit = {
            if (provider.lockStatus == SearchProviderLockStatus.Locked) {
                onUnlockProvider(
                    provider.id,
                    provider.cloudflareSolverUrl ?: provider.url,
                )
            } else {
                onEnableProvider(provider.id, !provider.isEnabled)
            }
        }

        SearchProviderListItem(
            modifier = Modifier.animateItem(),
            onClick = onClickHandler,
            name = provider.name,
            url = provider.url,
            supportedCategories = provider.supportedCategories,
            safety = provider.safety,
            lockStatus = provider.lockStatus,
            enabled = provider.isEnabled,
            onEnable = { enable -> onEnableProvider(provider.id, enable) },
            onUnlock = {
                onUnlockProvider(
                    provider.id,
                    provider.cloudflareSolverUrl ?: provider.url
                )
            },
            onShowUnsafeReason = { reasonResId -> showUnsafeReason = reasonResId },
            shapes = ListItemDefaults.segmentedShapes(index, items.size),
            colors = ListItemDefaults.colors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        )
    }
}

@Composable
private fun GroupLabel(label: String, itemsCount: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.spaces.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
        )

        Badge(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh) {
            Text(itemsCount.toString())
        }
    }
}