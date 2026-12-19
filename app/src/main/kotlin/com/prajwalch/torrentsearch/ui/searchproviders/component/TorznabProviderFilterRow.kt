package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.categoryStringResource
import com.prajwalch.torrentsearch.ui.component.CategoryDropdownMenu
import com.prajwalch.torrentsearch.ui.iconResId

@Composable
fun TorznabProviderFilterRow(
    category: Category,
    onCategorySelect: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCategoryDropdownMenu by rememberSaveable(category) { mutableStateOf(false) }

    Box(modifier = modifier) {
        CategoryFilterChip(
            category = category,
            onClick = { showCategoryDropdownMenu = true },
        )
        CategoryDropdownMenu(
            expanded = showCategoryDropdownMenu,
            onDismiss = { showCategoryDropdownMenu = false },
            categories = Category.entries,
            selectedCategory = category,
            onCategorySelect = onCategorySelect,
        )
    }
}

@Composable
private fun CategoryFilterChip(
    category: Category,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelected = category != Category.All
    val label = if (isSelected) {
        categoryStringResource(category)
    } else {
        stringResource(R.string.search_providers_chip_category)
    }

    FilterChip(
        modifier = modifier,
        selected = isSelected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                modifier = Modifier.size(FilterChipDefaults.IconSize),
                painter = painterResource(category.iconResId()),
                contentDescription = null,
            )
        },
        label = { Text(label) },
        trailingIcon = {
            Icon(
                modifier = modifier.size(FilterChipDefaults.IconSize),
                painter = painterResource(R.drawable.ic_keyboard_arrow_down),
                contentDescription = null,
            )
        },
        shapes = FilterChipDefaults.shapes(),
    )
}