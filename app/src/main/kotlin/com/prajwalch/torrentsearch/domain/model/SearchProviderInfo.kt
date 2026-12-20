package com.prajwalch.torrentsearch.domain.model

import com.prajwalch.torrentsearch.provider.SearchProviderId

/**
 * High-level information of the builtin search provider.
 */
data class BuiltinSearchProviderInfo(
    /**
     * Unique ID of the provider.
     */
    val id: SearchProviderId,
    /**
     * Name of the provider.
     */
    val name: String,
    /**
     * Homepage URL of the provider.
     */
    val url: String,
    /**
     * The URL which should be used for solving Cloudflare challenge.
     */
    val cloudflareSolverUrl: String? = null,
    /**
     * Set of categories supported by the provider.
     */
    val supportedCategories: Set<Category> = emptySet(),
    /**
     * Current lock status of the provider.
     */
    val lockStatus: SearchProviderLockStatus,
    /**
     * Indicates whether the provider is unsafe to use.
     */
    val isUnsafe: Boolean,
    /**
     * Indicates whether the provider is currently enabled.
     */
    val isEnabled: Boolean,
)

/**
 * High-level information of the Torznab search provider.
 */
data class TorznabSearchProviderInfo(
    /**
     * Unique ID of the provider.
     */
    val id: SearchProviderId,
    /**
     * Name of the provider.
     */
    val name: String,
    /**
     * Homepage URL of the provider.
     */
    val url: String,
    /**
     * Set of categories supported by the provider.
     */
    val supportedCategories: Set<Category> = emptySet(),
    /**
     * Indicates whether the provider is currently enabled.
     */
    val isEnabled: Boolean,
)