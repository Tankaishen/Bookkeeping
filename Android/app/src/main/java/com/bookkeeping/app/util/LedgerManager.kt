package com.bookkeeping.app.util

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.bookkeeping.app.domain.model.Ledger
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class LedgerManager @Inject constructor(
    private val dataStore: DataStore<Preferences>
) {
    private val _currentLedgerId = MutableStateFlow<Long?>(null)
    val currentLedgerId: StateFlow<Long?> = _currentLedgerId.asStateFlow()

    private val _currentLedgerName = MutableStateFlow<String?>(null)
    val currentLedgerName: StateFlow<String?> = _currentLedgerName.asStateFlow()

    private val _cachedLedgers = MutableStateFlow<List<Ledger>>(emptyList())
    val cachedLedgers: StateFlow<List<Ledger>> = _cachedLedgers.asStateFlow()

    init {
        runBlocking {
            val prefs = dataStore.data.first()
            _currentLedgerId.value = prefs[KEY_LEDGER_ID]
            _currentLedgerName.value = prefs[KEY_LEDGER_NAME]
        }
    }

    suspend fun setCurrentLedger(id: Long, name: String) {
        _currentLedgerId.value = id
        _currentLedgerName.value = name
        dataStore.edit { prefs ->
            prefs[KEY_LEDGER_ID] = id
            prefs[KEY_LEDGER_NAME] = name
        }
    }

    fun updateLedgerCache(ledgers: List<Ledger>) {
        _cachedLedgers.value = ledgers
    }

    suspend fun clear() {
        _currentLedgerId.value = null
        _currentLedgerName.value = null
        _cachedLedgers.value = emptyList()
        dataStore.edit { it.clear() }
    }

    companion object {
        private val KEY_LEDGER_ID = longPreferencesKey("current_ledger_id")
        private val KEY_LEDGER_NAME = stringPreferencesKey("current_ledger_name")
    }
}
