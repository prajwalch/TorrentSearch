package com.prajwalch.torrentsearch.ui.torrentdetails.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

import coil3.compose.AsyncImage
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenSingleImagePreviewer(
    onDismiss: () -> Unit,
    imageUrl: String,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )

    ModalBottomSheet(
        modifier = Modifier.fillMaxSize(),
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        dragHandle = {},
    ) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AsyncImage(
                modifier = Modifier.fillMaxSize(),
                model = imageUrl,
                contentDescription = null,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FullscreenMultiImagePreviewer(
    onDismiss: () -> Unit,
    imageUrls: List<String>,
    initialImageIndex: Int,
    modifier: Modifier = Modifier,
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val pagerState = rememberPagerState(
        initialPage = initialImageIndex,
        pageCount = { imageUrls.size },
    )

    ModalBottomSheet(
        modifier = Modifier.fillMaxSize(),
        sheetState = sheetState,
        onDismissRequest = onDismiss,
        dragHandle = {},
    ) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            HorizontalPager(
                modifier = Modifier.fillMaxSize(),
                state = pagerState,
                pageSpacing = ExtendedTheme.spaces.large,
                key = { imageUrls[it] },
                overscrollEffect = null,
            ) { page ->
                AsyncImage(
                    modifier = Modifier.fillMaxSize(),
                    model = imageUrls[page],
                    contentDescription = null,
                )
            }

            PageIndicator(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(vertical = ExtendedTheme.spaces.large),
                pageCount = imageUrls.size,
                currentPage = pagerState.currentPage,
            )
        }
    }
}

@Composable
private fun PageIndicator(pageCount: Int, currentPage: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.extraSmall),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        (0..<pageCount).forEach {
            val indicatorColor by animateColorAsState(
                if (it == currentPage) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                }
            )

            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(color = indicatorColor, shape = CircleShape)
                    .size(12.dp)
            )
        }
    }
}