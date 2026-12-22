package com.prajwalch.torrentsearch.ui.component

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.SortCriteria
import com.prajwalch.torrentsearch.domain.model.SortOrder
import com.prajwalch.torrentsearch.ui.sortCriteriaStringResource
import com.prajwalch.torrentsearch.ui.sortOrderStringResource
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@Composable
fun SortDropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    currentCriteria: SortCriteria,
    onChangeCriteria: (SortCriteria) -> Unit,
    currentOrder: SortOrder,
    onChangeOrder: (SortOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val checkIcon: @Composable () -> Unit = @Composable {
        Icon(
            modifier = Modifier.size(MenuDefaults.TrailingIconSize),
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
        )
    }

    RoundedDropdownMenu(
        modifier = modifier,
        expanded = expanded,
        onDismissRequest = onDismissRequest,
    ) {
        for (criteria in SortCriteria.entries) {
            DropdownMenuItem(
                text = { Text(text = sortCriteriaStringResource(criteria)) },
                onClick = { onChangeCriteria(criteria) },
                trailingIcon = { if (criteria == currentCriteria) checkIcon() },
            )
        }

        Spacer(Modifier.height(ExtendedTheme.spaces.small))
        HorizontalDivider()
        Spacer(Modifier.height(ExtendedTheme.spaces.small))

        for (order in SortOrder.entries) {
            DropdownMenuItem(
                text = { Text(text = sortOrderStringResource(order)) },
                onClick = { onChangeOrder(order) },
                trailingIcon = { if (order == currentOrder) checkIcon() },
            )
        }
    }
}