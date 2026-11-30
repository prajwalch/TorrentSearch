package com.prajwalch.torrentsearch.ui.searchproviders

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

import com.prajwalch.torrentsearch.R
import com.prajwalch.torrentsearch.domain.model.BuiltinSearchProviderInfo
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.TorznabSearchProviderInfo
import com.prajwalch.torrentsearch.provider.SearchProviderId
import com.prajwalch.torrentsearch.ui.component.FilterSearchBar
import com.prajwalch.torrentsearch.ui.searchproviders.component.BuiltinProviderFilterRow
import com.prajwalch.torrentsearch.ui.searchproviders.component.BuiltinProviderList
import com.prajwalch.torrentsearch.ui.searchproviders.component.CloudflareChallengeBottomSheet
import com.prajwalch.torrentsearch.ui.searchproviders.component.EmptyTorznabProvidersState
import com.prajwalch.torrentsearch.ui.searchproviders.component.ResetToDefaultDialog
import com.prajwalch.torrentsearch.ui.searchproviders.component.SearchProvidersScreenTopBar
import com.prajwalch.torrentsearch.ui.searchproviders.component.TorznabProviderFilterRow
import com.prajwalch.torrentsearch.ui.searchproviders.component.TorznabProviderList
import com.prajwalch.torrentsearch.ui.theme.spaces

import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch

import org.koin.androidx.compose.koinViewModel

import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

private const val BUILTINS_PAGE = 0
private const val TORZNAB_PAGE = 1

private typealias ProviderUnlockRequest = Pair<SearchProviderId, String>

@OptIn(ExperimentalMaterial3Api::class, FlowPreview::class)
@Composable
fun SearchProvidersScreen(
    onNavigateBack: () -> Unit,
    onNavigateToAddSearchProvider: () -> Unit,
    onNavigateToEditSearchProvider: (SearchProviderId) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SearchProvidersViewModel = koinViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val bottomSheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
    )
    val coroutineScope = rememberCoroutineScope()
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior()
    val snackbarHostState = remember { SnackbarHostState() }
    val textFieldState = rememberTextFieldState()
    val localResources = LocalResources.current

    LaunchedEffect(uiState.providersCheckState) {
        when (val providersCheckState = uiState.providersCheckState) {
            ProvidersCheckState.Idle -> {
                /* no op */
            }

            ProvidersCheckState.Checking -> {
                snackbarHostState.showSnackbar(
                    message = localResources.getString(R.string.search_providers_state_updating_protection_status),
                    duration = SnackbarDuration.Indefinite,
                )
            }

            ProvidersCheckState.Error -> {
                val result = snackbarHostState.showSnackbar(
                    message = localResources.getString(
                        R.string.search_providers_state_protection_status_update_failed,
                    ),
                    actionLabel = localResources.getString(
                        R.string.search_providers_button_try_again,
                    ),
                    withDismissAction = true,
                )

                when (result) {
                    SnackbarResult.Dismissed -> viewModel.resetProvidersCheckState()
                    SnackbarResult.ActionPerformed -> viewModel.checkProviders()
                }
            }

            is ProvidersCheckState.Complete -> {
                val message = localResources.getString(
                    R.string.search_providers_state_protection_status_update_complete,
                    providersCheckState.numUnlockedProviders,
                    providersCheckState.numLockedProviders,
                )
                snackbarHostState.showSnackbar(message)
                viewModel.resetProvidersCheckState()
            }
        }
    }

    var providerUnlockRequest by rememberSaveable { mutableStateOf<ProviderUnlockRequest?>(null) }
    providerUnlockRequest?.let { (searchProviderId, solverUrl) ->
        CloudflareChallengeBottomSheet(
            onDismiss = { providerUnlockRequest = null },
            solverUrl = solverUrl,
            onChallengeSolved = {
                viewModel.unlockAndEnableProvider(searchProviderId)

                coroutineScope.launch {
                    delay(1.seconds)
                    bottomSheetState.hide()
                    providerUnlockRequest = null
                }
            },
            webViewMaxHeight = 500.dp,
            sheetState = bottomSheetState,
        )
    }

    var showResetToDefaultDialog by rememberSaveable { mutableStateOf(false) }
    if (showResetToDefaultDialog) {
        ResetToDefaultDialog(
            onDismiss = { showResetToDefaultDialog = false },
            onReset = {
                viewModel.resetSettingsToDefault()
                showResetToDefaultDialog = false
            },
        )
    }

    var showSearchBar by rememberSaveable { mutableStateOf(false) }
    if (showSearchBar) {
        LaunchedEffect(Unit) {
            snapshotFlow { textFieldState.text }
                .drop(1)
                .debounce(500.milliseconds)
                .collect { viewModel.filterAllProvidersByQuery(it.toString()) }
        }
    }

    val showAddProviderFab =
        pagerState.currentPage == TORZNAB_PAGE && uiState.torznabProvidersCount > 0

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            SearchProvidersScreenTopBar(
                onNavigateBack = onNavigateBack,
                searchBarVisible = showSearchBar,
                onToggleSearchBar = { showSearchBar = !showSearchBar },
                onEnableAll = viewModel::enableAllProviders,
                onDisableAll = viewModel::disableAllProviders,
                onCheckProviders = viewModel::checkProviders,
                onResetToDefault = { showResetToDefaultDialog = true },
                subtitle = {
                    val countStats = stringResource(
                        R.string.settings_search_providers_summary_format,
                        uiState.enabledProvidersCount,
                        uiState.totalProvidersCount,
                    )
                    Text(countStats)
                },
                scrollBehavior = scrollBehavior,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            AnimatedVisibility(
                visible = showAddProviderFab,
                enter = scaleIn(animationSpec = spring(Spring.DampingRatioMediumBouncy)),
                exit = scaleOut(animationSpec = spring(Spring.DampingRatioMediumBouncy)),
            ) {
                FloatingActionButton(onClick = onNavigateToAddSearchProvider) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                    )
                }
            }
        },
    ) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            AnimatedVisibility(visible = showSearchBar) {
                FilterSearchBar(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = MaterialTheme.spaces.small)
                        .padding(horizontal = MaterialTheme.spaces.large),
                    textFieldState = textFieldState,
                    placeholder = { Text(stringResource(R.string.search_providers_search_hint)) },
                )
            }

            val tabs = buildList {
                add("${stringResource(R.string.search_providers_tab_builtins)} ${uiState.builtinProvidersCount}")

                if (uiState.torznabProvidersCount == 0) {
                    add(stringResource(R.string.torznab))
                } else {
                    add("${stringResource(R.string.torznab)} ${uiState.torznabProvidersCount}")
                }
            }

            PrimaryTabRow(selectedTabIndex = pagerState.currentPage) {
                tabs.forEachIndexed { page, tab ->
                    Tab(
                        selected = page == pagerState.currentPage,
                        onClick = { coroutineScope.launch { pagerState.animateScrollToPage(page) } },
                        text = { Text(tab) },
                    )
                }
            }

            HorizontalPager(state = pagerState) { page ->
                when (page) {
                    BUILTINS_PAGE -> {
                        BuiltinsTabContent(
                            modifier = Modifier.fillMaxSize(),
                            readyProviders = uiState.builtinProvidersState.readyProviders,
                            lockedProviders = uiState.builtinProvidersState.lockedProviders,
                            onEnableProvider = viewModel::enableProvider,
                            onUnlockProvider = { providerId, solverUrl ->
                                providerUnlockRequest = ProviderUnlockRequest(providerId, solverUrl)
                            },
                            filterCategory = uiState.builtinProvidersState.filter.category,
                            onCategorySelect = viewModel::filterBuiltinProvidersByCategory,
                            filterLock = uiState.builtinProvidersState.filter.lock,
                            onLockSelect = viewModel::filterBuiltinProvidersByLock,
                        )
                    }

                    TORZNAB_PAGE -> {
                        TorznabTabContent(
                            modifier = Modifier.fillMaxSize(),
                            torznabProviders = uiState.torznabProvidersState.providers,
                            onEnableProvider = viewModel::enableProvider,
                            onEditConfig = onNavigateToEditSearchProvider,
                            onDeleteConfig = viewModel::deleteTorznabConfig,
                            filterCategory = uiState.torznabProvidersState.category,
                            onCategorySelect = viewModel::filterTorznabProvidersByCategory,
                            onAddTorznabProvider = onNavigateToAddSearchProvider,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BuiltinsTabContent(
    readyProviders: List<BuiltinSearchProviderInfo>,
    lockedProviders: List<BuiltinSearchProviderInfo>,
    onEnableProvider: (SearchProviderId, Boolean) -> Unit,
    onUnlockProvider: (SearchProviderId, String) -> Unit,
    filterCategory: Category,
    onCategorySelect: (Category) -> Unit,
    filterLock: BuiltinProviderFilter.Lock?,
    onLockSelect: (BuiltinProviderFilter.Lock) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        BuiltinProviderFilterRow(
            modifier = Modifier.padding(horizontal = MaterialTheme.spaces.large),
            category = filterCategory,
            onCategorySelect = onCategorySelect,
            lock = filterLock,
            onLockSelect = onLockSelect,
        )

        BuiltinProviderList(
            modifier = Modifier
                .fillMaxSize()
                .clipToBounds(),
            readyProviders = readyProviders,
            lockedProviders = lockedProviders,
            onEnableProvider = onEnableProvider,
            onUnlockProvider = onUnlockProvider,
            contentPadding = PaddingValues(MaterialTheme.spaces.large),
        )
    }
}

@Composable
private fun TorznabTabContent(
    torznabProviders: List<TorznabSearchProviderInfo>,
    onEnableProvider: (SearchProviderId, Boolean) -> Unit,
    onEditConfig: (SearchProviderId) -> Unit,
    onDeleteConfig: (SearchProviderId) -> Unit,
    filterCategory: Category,
    onCategorySelect: (Category) -> Unit,
    onAddTorznabProvider: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        if (torznabProviders.isEmpty()) {
            EmptyTorznabProvidersState(
                modifier = Modifier.fillMaxSize(),
                onAdd = onAddTorznabProvider,
            )
        } else {
            TorznabProviderFilterRow(
                modifier = Modifier.padding(horizontal = MaterialTheme.spaces.large),
                category = filterCategory,
                onCategorySelect = onCategorySelect,
            )

            TorznabProviderList(
                modifier = Modifier
                    .fillMaxSize()
                    .clipToBounds(),
                items = torznabProviders,
                onEnableProvider = onEnableProvider,
                onEditConfig = onEditConfig,
                onDeleteConfig = onDeleteConfig,
                contentPadding = PaddingValues(
                    start = MaterialTheme.spaces.large,
                    top = MaterialTheme.spaces.large,
                    end = MaterialTheme.spaces.large,
                    bottom = 80.dp,
                ),
            )
        }
    }
}