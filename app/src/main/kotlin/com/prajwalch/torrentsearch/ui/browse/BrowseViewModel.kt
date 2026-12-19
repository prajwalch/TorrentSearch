package com.prajwalch.torrentsearch.ui.browse

import androidx.compose.runtime.Stable
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.prajwalch.torrentsearch.data.repository.SettingsRepository
import com.prajwalch.torrentsearch.data.repository.ViewedTorrentRepository
import com.prajwalch.torrentsearch.domain.TorrentQueryService
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.Torrent
import com.prajwalch.torrentsearch.domain.model.filterIfAll
import com.prajwalch.torrentsearch.domain.model.sortedWithComparator
import com.prajwalch.torrentsearch.filter.TorrentFilters
import com.prajwalch.torrentsearch.network.ConnectivityChecker

import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import org.koin.core.annotation.KoinViewModel
import kotlin.time.Duration.Companion.seconds

data class BrowseUiState(
    val contentState: BrowseContentState = BrowseContentState.Loading,
    val torrents: ImmutableList<Torrent> = persistentListOf(),
    val queryParams: BrowseQueryParams = BrowseQueryParams(),
    val viewFilters: BrowseViewFilters = BrowseViewFilters(),
    val viewedTorrentIds: Set<String> = emptySet(),
)

@Stable
sealed interface BrowseContentState {
    data object Loading : BrowseContentState
    data object InternetError : BrowseContentState
    data object Unavailable : BrowseContentState

    sealed interface Available : BrowseContentState {
        data object Complete : Available
        data object Searching : Available
        data object Refreshing : Available
    }
}

data class BrowseQueryParams(
    val sort: BrowseSort = BrowseSort.Latest,
    val selectableCategories: List<Category> = Category.entries,
    val category: Category = Category.All,
)

data class BrowseViewFilters(
    val providers: ImmutableList<ProviderOption> = persistentListOf(),
    val deadTorrents: Boolean = true,
    val hideViewed: Boolean = false,
) {
    data class ProviderOption(
        val provider: String,
        val selected: Boolean = false,
    )
}

enum class BrowseSort {
    Latest,
    Top,
}

/**
 * A ViewModel that handles the business logic of browse screen.
 */
@KoinViewModel
class BrowseViewModel(
    connectivityChecker: ConnectivityChecker,
    settingsRepository: SettingsRepository,
    torrentQueryService: TorrentQueryService,
    savedStateHandle: SavedStateHandle,
    private val viewedTorrentRepository: ViewedTorrentRepository,
) : ViewModel() {
    /**
     * Torrents loader.
     */
    private val torrentsLoader = TorrentsLoader(
        initialCategory = savedStateHandle["category"] ?: Category.All,
        settingsRepository = settingsRepository,
        scope = viewModelScope,
        torrentQueryService = torrentQueryService,
        connectivityChecker = connectivityChecker,
    )

    /**
     * A processor for applying different filters.
     */
    private val torrentsProcessor = TorrentsProcessor(
        torrents = torrentsLoader.torrents,
        queryParams = torrentsLoader.queryParams,
        viewedTorrentIds = viewedTorrentRepository.getAllViewedIds(),
        settingsRepository = settingsRepository,
    )

    /**
     * The primary, read-only UI state.
     */
    val uiState: StateFlow<BrowseUiState> =
        combine(
            torrentsLoader.queryParams,
            torrentsLoader.state,
            torrentsProcessor.result,
            viewedTorrentRepository.getAllViewedIds(),
        ) { queryParams, contentState, processResult, viewedTorrentIds ->
            BrowseUiState(
                contentState = contentState,
                torrents = processResult.torrents,
                queryParams = queryParams,
                viewFilters = processResult.filters,
                viewedTorrentIds = viewedTorrentIds,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds),
            initialValue = BrowseUiState(),
        )

    init {
        loadTorrents()
    }

    fun loadTorrents() {
        torrentsLoader.load()
    }

    fun refreshTorrents() {
        torrentsLoader.refresh()
    }

    fun searchTorrents(query: String) {
        torrentsProcessor.searchTorrents(query)
    }

    fun updateBrowseSort(sort: BrowseSort) {
        torrentsLoader.updateBrowseSort(sort)
    }

    fun updateCategory(category: Category) {
        torrentsLoader.updateCategory(category)
    }

    fun toggleDeadTorrents() {
        torrentsProcessor.toggleDeadTorrents()
    }

    fun toggleHideViewed() {
        torrentsProcessor.toggleHideViewed()
    }

    fun toggleSearchProviderResults(providerName: String) {
        torrentsProcessor.toggleSearchProviderResults(providerName)
    }

    fun selectAllSearchProviders() {
        torrentsProcessor.updateExcludedSearchProviders(emptySet())
    }

    fun deselectAllSearchProviders() {
        uiState
            .value
            .viewFilters
            .providers
            .map { it.provider }
            .toSet()
            .let(torrentsProcessor::updateExcludedSearchProviders)
    }

    fun invertSearchProvidersSelection() {
        uiState
            .value
            .viewFilters
            .providers
            .filter { it.selected }
            .map { it.provider }
            .toSet()
            .let(torrentsProcessor::updateExcludedSearchProviders)
    }

    fun markAsViewed(id: String) {
        viewModelScope.launch {
            viewedTorrentRepository.markAsViewed(id)
        }
    }
}

/**
 * Manages and coordinates the torrents loading task.
 *
 * It is the first stage in the load pipeline which handles the task of fetching
 * torrents, and managing load related states.
 *
 * @param initialCategory The initial search [Category]
 * @param scope The [CoroutineScope] in which the load is performed.
 * @param torrentQueryService The service for querying torrents.
 * @param connectivityChecker The helper class for checking internet connection.
 */
private class TorrentsLoader(
    initialCategory: Category,
    settingsRepository: SettingsRepository,
    private val scope: CoroutineScope,
    private val torrentQueryService: TorrentQueryService,
    private val connectivityChecker: ConnectivityChecker,
) {
    private val sort = MutableStateFlow(BrowseSort.Latest)
    private val category = MutableStateFlow(initialCategory)

    /**
     * The public, read-only state of the query params.
     */
    val queryParams: Flow<BrowseQueryParams> =
        combine(
            sort,
            category,
            settingsRepository.enableNSFWMode,
        ) { sort, category, nsfwModeEnabled ->
            val selectableCategories = if (nsfwModeEnabled) {
                Category.entries
            } else {
                Category.entries.filterNot { it.isNSFW }
            }

            BrowseQueryParams(
                sort = sort,
                selectableCategories = selectableCategories,
                category = category,
            )
        }

    /**
     * The internal, mutable state of content state.
     * This flow is updated constantly during the load lifecycle.
     */
    private val _state = MutableStateFlow<BrowseContentState>(BrowseContentState.Loading)

    /**
     * The public, read-only state of the content state.
     */
    val state: StateFlow<BrowseContentState> = _state.asStateFlow()

    /**
     * The internal, mutable state of loaded torrents.
     */
    private val _torrents = MutableStateFlow(persistentListOf<Torrent>())

    /**
     * The public, read-only state of raw and unprocessed torrents.
     * Downstream pipelines should use this flow for further processing.
     */
    val torrents: StateFlow<PersistentList<Torrent>> = _torrents.asStateFlow()

    /**
     * An ongoing background load job.
     *
     * Before starting a new lifecycle the ongoing job is explicitly canceled
     * whether it has completed or not to prevent unnecessary usage of resource.
     */
    private var loadJob: Job? = null

    /**
     * Replaces the current sort with [sort] and triggers a fresh torrents fetch.
     */
    fun updateBrowseSort(sort: BrowseSort) {
        this.sort.value = sort
        load()
    }

    /**
     * Replaces the current category with [category] and triggers a fresh
     * torrents fetch.
     */
    fun updateCategory(category: Category) {
        this.category.value = category
        load()
    }

    /**
     * Initiates a new torrents fetch.
     */
    fun load() {
        loadJob?.cancel()
        loadJob = scope.launch {
            _state.value = BrowseContentState.Loading

            if (!connectivityChecker.isInternetAvailable()) {
                _state.value = BrowseContentState.InternetError
                return@launch
            }

            loadTorrents()
        }
    }

    /**
     * Refreshes current torrents by triggering a new fetch.
     */
    fun refresh() {
        loadJob?.cancel()
        loadJob = scope.launch {
            _state.value = BrowseContentState.Available.Refreshing

            if (!connectivityChecker.isInternetAvailable()) {
                _state.value = BrowseContentState.Available.Complete
                return@launch
            }

            loadTorrents()
        }
    }

    /**
     * Loads new torrents based on the current query params.
     */
    private suspend fun loadTorrents() {
        val browseSort = sort.value
        val category = category.value
        val torrentsFlow = when (browseSort) {
            BrowseSort.Latest -> torrentQueryService.getLatestTorrents(category)
            BrowseSort.Top -> torrentQueryService.getTopTorrents(category)
        }

        torrentsFlow
            .onCompletion {
                _state.value = if (_torrents.value.isEmpty()) {
                    BrowseContentState.Unavailable
                } else {
                    BrowseContentState.Available.Complete
                }
            }
            .collect { torrents ->
                _torrents.value = torrents
                _state.value = BrowseContentState.Available.Searching
            }
    }
}

/**
 * Setups and manages the execution of different *intermediate* transformation
 * operations on the [torrents].
 *
 * It is the second stage in the load pipeline which applies view filters and
 * sorting operations.
 *
 * @param torrents The input stream from where torrents are pulled.
 * @param queryParams The [Flow] that emits the current query params.
 *                    Query params are used additionally to remove unwanted torrents.
 * @param viewedTorrentIds The [Flow] that emits the viewed torrent IDs.
 * @param settingsRepository The repository for fetching user-defined transformation values.
 */
private class TorrentsProcessor(
    torrents: Flow<PersistentList<Torrent>>,
    settingsRepository: SettingsRepository,
    private val queryParams: Flow<BrowseQueryParams>,
    private val viewedTorrentIds: Flow<Set<String>>,
) {
    data class ProcessResult(
        val torrents: ImmutableList<Torrent>,
        val filters: BrowseViewFilters,
    )

    private data class FilterConfig(
        val searchQuery: String = "",
        val excludedProviders: Set<String> = emptySet(),
        val deadTorrents: Boolean = true,
        val hideViewed: Boolean = false,
    )

    private val filterConfig = MutableStateFlow(FilterConfig())

    /**
     * The output stream of processed torrents.
     */
    val result: Flow<ProcessResult> =
        combine(
            torrents,
            filterConfig,
            settingsRepository.enableNSFWMode,
            ::processTorrents,
        ).flowOn(Dispatchers.Default)

    /**
     * Processes the given torrents with given configurations and returns
     * a [ProcessResult].
     */
    private suspend fun processTorrents(
        torrents: PersistentList<Torrent>,
        filterConfig: FilterConfig,
        nsfwModeEnabled: Boolean,
    ): ProcessResult {
        val queryParams = getCurrentQueryParams()
        val sortComparator: Comparator<Torrent> = when (queryParams.sort) {
            BrowseSort.Latest -> compareByDescending { torrent -> torrent.uploadDate }
            BrowseSort.Top -> compareByDescending { torrent -> torrent.seeders }
        }
        val viewedTorrentIds = if (filterConfig.hideViewed) {
            getCurrentViewedTorrentIds()
        } else {
            emptySet()
        }

        val processedTorrents = torrents.filterIfAll {
            add(TorrentFilters.notExcludedProvider(filterConfig.excludedProviders))

            if (!nsfwModeEnabled) add(TorrentFilters.isSfw())
            if (!filterConfig.deadTorrents) add(TorrentFilters.isAlive())
            if (filterConfig.hideViewed) add(TorrentFilters.notViewed(viewedTorrentIds))
            if (filterConfig.searchQuery.isNotBlank())
                add(TorrentFilters.matchesQuery(filterConfig.searchQuery))
            if (queryParams.category != Category.All)
                add(TorrentFilters.matchesCategory(queryParams.category))
        }
            .sortedWithComparator(sortComparator)
            .toImmutableList()
        val torrentFilter = createBrowseViewFilters(filterConfig, torrents)

        return ProcessResult(processedTorrents, torrentFilter)
    }

    suspend fun getCurrentQueryParams(): BrowseQueryParams {
        return queryParams.first()
    }

    suspend fun getCurrentViewedTorrentIds(): Set<String> {
        return viewedTorrentIds.firstOrNull().orEmpty()
    }

    /**
     * Creates a [BrowseViewFilters] from the given snapshot of filter config.
     */
    private fun createBrowseViewFilters(
        filterConfig: FilterConfig,
        torrents: ImmutableList<Torrent>,
    ): BrowseViewFilters {
        val providerFilters = torrents
            .map { it.providerName }
            .distinct()
            .map {
                BrowseViewFilters.ProviderOption(
                    provider = it,
                    selected = it !in filterConfig.excludedProviders,
                )
            }

        return BrowseViewFilters(
            providers = providerFilters.toImmutableList(),
            deadTorrents = filterConfig.deadTorrents,
            hideViewed = filterConfig.hideViewed,
        )
    }

    fun searchTorrents(query: String) {
        filterConfig.update { it.copy(searchQuery = query) }
    }

    /**
     * Shows or hides search results associated with the given provider name.
     */
    fun toggleSearchProviderResults(providerName: String) {
        filterConfig.update {
            val newExclusions = if (providerName in it.excludedProviders) {
                // Remove from exclusion list.
                it.excludedProviders - providerName
            } else {
                // Exclude it.
                it.excludedProviders + providerName
            }
            it.copy(excludedProviders = newExclusions)
        }
    }

    /**
     * Updates the current search providers exclusion list with the given one.
     */
    fun updateExcludedSearchProviders(providers: Set<String>) {
        filterConfig.update { it.copy(excludedProviders = providers) }
    }

    /**
     * Shows or hides dead torrents.
     */
    fun toggleDeadTorrents() {
        filterConfig.update { it.copy(deadTorrents = !it.deadTorrents) }
    }

    /**
     * Toggles the "hide viewed" filter.
     */
    fun toggleHideViewed() {
        filterConfig.update { it.copy(hideViewed = !it.hideViewed) }
    }
}