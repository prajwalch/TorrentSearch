package com.prajwalch.torrentsearch.ui.searchproviders.component

import android.content.res.Configuration
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Badge
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.SearchProviderLockStatus
import com.prajwalch.torrentsearch.domain.model.SearchProviderSafety
import com.prajwalch.torrentsearch.domain.model.isUnsafe
import com.prajwalch.torrentsearch.ui.categoryStringResource
import com.prajwalch.torrentsearch.ui.component.TextUrl
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@Composable
fun SearchProviderListItem(
    onClick: () -> Unit,
    name: String,
    url: String,
    supportedCategories: Set<Category>,
    safety: SearchProviderSafety,
    lockStatus: SearchProviderLockStatus,
    enabled: Boolean,
    onEnable: (Boolean) -> Unit,
    onUnlock: () -> Unit,
    onShowUnsafeReason: (resId: Int) -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    shapes: ListItemShapes = ListItemDefaults.shapes(),
    colors: ListItemColors = ListItemDefaults.segmentedColors(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    ),
) {
    SegmentedListItem(
        modifier = modifier,
        shapes = shapes,
        onClick = onClick,
        onLongClick = onLongClick,
        content = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(name)
                LockStatusIcon(lockStatus)
            }
        },
        supportingContent = {
            Column(verticalArrangement = Arrangement.Center) {
                HomepageUrl(url)
                SupportedCategories(
                    categories = supportedCategories,
                    containerColor = colors.containerColor,
                )
                if (safety.isUnsafe()) UnsafeBadge()
            }
        },
        trailingContent = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (safety is SearchProviderSafety.Unsafe) {
                    QuestionMarkButton(onClick = { onShowUnsafeReason(safety.reason) })
                }

                Crossfade(lockStatus) { targetLockStatus ->
                    when (targetLockStatus) {
                        SearchProviderLockStatus.Locked -> LockOpenButton(onClick = onUnlock)
                        else -> Switch(checked = enabled, onCheckedChange = onEnable)
                    }
                }
            }
        },
        colors = colors,
    )
}

@Composable
private fun LockStatusIcon(lockStatus: SearchProviderLockStatus, modifier: Modifier = Modifier) {
    Crossfade(modifier = modifier, targetState = lockStatus) { status ->
        when (status) {
            SearchProviderLockStatus.Locked -> Icon(
                painter = painterResource(R.drawable.ic_shield_lock),
                contentDescription = null,
                tint = ExtendedTheme.colorScheme.warning.color,
            )

            SearchProviderLockStatus.Unlocked -> Icon(
                painter = painterResource(R.drawable.ic_shield_checked),
                contentDescription = null,
                tint = ExtendedTheme.colorScheme.success.color,
            )

            else -> {}
        }
    }
}

@Composable
private fun HomepageUrl(url: String, modifier: Modifier = Modifier) {
    val uriHandler = LocalUriHandler.current
    val isHttps = remember(url) { url.startsWith("https://") }

    if (isHttps) {
        TextUrl(
            modifier = modifier,
            text = remember(url) { url.removePrefix("https://") },
            onClick = { uriHandler.openUri(url) },
        )
    } else {
        Text(
            modifier = modifier,
            text = url,
            overflow = TextOverflow.Ellipsis,
            maxLines = 1,
        )
    }
}

@Composable
private fun SupportedCategories(
    categories: Set<Category>,
    containerColor: Color,
    modifier: Modifier = Modifier,
) {
    val hasOverflowed = categories.size > 5
    val fadeOutWidth = 50.dp
    val fadeOutGradient = Brush.horizontalGradient(
        colors = listOf(Color.Transparent, containerColor),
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
            categories.forEachIndexed { index, category ->
                Text(categoryStringResource(category))

                if (index != (categories.size - 1))
                    Text(
                        text = "\u2022",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

@Composable
private fun UnsafeBadge(modifier: Modifier = Modifier) {
    Badge(
        modifier = modifier,
        containerColor = ExtendedTheme.colorScheme.warning.colorContainer,
        contentColor = ExtendedTheme.colorScheme.warning.onColorContainer,
    ) {
        Icon(
            modifier = Modifier.size(12.dp),
            painter = painterResource(R.drawable.ic_warning),
            contentDescription = null,
        )
        Spacer(Modifier.width(ExtendedTheme.spaces.extraSmall))
        Text(stringResource(R.string.safety_status_unsafe))
    }
}

@Composable
private fun QuestionMarkButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    FilledTonalIconButton(
        modifier = modifier,
        onClick = onClick,
        colors = IconButtonDefaults.iconButtonColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
        ),
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_question_mark),
            contentDescription = null,
        )
    }
}

@Composable
private fun LockOpenButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    FilledTonalIconButton(modifier = modifier, onClick = onClick) {
        Icon(
            painter = painterResource(R.drawable.ic_lock_open),
            contentDescription = null,
        )
    }
}

@Preview
@Composable
private fun SearchProviderListItemPreview() {
    SearchProviderListItem(
        onClick = {},
        name = "ThePirateBay",
        url = "https://thepiratebay.org",
        supportedCategories = Category.entries.toSet(),
        safety = SearchProviderSafety.Unsafe(R.string.tpb_unsafe_reason),
        lockStatus = SearchProviderLockStatus.Open,
        enabled = true,
        onEnable = {},
        onUnlock = {},
        onShowUnsafeReason = {},
    )
}