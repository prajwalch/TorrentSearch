package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.domain.model.SearchProviderLockStatus
import com.prajwalch.torrentsearch.domain.model.SearchProviderSafety
import com.prajwalch.torrentsearch.domain.model.TorznabSearchProviderInfo
import com.prajwalch.torrentsearch.provider.SearchProviderId

@Composable
fun TorznabProviderList(
    items: List<TorznabSearchProviderInfo>,
    onEnableProvider: (SearchProviderId, Boolean) -> Unit,
    onEditConfig: (SearchProviderId) -> Unit,
    onDeleteConfig: (SearchProviderId) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(0.dp),
) {
    LazyColumn(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        contentPadding = contentPadding,
    ) {
        itemsIndexed(items = items, key = { _, provider -> provider.id }) { index, provider ->
            var showContextMenu by rememberSaveable { mutableStateOf(false) }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateItem(),
            ) {
                SearchProviderListItem(
                    onClick = { onEnableProvider(provider.id, !provider.isEnabled) },
                    onLongClick = { showContextMenu = true },
                    name = provider.name,
                    url = provider.url,
                    supportedCategories = provider.supportedCategories,
                    safety = SearchProviderSafety.Safe,
                    lockStatus = SearchProviderLockStatus.Open,
                    enabled = provider.isEnabled,
                    onEnable = { enable -> onEnableProvider(provider.id, enable) },
                    onUnlock = {},
                    onShowUnsafeReason = {},
                    shapes = ListItemDefaults.segmentedShapes(index, items.size),
                    colors = ListItemDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                )
                TorznabContextMenu(
                    expanded = showContextMenu,
                    onDismiss = { showContextMenu = false },
                    onEditConfiguration = {
                        onEditConfig(provider.id)
                        showContextMenu = false
                    },
                    onDelete = {
                        onDeleteConfig(provider.id)
                        showContextMenu = false
                    },
                )
            }
        }
    }
}