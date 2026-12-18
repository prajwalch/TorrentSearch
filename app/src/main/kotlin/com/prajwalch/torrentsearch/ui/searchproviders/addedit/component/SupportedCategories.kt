package com.prajwalch.torrentsearch.ui.searchproviders.addedit.component

import androidx.compose.foundation.layout.FlexBox
import androidx.compose.foundation.layout.FlexDirection
import androidx.compose.foundation.layout.FlexWrap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@Composable
fun SupportedCategories(
    supportedCategories: Set<Category>,
    onToggleCategorySelection: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    val allCategories = remember {
        Category.entries.filterNot { it == Category.All }
    }

    FlexBox(
        modifier = modifier,
        config = {
            direction(FlexDirection.Row)
            wrap(FlexWrap.Wrap)
            columnGap(ExtendedTheme.spaces.small)
        },
    ) {
        for (category in allCategories) {
            CategoryInputChip(
                category = category,
                selected = category in supportedCategories,
                onClick = { onToggleCategorySelection(category) },
            )
        }
    }
}