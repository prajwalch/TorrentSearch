package com.prajwalch.torrentsearch.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme
import com.prajwalch.torrentsearch.ui.theme.TorrentSearchTheme

object ContentStateDefaults {
    val TitleTextStyle: TextStyle
        @Composable get() = MaterialTheme.typography.titleLargeEmphasized

    val DescriptionTextStyle: TextStyle
        @Composable get() = MaterialTheme.typography.bodyMedium

    @OptIn(ExperimentalMaterial3ExpressiveApi::class)
    @Composable
    fun LeadingIcon(
        painter: Painter,
        contentDescription: String?,
        modifier: Modifier = Modifier,
        containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
        tint: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    ) {
        Surface(
            shape = MaterialShapes.SoftBurst.toShape(),
            color = containerColor,
            contentColor = tint,
        ) {
            Box(
                modifier = Modifier.padding(ExtendedTheme.spaces.extraLarge),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    modifier = modifier.size(40.dp),
                    painter = painter,
                    contentDescription = contentDescription,
                )
            }
        }
    }
}

@Composable
fun ContentState(
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    icon: @Composable (() -> Unit)? = null,
    description: @Composable (() -> Unit)? = null,
    primaryButton: @Composable (() -> Unit)? = null,
    secondaryButton: @Composable (() -> Unit)? = null,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(
            space = ExtendedTheme.spaces.large,
            alignment = Alignment.CenterVertically,
        ),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        icon?.invoke()

        Column(
            verticalArrangement = Arrangement.spacedBy(
                space = ExtendedTheme.spaces.extraSmall,
                alignment = Alignment.CenterVertically,
            ),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            CompositionLocalProvider(
                value = LocalTextStyle provides ContentStateDefaults.TitleTextStyle,
                content = title,
            )
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
                LocalTextStyle provides ContentStateDefaults.DescriptionTextStyle,
            ) {
                description?.invoke()
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(
                space = ExtendedTheme.spaces.small,
                alignment = Alignment.CenterHorizontally
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            secondaryButton?.invoke()
            primaryButton?.invoke()
        }
    }
}

@Preview
@Composable
private fun LeadingIconPreview() {
    TorrentSearchTheme {
        ContentStateDefaults.LeadingIcon(
            painter = painterResource(R.drawable.ic_bookmarks),
            contentDescription = null,
        )
    }
}