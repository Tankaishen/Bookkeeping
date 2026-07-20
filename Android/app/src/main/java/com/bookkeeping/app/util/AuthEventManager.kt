package com.bookkeeping.app.util

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Global event bus for authentication-related events.
 * Used by interceptors (background threads) to signal the UI layer
 * that the user must be logged out (e.g. token refresh failed).
 */
object AuthEventManager {

    private val _logoutEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    /** Emits whenever a forced logout should occur (e.g. refresh token rejected). */
    val logoutEvents: SharedFlow<Unit> = _logoutEvents.asSharedFlow()

    fun emitLogout() {
        _logoutEvents.tryEmit(Unit)
    }
}
