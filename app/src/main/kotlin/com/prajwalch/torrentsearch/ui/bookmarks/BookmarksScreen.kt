package com.prajwalch.torrentsearch.ui.bookmarks

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.constant.TorrentSearchConstants
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.ui.bookmarks.component.BookmarkList
import com.prajwalch.torrentsearch.ui.bookmarks.component.BookmarksScreenTopBar
import com.prajwalch.torrentsearch.ui.bookmarks.component.DeleteAllConfirmationDialog
import com.prajwalch.torrentsearch.ui.component.AnimatedScrollToTopFAB
import com.prajwalch.torrentsearch.ui.component.ContentState
import com.prajwalch.torrentsearch.ui.component.ContentStateDefaults
import com.prajwalch.torrentsearch.ui.component.FilterSearchBar
import com.prajwalch.torrentsearch.ui.component.TorrentClientNotFoundDialog
import com.prajwalch.torrentsearch.ui.rememberTorrentListState
import com.prajwalch.torrentsearch.ui.theme.ExtendedTheme
import com.prajwalch.torrentsearch.ui.theme.TorrentSearchTheme
import com.prajwalch.torrentsearch.ui.torrentactions.TorrentActionsBottomSheet

import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

import org.koin.androidx.compose.koinViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    onNavigateBack: () -> Unit,
    onNavigateToSettings: () -> Unit,
    onNavigateToTorrentDetails: (id: String, pageUrl: String, providerName: String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BookmarksViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val contentResolver = LocalContext.current.contentResolver
    val bookmarksExportedFileChooser = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent(),
    ) { fileUri ->
        fileUri
            ?.let(contentResolver::openInputStream)
            ?.let(viewModel::importBookmarks)
    }
    val bookmarksExportLocationChooser = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(TorrentSearchConstants.BOOKMARKS_EXPORT_FILE_TYPE),
    ) { fileUri ->
        fileUri
            ?.let(contentResolver::openOutputStream)
            ?.let(viewModel::exportBookmarks)
    }

    val coroutineScope = rememberCoroutineScope()
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val torrentListState = rememberTorrentListState(itemsCount = {
        val bookmarksState = uiState.bookmarksState
        if (bookmarksState is BookmarksState.Ready) bookmarksState.bookmarks.size else 0
    })

    var showDeleteAllConfirmationDialog by rememberSaveable { mutableStateOf(false) }
    if (showDeleteAllConfirmationDialog) {
        DeleteAllConfirmationDialog(
            onDismiss = { showDeleteAllConfirmationDialog = false },
            onConfirm = {
                viewModel.deleteAllBookmarks()
                showDeleteAllConfirmationDialog = false
            },
        )
    }

    var showTorrentClientNotFoundDialog by rememberSaveable { mutableStateOf(false) }
    if (showTorrentClientNotFoundDialog) {
        TorrentClientNotFoundDialog(
            onConfirmation = { showTorrentClientNotFoundDialog = false },
        )
    }

    var selectedBookmark by retain(uiState.totalBookmarksCount) { mutableStateOf<Torrent?>(null) }
    selectedBookmark?.let { bookmark ->
        TorrentActionsBottomSheet(
            onDismiss = { selectedBookmark = null },
            torrent = bookmark,
            onTorrentClientNotFound = { showTorrentClientNotFoundDialog = true },
            onNavigateToDetails = onNavigateToTorrentDetails,
            onShowSnackBar = { message ->
                coroutineScope.launch {
                    snackbarHostState.showSnackbar(message)
                }
            },
        )
    }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    val textFieldState = rememberTextFieldState()

    if (showSearchBar) {
        LaunchedEffect(Unit) {
            snapshotFlow { textFieldState.text }
                .drop(1)
                .collectLatest { viewModel.filterBookmarks(it.toString()) }
        }
    }

    // Hide/show search bar when bookmarks state changes.
    SideEffect(uiState.bookmarksState) {
        if (uiState.bookmarksState == BookmarksState.Empty) {
            showSearchBar = false
        }
    }

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            BookmarksScreenTopBar(
                onNavigateBack = onNavigateBack,
                searchBarVisible = showSearchBar,
                onToggleSearchBar = { showSearchBar = !showSearchBar },
                sortOptions = uiState.sortOptions,
                onChangeSortCriteria = viewModel::setSortCriteria,
                onChangeSortOrder = viewModel::setSortOrder,
                onDeleteAllBookmarks = { showDeleteAllConfirmationDialog = true },
                onImportBookmarks = {
                    // When mime type is given it restricts other type of files
                    // from being selectable.
                    bookmarksExportedFileChooser.launch(
                        TorrentSearchConstants.BOOKMARKS_EXPORT_FILE_TYPE,
                    )
                },
                onExportBookmarks = {
                    // Takes file name to create on the selected location.
                    bookmarksExportLocationChooser.launch(
                        TorrentSearchConstants.BOOKMARKS_EXPORT_FILE_NAME,
                    )
                },
                onNavigateToSettings = onNavigateToSettings,
                totalBookmarksCount = uiState.totalBookmarksCount,
                scrollBehavior = scrollBehavior,
            )
        },
        floatingActionButton = {
            AnimatedScrollToTopFAB(
                visible = torrentListState.showScrollTopButton,
                onClick = { coroutineScope.launch { torrentListState.scrollToTop() } },
            )
        },
    ) { innerPadding ->
        BookmarksScreenContent(
            modifier = Modifier.padding(innerPadding),
            bookmarksState = uiState.bookmarksState,
            onBookmarkClick = { selectedBookmark = it },
            onDeleteBookmark = { viewModel.deleteBookmarkById(it) },
            showSearchBar = showSearchBar,
            textFieldState = textFieldState,
            showSwipeDeleteTip = uiState.showSwipeDeleteTip,
            onHideSwipeDeleteTip = { viewModel.hideSwipeToDeleteTip() },
            lazyListState = torrentListState.lazyListState,
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun BookmarksScreenContent(
    bookmarksState: BookmarksState,
    onBookmarkClick: (Torrent) -> Unit,
    onDeleteBookmark: (id: String) -> Unit,
    showSearchBar: Boolean,
    textFieldState: TextFieldState,
    showSwipeDeleteTip: Boolean,
    onHideSwipeDeleteTip: () -> Unit,
    modifier: Modifier = Modifier,
    lazyListState: LazyListState = rememberLazyListState(),
) {
    Column(modifier = modifier) {
        if (bookmarksState is BookmarksState.Ready) {
            AnimatedVisibility(visible = showSwipeDeleteTip) {
                SwipeDeleteTipNotice(
                    modifier = Modifier
                        .padding(horizontal = ExtendedTheme.spaces.large)
                        .padding(top = ExtendedTheme.spaces.small),
                    onClose = onHideSwipeDeleteTip,
                )
            }
        }

        AnimatedVisibility(visible = showSearchBar) {
            FilterSearchBar(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        horizontal = ExtendedTheme.spaces.large,
                        vertical = ExtendedTheme.spaces.small,
                    ),
                textFieldState = textFieldState,
                placeholder = { Text(stringResource(R.string.bookmarks_search_query_hint)) },
            )
        }

        AnimatedContent(
            targetState = bookmarksState,
            contentKey = { it::class },
        ) { targetBookmarksState ->
            when (targetBookmarksState) {
                BookmarksState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center,
                        content = { ContainedLoadingIndicator() },
                    )
                }

                BookmarksState.Empty -> {
                    ContentState(
                        modifier = Modifier.fillMaxSize(),
                        icon = {
                            ContentStateDefaults.LeadingIcon(
                                painter = painterResource(R.drawable.ic_bookmarks),
                                contentDescription = null,
                            )
                        },
                        title = { Text(stringResource(R.string.bookmarks_empty_message)) },
                    )
                }

                BookmarksState.EmptyNoMatches -> {
                    ContentState(
                        modifier = Modifier.fillMaxSize(),
                        icon = {
                            ContentStateDefaults.LeadingIcon(
                                painter = painterResource(R.drawable.ic_search_off),
                                contentDescription = null,
                            )
                        },
                        title = { Text(stringResource(R.string.bookmarks_no_bookmarks_matched)) },
                    )
                }

                is BookmarksState.Ready -> {
                    BookmarkList(
                        modifier = Modifier
                            .fillMaxSize()
                            .clipToBounds(),
                        bookmarks = targetBookmarksState.bookmarks,
                        onBookmarkClick = onBookmarkClick,
                        onDeleteBookmark = onDeleteBookmark,
                        contentPadding = PaddingValues(ExtendedTheme.spaces.large),
                        lazyListState = lazyListState,
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeDeleteTipNotice(onClose: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = ExtendedTheme.colorScheme.info.colorContainer,
        contentColor = ExtendedTheme.colorScheme.info.onColorContainer,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = ExtendedTheme.spaces.large,
                vertical = ExtendedTheme.spaces.medium,
            ),
            horizontalArrangement = Arrangement.spacedBy(ExtendedTheme.spaces.large),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_lightbulb),
                contentDescription = null,
            )

            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(R.string.bookmarks_swipe_delete_tip),
                style = MaterialTheme.typography.bodyMedium,
            )

            IconButton(onClick = onClose) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = null,
                )
            }
        }
    }
}

@Preview
@Composable
private fun SwipeDeleteTipNoticePreview() {
    TorrentSearchTheme(darkTheme = true) {
        SwipeDeleteTipNotice(onClose = {})
    }
}