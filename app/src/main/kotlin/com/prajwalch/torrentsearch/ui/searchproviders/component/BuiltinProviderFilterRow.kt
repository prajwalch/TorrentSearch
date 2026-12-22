package com.prajwalch.torrentsearch.ui.searchproviders.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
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
import com.prajwalch.torrentsearch.ui.component.RoundedDropdownMenu
import com.prajwalch.torrentsearch.ui.iconResId
import com.prajwalch.torrentsearch.ui.searchproviders.BuiltinProviderFilter
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@Composable
fun BuiltinProviderFilterRow(
    category: Category,
    onCategorySelect: (Category) -> Unit,
    lock: BuiltinProviderFilter.Lock?,
    onLockSelect: (BuiltinProviderFilter.Lock) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showCategoryDropdownMenu by rememberSaveable(category) { mutableStateOf(false) }
    var showLockDropdownMenu by rememberSaveable(lock) { mutableStateOf(false) }

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.small),
    ) {
        Box {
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

        Box {
            LockFilterChip(
                lock = lock,
                onClick = { showLockDropdownMenu = true },
            )
            LockDropdownMenu(
                expanded = showLockDropdownMenu,
                onDismiss = { showLockDropdownMenu = false },
                selectedLock = lock,
                onLockSelect = onLockSelect,
            )
        }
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

@Composable
private fun LockFilterChip(
    lock: BuiltinProviderFilter.Lock?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isSelected = lock != null
    val label = if (isSelected) {
        lock.displayName()
    } else {
        stringResource(R.string.search_providers_chip_protection)
    }
    val leadingIconResId = lock.iconResId()

    FilterChip(
        modifier = modifier,
        selected = isSelected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                modifier = Modifier.size(FilterChipDefaults.IconSize),
                painter = painterResource(leadingIconResId),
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

@Composable
private fun BuiltinProviderFilter.Lock.displayName(): String {
    val resId = when (this) {
        BuiltinProviderFilter.Lock.All -> R.string.search_providers_protection_protected
        BuiltinProviderFilter.Lock.Locked -> R.string.search_providers_protection_locked
        BuiltinProviderFilter.Lock.Unlocked -> R.string.search_providers_protection_unlocked
    }

    return stringResource(resId)
}

@DrawableRes
@Composable
private fun BuiltinProviderFilter.Lock?.iconResId(): Int = when (this) {
    BuiltinProviderFilter.Lock.All -> R.drawable.ic_shield
    BuiltinProviderFilter.Lock.Locked -> R.drawable.ic_shield_lock
    BuiltinProviderFilter.Lock.Unlocked -> R.drawable.ic_shield_checked
    null -> R.drawable.ic_shield
}

@Composable
private fun LockDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    selectedLock: BuiltinProviderFilter.Lock?,
    onLockSelect: (BuiltinProviderFilter.Lock) -> Unit,
    modifier: Modifier = Modifier,
) {
    RoundedDropdownMenu(
        modifier = modifier,
        expanded = expanded,
        onDismissRequest = onDismiss,
    ) {
        BuiltinProviderFilter.Lock.entries.forEach {
            DropdownMenuItem(
                text = { Text(it.name) },
                onClick = { onLockSelect(it) },
                trailingIcon = {
                    if (it == selectedLock) {
                        Icon(
                            modifier = Modifier.size(MenuDefaults.TrailingIconSize),
                            painter = painterResource(R.drawable.ic_check),
                            contentDescription = null,
                        )
                    }
                },
            )
        }
    }
}