package com.prajwalch.torrentsearch.domain.model

/**
 * Status of the lock.
 */
enum class SearchProviderLockStatus {
    /**
     * Not protected at all.
     */
    Open,

    /**
     * Not unlocked yet.
     */
    Locked,

    /**
     * Already unlocked.
     */
    Unlocked,
}