package com.prajwalch.torrentsearch.ui.searchproviders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope

import com.prajwalch.torrentsearch.domain.LockStatusUpdateResult
import com.prajwalch.torrentsearch.domain.SearchProviderManager
import com.prajwalch.torrentsearch.domain.model.BuiltinSearchProviderInfo
import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.domain.model.SearchProviderLockStatus
import com.prajwalch.torrentsearch.domain.model.TorznabSearchProviderInfo
import com.prajwalch.torrentsearch.provider.SearchProviderId

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

import org.koin.core.annotation.KoinViewModel
import kotlin.time.Duration.Companion.seconds

data class SearchProvidersUiState(
    val builtinProvidersState: BuiltinProvidersState = BuiltinProvidersState(),
    val torznabProvidersState: TorznabProvidersState = TorznabProvidersState(),
    val providersCheckState: ProvidersCheckState = ProvidersCheckState.Idle,
    val totalProvidersCount: Int = 0,
    val enabledProvidersCount: Int = 0,
) {
    val builtinProvidersCount: Int
        get() = builtinProvidersState.readyProviders.size +
                builtinProvidersState.lockedProviders.size

    val torznabProvidersCount: Int
        get() = torznabProvidersState.providers.size
}

data class BuiltinProvidersState(
    val readyProviders: List<BuiltinSearchProviderInfo> = emptyList(),
    val lockedProviders: List<BuiltinSearchProviderInfo> = emptyList(),
    val filter: BuiltinProviderFilter = BuiltinProviderFilter(),
)

data class BuiltinProviderFilter(
    val category: Category = Category.All,
    val lock: Lock? = null,
) {
    enum class Lock {
        All,
        Locked,
        Unlocked,
    }
}

data class TorznabProvidersState(
    val providers: List<TorznabSearchProviderInfo> = emptyList(),
    val category: Category = Category.All,
)

sealed interface ProvidersCheckState {
    data object Idle : ProvidersCheckState
    data object Checking : ProvidersCheckState
    data object Error : ProvidersCheckState
    data class Complete(
        val numLockedProviders: Int,
        val numUnlockedProviders: Int,
    ) : ProvidersCheckState
}

/** ViewModel which handles the business logic of Search providers screen. */
@KoinViewModel
class SearchProvidersViewModel(
    private val searchProviderManager: SearchProviderManager,
) : ViewModel() {
    private val filterQuery = MutableStateFlow("")

    private val checkState = MutableStateFlow<ProvidersCheckState>(ProvidersCheckState.Idle)

    private val builtinProvidersProcessor =
        BuiltinProvidersProcessor(
            searchProviderManager.getBuiltinProviderInfos(),
            filterQuery,
        )

    private val torznabProvidersProcessor =
        TorznabProvidersProcessor(
            searchProviderManager.getTorznabProviderInfos(),
            filterQuery,
        )

    val uiState: StateFlow<SearchProvidersUiState> =
        combine(
            builtinProvidersProcessor.result,
            torznabProvidersProcessor.result,
            checkState,
            searchProviderManager.getProvidersCount(),
            searchProviderManager.getEnabledProvidersCount(),
            ::SearchProvidersUiState,
        ).stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5.seconds),
            initialValue = SearchProvidersUiState(),
        )

    fun enableProvider(providerId: SearchProviderId, enable: Boolean) {
        viewModelScope.launch {
            if (enable) {
                searchProviderManager.enableProvider(providerId)
            } else {
                searchProviderManager.disableProvider(providerId)
            }
        }
    }

    fun enableAllProviders() {
        viewModelScope.launch {
            // Respect filter.
            val providerIds = with(uiState.value) {
                (builtinProvidersState.readyProviders.map { it.id } +
                        torznabProvidersState.providers.map { it.id }).toSet()
            }
            searchProviderManager.enableProvidersByIds(providerIds)
        }
    }

    fun disableAllProviders() {
        viewModelScope.launch {
            // Respect filter
            val providerIds = with(uiState.value) {
                (builtinProvidersState.readyProviders.map { it.id } +
                        torznabProvidersState.providers.map { it.id }).toSet()
            }
            searchProviderManager.disableProviderByIds(providerIds)
        }
    }

    fun unlockAndEnableProvider(id: SearchProviderId) {
        viewModelScope.launch {
            searchProviderManager.unlockProvider(id)
            searchProviderManager.enableProvider(id)
        }
    }

    fun checkProviders() {
        checkState.value = ProvidersCheckState.Checking

        viewModelScope.launch {
            val result = searchProviderManager.updateLockStatus()
            checkState.value = when (result) {
                LockStatusUpdateResult.Error -> ProvidersCheckState.Error
                is LockStatusUpdateResult.Success -> {
                    ProvidersCheckState.Complete(
                        numLockedProviders = result.numLockedProviders,
                        numUnlockedProviders = result.numUnlockedProviders,
                    )
                }
            }
        }
    }

    fun resetProvidersCheckState() {
        checkState.value = ProvidersCheckState.Idle
    }

    fun resetSettingsToDefault() {
        viewModelScope.launch {
            searchProviderManager.resetToDefault()
        }
    }

    fun deleteTorznabConfig(id: String) {
        viewModelScope.launch {
            searchProviderManager.deleteTorznabConfig(id)
        }
    }

    fun filterAllProvidersByQuery(query: String) {
        filterQuery.value = query
    }

    fun filterBuiltinProvidersByCategory(category: Category) {
        builtinProvidersProcessor.changeFilterCategory(category)
    }

    fun filterBuiltinProvidersByLock(lock: BuiltinProviderFilter.Lock) {
        builtinProvidersProcessor.changeFilterLockStatus(lock)
    }

    fun filterTorznabProvidersByCategory(category: Category) {
        torznabProvidersProcessor.changeFilterCategory(category)
    }
}

private class BuiltinProvidersProcessor(
    infos: Flow<List<BuiltinSearchProviderInfo>>,
    filterQuery: Flow<String>,
) {
    private val filter = MutableStateFlow(BuiltinProviderFilter())

    val result: Flow<BuiltinProvidersState> =
        combine(infos, filterQuery, filter, ::process)
            .flowOn(Dispatchers.Default)

    private fun process(
        infos: List<BuiltinSearchProviderInfo>,
        query: String,
        filter: BuiltinProviderFilter,
    ): BuiltinProvidersState {
        val predicates = buildFilterPredicates(query, filter)
        val filteredInfos = infos.filter { info ->
            predicates.all { predicate -> predicate(info) }
        }
        val readyProviders = filteredInfos.filter {
            it.lockStatus != SearchProviderLockStatus.Locked
        }
        val lockedProviders = filteredInfos.filter {
            it.lockStatus == SearchProviderLockStatus.Locked
        }

        return BuiltinProvidersState(
            readyProviders = readyProviders,
            lockedProviders = lockedProviders,
            filter = filter,
        )
    }

    private fun buildFilterPredicates(
        query: String,
        filter: BuiltinProviderFilter,
    ): List<(BuiltinSearchProviderInfo) -> Boolean> = buildList {
        when (filter.lock) {
            BuiltinProviderFilter.Lock.All -> add {
                it.lockStatus != SearchProviderLockStatus.Open
            }

            BuiltinProviderFilter.Lock.Locked -> add {
                it.lockStatus == SearchProviderLockStatus.Locked
            }

            BuiltinProviderFilter.Lock.Unlocked -> add {
                it.lockStatus == SearchProviderLockStatus.Unlocked
            }

            else -> {}
        }

        if (filter.category != Category.All) {
            add { it.supportedCategories.contains(filter.category) }
        }

        if (query.isNotBlank()) {
            add { it.name.contains(query, ignoreCase = true) }
        }
    }

    fun changeFilterCategory(category: Category) {
        filter.update { it.copy(category = category) }
    }

    fun changeFilterLockStatus(lock: BuiltinProviderFilter.Lock) {
        filter.update { it.copy(lock = if (it.lock == lock) null else lock) }
    }
}

private class TorznabProvidersProcessor(
    infos: Flow<List<TorznabSearchProviderInfo>>,
    filterQuery: Flow<String>,
) {
    private val filterCategory = MutableStateFlow(Category.All)

    val result: Flow<TorznabProvidersState> =
        combine(infos, filterQuery, filterCategory, ::process)
            .flowOn(Dispatchers.Default)

    private fun process(
        infos: List<TorznabSearchProviderInfo>,
        query: String,
        category: Category,
    ): TorznabProvidersState {
        val filterPredicates = buildFilterPredicates(query, category)
        val filteredInfos = infos.filter { info ->
            filterPredicates.all { predicate -> predicate(info) }
        }

        return TorznabProvidersState(providers = filteredInfos, category = category)
    }

    private fun buildFilterPredicates(
        query: String,
        category: Category,
    ): List<(TorznabSearchProviderInfo) -> Boolean> = buildList {
        if (category != Category.All) {
            add { it.supportedCategories.contains(category) }
        }

        if (query.isNotBlank()) {
            add { it.name.contains(query, ignoreCase = true) }
        }
    }

    fun changeFilterCategory(category: Category) {
        filterCategory.value = category
    }
}