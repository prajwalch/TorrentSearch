package com.prajwalch.torrentsearch.ui.component

import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.categoryStringResource

@Composable
fun CategoryDropdownMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    categories: List<Category>,
    selectedCategory: Category?,
    onCategorySelect: (Category) -> Unit,
    modifier: Modifier = Modifier,
) {
    RoundedDropdownMenu(
        modifier = modifier,
        expanded = expanded,
        onDismissRequest = onDismiss
    ) {
        categories.forEach {
            DropdownMenuItem(
                onClick = { onCategorySelect(it) },
                text = { Text(text = categoryStringResource(it)) },
                trailingIcon = {
                    if (it == selectedCategory) {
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