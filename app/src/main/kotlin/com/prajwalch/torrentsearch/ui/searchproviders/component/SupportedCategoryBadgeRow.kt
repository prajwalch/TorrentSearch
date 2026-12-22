package com.prajwalch.torrentsearch.ui.searchproviders.component

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.ui.categoryStringResource
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@Composable
fun SupportedCategoryBadgeRow(
    categories: Set<Category>,
    overflowIndicatorColor: Color,
    modifier: Modifier = Modifier,
) {
    val hasOverflowed = categories.size > 5
    val fadeOutWidth = 50.dp
    val fadeOutGradient = Brush.horizontalGradient(
        colors = listOf(Color.Transparent, overflowIndicatorColor),
    )

    // TODO: For maximum flexibility, use WindowSizeClass.
    val currentOrientation = LocalConfiguration.current.orientation
    val isPortraitMode = currentOrientation == Configuration.ORIENTATION_PORTRAIT
    val showFadeOut = isPortraitMode && hasOverflowed

    Box(modifier = modifier.height(IntrinsicSize.Max)) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            categories.forEach { category ->
                Badge(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                ) {
                    Text(categoryStringResource(category))
                }
            }

            if (showFadeOut) {
                Spacer(Modifier.width(fadeOutWidth))
            }
        }

        if (showFadeOut) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .width(fadeOutWidth)
                    .fillMaxHeight()
                    .background(fadeOutGradient),
            )
        }
    }
}