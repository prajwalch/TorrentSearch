package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ListItemDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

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
            TorznabProviderListItem(
                modifier = Modifier.animateItem(),
                onClick = { onEnableProvider(provider.id, !provider.isEnabled) },
                name = provider.name,
                url = provider.url,
                supportedCategories = provider.supportedCategories,
                enabled = provider.isEnabled,
                onEnable = { enable -> onEnableProvider(provider.id, enable) },
                onEditConfig = { onEditConfig(provider.id) },
                onDelete = { onDeleteConfig(provider.id) },
                shapes = ListItemDefaults.segmentedShapes(index, items.size),
            )
        }
    }
}