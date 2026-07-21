# Android 记账本完整开发 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix the forbidden error, implement multi-ledger switching, and achieve full feature parity with the web client.

**Architecture:** LedgerManager singleton (DataStore-backed StateFlow) drives the current ledger ID across all ViewModels. Login flow fetches ledgers and auto-selects. All screens reactively reload on ledger switch.

**Tech Stack:** Kotlin, Jetpack Compose, Hilt, Retrofit/Moshi, DataStore Preferences, Coil, Material 3

## Global Constraints

- Do NOT modify server code — the API is complete and correct
- Follow existing patterns: Hilt DI, `Result<T>` sealed class, `ApiResponse<T>` envelope, `@HiltViewModel` + `StateFlow<UiState>`
- minSdk 24, targetSdk 34, Kotlin 1.9.22, Compose BOM 2024.02.00
- Ledger context is always a URL path parameter (`/ledgers/{ledgerId}/...`), never a header
- All new DTOs use `@JsonClass(generateAdapter = true)` (Moshi codegen via KSP)
- Commit after each task

---

## Phase 1: Core Fix — LedgerManager + Login Flow

### Task 1: Add DataStore dependency

**Files:**
- Modify: `Android/gradle/libs.versions.toml`
- Modify: `Android/app/build.gradle.kts`

- [ ] **Step 1: Add DataStore to version catalog**

In `Android/gradle/libs.versions.toml`, add under `[versions]`:
```toml
datastore = "1.0.0"
```

Add under `[libraries]`:
```toml
datastore-preferences = { group = "androidx.datastore", name = "datastore-preferences", version.ref = "datastore" }
```

- [ ] **Step 2: Add dependency to app module**

In `Android/app/build.gradle.kts`, add in the `dependencies` block after `implementation(libs.security.crypto)`:
```kotlin
implementation(libs.datastore.preferences)
```

- [ ] **Step 3: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/gradle/libs.versions.toml Android/app/build.gradle.kts
git commit -m "build: add DataStore Preferences dependency"
```

---

### Task 2: Create LedgerManager

**Files:**
- Create: `Android/app/src/main/java/com/bookkeeping/app/util/LedgerManager.kt`
- Create: `Android/app/src/main/java/com/bookkeeping/app/di/DataStoreModule.kt`

**Interfaces:**
- Produces: `LedgerManager.currentLedgerId: StateFlow<Long?>`, `LedgerManager.setCurrentLedger(id, name)`, `LedgerManager.clear()`, `LedgerManager.cachedLedgers: StateFlow<List<Ledger>>`, `LedgerManager.updateLedgerCache(ledgers)`

- [ ] **Step 1: Create DataStoreModule**

Create `Android/app/src/main/java/com/bookkeeping/app/di/DataStoreModule.kt`:
```kotlin
package com.bookkeeping.app.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ledger_prefs")

@Module
@InstallIn(SingletonComponent::class)
object DataStoreModule {
    @Provides
    @Singleton
    fun provideDataStore(@ApplicationContext context: Context): DataStore<Preferences> = context.dataStore
}
```

- [ ] **Step 2: Create LedgerManager**

Create `Android/app/src/main/java/com/bookkeeping/app/util/LedgerManager.kt`:
```kotlin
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
```

- [ ] **Step 3: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/di/DataStoreModule.kt Android/app/src/main/java/com/bookkeeping/app/util/LedgerManager.kt
git commit -m "feat: add LedgerManager with DataStore persistence"
```

---

### Task 3: Fix login flow — fetch ledgers after auth

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/auth/LoginViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/auth/RegisterViewModel.kt`

**Interfaces:**
- Consumes: `LedgerManager.setCurrentLedger(id, name)`, `LedgerManager.updateLedgerCache(ledgers)`, `GetLedgersUseCase()`

- [ ] **Step 1: Modify LoginViewModel**

Replace the full content of `LoginViewModel.kt`:
```kotlin
package com.bookkeeping.app.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.usecase.auth.LoginUseCase
import com.bookkeeping.app.domain.usecase.ledger.GetLedgersUseCase
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val getLedgersUseCase: GetLedgersUseCase,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) {
        _uiState.value = _uiState.value.copy(username = value, error = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(password = value, error = null)
    }

    fun login() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            when (val result = loginUseCase(state.username, state.password)) {
                is Result.Success -> {
                    val ledgersReady = initLedger()
                    _uiState.value = _uiState.value.copy(isLoading = false, isSuccess = ledgersReady)
                    if (!ledgersReady) {
                        _uiState.value = _uiState.value.copy(error = "获取账本失败，请重试")
                    }
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = when (val e = result.error) {
                        is com.bookkeeping.app.domain.model.AppError.ApiError -> e.message
                        is com.bookkeeping.app.domain.model.AppError.NetworkError -> e.message
                        else -> "登录失败"
                    }
                )
                is Result.Loading -> {}
            }
        }
    }

    private suspend fun initLedger(): Boolean {
        return when (val result = getLedgersUseCase()) {
            is Result.Success -> {
                val ledgers = result.data
                ledgerManager.updateLedgerCache(ledgers)
                val remembered = ledgerManager.currentLedgerId.value
                val target = ledgers.find { it.id == remembered } ?: ledgers.firstOrNull()
                if (target != null) {
                    ledgerManager.setCurrentLedger(target.id, target.name)
                    true
                } else false
            }
            else -> false
        }
    }
}
```

- [ ] **Step 2: Modify RegisterViewModel similarly**

Read `RegisterViewModel.kt` and apply the same pattern: inject `GetLedgersUseCase` and `LedgerManager`, call `initLedger()` after successful registration. The `initLedger()` method is identical to LoginViewModel's.

- [ ] **Step 3: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/auth/
git commit -m "fix: fetch ledgers after login/register to resolve forbidden error"
```

---

### Task 4: Refactor all ViewModels to use LedgerManager

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/trash/TrashViewModel.kt`

**Interfaces:**
- Consumes: `LedgerManager.currentLedgerId: StateFlow<Long?>`

- [ ] **Step 1: Refactor BillListViewModel**

Key changes: inject `LedgerManager`, remove `currentLedgerId` from UiState, collect `ledgerManager.currentLedgerId` in init and reload on change.

Replace the class definition and init block:
```kotlin
@HiltViewModel
class BillListViewModel @Inject constructor(
    private val getBillsUseCase: GetBillsUseCase,
    private val deleteBillUseCase: DeleteBillUseCase,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillListUiState())
    val uiState: StateFlow<BillListUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadBills(refresh = true)
                }
            }
        }
    }

    private fun currentLedgerId(): Long = ledgerManager.currentLedgerId.value ?: return 0L
```

In `loadBills()`, replace `state.currentLedgerId` with `currentLedgerId()`:
```kotlin
    fun loadBills(refresh: Boolean = false) {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        val state = _uiState.value
        val page = if (refresh) 1 else state.currentPage

        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = !refresh && state.bills.isEmpty(), isRefreshing = refresh)
            when (val result = getBillsUseCase(
                ledgerId = ledgerId,
                page = page, pageSize = 20,
                type = state.filterType, keyword = state.keyword,
                startDate = state.startDate, endDate = state.endDate
            )) {
                is Result.Success -> {
                    val pageData = result.data
                    val newBills = if (refresh) pageData.list else state.bills + pageData.list
                    _uiState.value = _uiState.value.copy(
                        bills = newBills, isLoading = false, isRefreshing = false,
                        currentPage = page + 1, totalItems = pageData.total,
                        hasMore = newBills.size < pageData.total, error = null
                    )
                }
                is Result.Error -> {
                    _uiState.value = _uiState.value.copy(isLoading = false, isRefreshing = false, error = "加载失败")
                }
                is Result.Loading -> {}
            }
        }
    }
```

In `deleteBill()`, replace `state.currentLedgerId` with `currentLedgerId()`.

Remove `currentLedgerId` field from `BillListUiState`.

- [ ] **Step 2: Refactor BillFormViewModel**

Replace `private val ledgerId: Long = 1L` with:
```kotlin
    private val ledgerManager: LedgerManager  // add to constructor
    private fun ledgerId(): Long = ledgerManager.currentLedgerId.value ?: 0L
```

Update all usages of `ledgerId` to `ledgerId()` (in `loadCategories`, `loadBill`, `save`).

- [ ] **Step 3: Refactor BillDetailViewModel**

Replace `private val ledgerId: Long = 1L` with injection of `LedgerManager` and `private fun ledgerId(): Long = ledgerManager.currentLedgerId.value ?: 0L`. Update `loadBill()` and `deleteBill()`.

- [ ] **Step 4: Refactor CategoryViewModel**

Replace `private val ledgerId: Long = 1L` with `LedgerManager` injection. Add init collector:
```kotlin
    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { if (it != null) loadCategories() }
        }
    }
```
Replace all `ledgerId` usages with `ledgerManager.currentLedgerId.value ?: return`.

- [ ] **Step 5: Refactor StatisticsViewModel**

Same pattern: inject `LedgerManager`, add init collector, replace `ledgerId` with `ledgerManager.currentLedgerId.value ?: return` in `loadAll()`.

- [ ] **Step 6: Refactor TrashViewModel**

Same pattern: inject `LedgerManager`, add init collector, replace `ledgerId` in `loadTrash()`, `restore()`, `emptyTrash()`.

- [ ] **Step 7: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/
git commit -m "fix: replace hardcoded ledgerId with LedgerManager in all ViewModels"
```

---

### Task 5: Update MainActivity startup + logout flow

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/MainActivity.kt`

**Interfaces:**
- Consumes: `LedgerManager`, `GetLedgersUseCase`

- [ ] **Step 1: Add ledger initialization on startup**

In `MainActivity`, inject `LedgerManager` and `GetLedgersUseCase`. Add a `LaunchedEffect` that runs when logged in to refresh the ledger list and validate the remembered ledger:

```kotlin
@Inject lateinit var ledgerManager: LedgerManager
@Inject lateinit var getLedgersUseCase: GetLedgersUseCase

// Inside setContent, after the existing LaunchedEffect for logoutEvents:
LaunchedEffect(tokenManager.isLoggedIn()) {
    if (tokenManager.isLoggedIn()) {
        when (val result = getLedgersUseCase()) {
            is Result.Success -> {
                ledgerManager.updateLedgerCache(result.data)
                val remembered = ledgerManager.currentLedgerId.value
                val target = result.data.find { it.id == remembered } ?: result.data.firstOrNull()
                if (target != null) ledgerManager.setCurrentLedger(target.id, target.name)
            }
            else -> {}
        }
    }
}
```

- [ ] **Step 2: Clear ledger on logout**

In the `onLogout` callback and the forced-logout collector, add `ledgerManager.clear()` (wrap in a coroutine scope since it's a suspend function):

```kotlin
onLogout = {
    scope.launch {
        ledgerManager.clear()
        tokenManager.clearTokens()
        navController.navigate(Routes.LOGIN) { popUpTo(0) { inclusive = true } }
    }
}
```

Same for the `AuthEventManager.logoutEvents.collect` block.

- [ ] **Step 3: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/MainActivity.kt
git commit -m "fix: initialize ledger on app startup, clear on logout"
```

---

## Phase 2: Multi-Ledger Switching UI

### Task 6: Ledger selector in AppDrawer

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/components/AppDrawer.kt`
- Create: `Android/app/src/main/java/com/bookkeeping/app/presentation/components/LedgerPickerSheet.kt`

**Interfaces:**
- Consumes: `LedgerManager.cachedLedgers`, `LedgerManager.currentLedgerId`, `LedgerManager.currentLedgerName`, `LedgerManager.setCurrentLedger(id, name)`

- [ ] **Step 1: Create LedgerPickerSheet**

Create `Android/app/src/main/java/com/bookkeeping/app/presentation/components/LedgerPickerSheet.kt`:
```kotlin
package com.bookkeeping.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.Ledger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerPickerSheet(
    ledgers: List<Ledger>,
    currentLedgerId: Long?,
    onSelect: (Ledger) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Text("切换账本", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn {
                items(ledgers) { ledger ->
                    ListItem(
                        headlineContent = { Text(ledger.name) },
                        supportingContent = {
                            Text(if (ledger.type == "personal") "个人账本" else "共享账本")
                        },
                        trailingContent = {
                            if (ledger.id == currentLedgerId) {
                                Icon(Icons.Default.Check, "当前", tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onManage, modifier = Modifier.fillMaxWidth()) {
                Text("管理账本")
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
```

- [ ] **Step 2: Modify AppDrawer to show ledger selector**

Update `AppDrawer` signature to accept ledger state and callbacks:
```kotlin
@Composable
fun AppDrawer(
    currentRoute: String?,
    username: String,
    currentLedgerName: String?,
    onLedgerClick: () -> Unit,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    ModalDrawerSheet(modifier = modifier) {
        Column(modifier = Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Surface(shape = MaterialTheme.shapes.large, color = MaterialTheme.colorScheme.primaryContainer, modifier = Modifier.size(64.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Text(text = username.take(1).uppercase(), style = MaterialTheme.typography.headlineMedium)
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(text = username, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            // Ledger selector
            AssistChip(
                onClick = onLedgerClick,
                label = { Text(currentLedgerName ?: "选择账本") },
                trailingIcon = { Icon(Icons.Default.ArrowDropDown, null) }
            )
        }
        HorizontalDivider()
        Spacer(modifier = Modifier.height(8.dp))
        drawerItems.forEach { item ->
            NavigationDrawerItem(
                label = { Text(item.label) },
                icon = { Icon(item.icon, contentDescription = item.label) },
                selected = currentRoute == item.route,
                onClick = { onNavigate(item.route) },
                modifier = Modifier.padding(horizontal = 12.dp)
            )
        }
        Spacer(modifier = Modifier.weight(1f))
        HorizontalDivider()
        NavigationDrawerItem(
            label = { Text("退出登录") },
            icon = { Icon(Icons.Default.Logout, contentDescription = "退出登录") },
            selected = false,
            onClick = onLogout,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
```

Add `import androidx.compose.material.icons.filled.ArrowDropDown` to imports.

- [ ] **Step 3: Wire up in MainActivity**

In `MainActivity`, add state for the picker sheet and pass ledger info to AppDrawer:
```kotlin
val ledgerName by ledgerManager.currentLedgerName.collectAsState()
var showLedgerPicker by remember { mutableStateOf(false) }
val ledgers by ledgerManager.cachedLedgers.collectAsState()
val currentLedgerId by ledgerManager.currentLedgerId.collectAsState()

// In drawerContent:
AppDrawer(
    currentRoute = currentRoute,
    username = "用户",  // will be fixed in Phase 5
    currentLedgerName = ledgerName,
    onLedgerClick = { showLedgerPicker = true; scope.launch { drawerState.close() } },
    onNavigate = { ... },
    onLogout = { ... }
)

// After ModalNavigationDrawer, add:
if (showLedgerPicker) {
    LedgerPickerSheet(
        ledgers = ledgers,
        currentLedgerId = currentLedgerId,
        onSelect = { ledger ->
            scope.launch { ledgerManager.setCurrentLedger(ledger.id, ledger.name) }
            showLedgerPicker = false
        },
        onManage = {
            showLedgerPicker = false
            navController.navigate(Routes.LEDGERS) {
                popUpTo(Routes.BILLS) { saveState = true }
                launchSingleTop = true
            }
        },
        onDismiss = { showLedgerPicker = false }
    )
}
```

- [ ] **Step 4: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/components/ Android/app/src/main/java/com/bookkeeping/app/MainActivity.kt
git commit -m "feat: add ledger selector to navigation drawer"
```

---

### Task 7: Fix LedgerScreen — real switching + edit

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/LedgerViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/LedgerScreen.kt`

**Interfaces:**
- Consumes: `LedgerManager.setCurrentLedger(id, name)`, `LedgerManager.currentLedgerId`, `LedgerRepository.updateLedger(ledgerId, name)`

- [ ] **Step 1: Update LedgerViewModel**

```kotlin
package com.bookkeeping.app.presentation.ledgers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.LedgerRepository
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LedgerUiState(
    val ledgers: List<Ledger> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val currentLedgerId: Long? = null,
    val switched: Boolean = false
)

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LedgerUiState())
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(currentLedgerId = ledgerManager.currentLedgerId.value)
        loadLedgers()
    }

    fun loadLedgers() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = ledgerRepository.getLedgers()) {
                is Result.Success -> {
                    ledgerManager.updateLedgerCache(result.data)
                    _uiState.value = _uiState.value.copy(ledgers = result.data, isLoading = false)
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun switchLedger(ledger: Ledger) {
        viewModelScope.launch {
            ledgerManager.setCurrentLedger(ledger.id, ledger.name)
            _uiState.value = _uiState.value.copy(currentLedgerId = ledger.id, switched = true)
        }
    }

    fun createLedger(name: String, type: String) {
        viewModelScope.launch {
            when (ledgerRepository.createLedger(name, type)) {
                is Result.Success -> loadLedgers()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "创建失败")
                is Result.Loading -> {}
            }
        }
    }

    fun updateLedger(id: Long, name: String) {
        viewModelScope.launch {
            when (val result = ledgerRepository.updateLedger(id, name)) {
                is Result.Success -> {
                    loadLedgers()
                    if (_uiState.value.currentLedgerId == id) {
                        ledgerManager.setCurrentLedger(id, name)
                    }
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "重命名失败")
                is Result.Loading -> {}
            }
        }
    }

    fun deleteLedger(id: Long) {
        viewModelScope.launch {
            when (ledgerRepository.deleteLedger(id)) {
                is Result.Success -> {
                    loadLedgers()
                    if (_uiState.value.currentLedgerId == id) {
                        val remaining = _uiState.value.ledgers.filter { it.id != id }
                        remaining.firstOrNull()?.let { ledgerManager.setCurrentLedger(it.id, it.name) }
                    }
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败")
                is Result.Loading -> {}
            }
        }
    }

    fun clearSwitched() { _uiState.value = _uiState.value.copy(switched = false) }
}
```

- [ ] **Step 2: Update LedgerScreen**

Replace the `modifier = Modifier.clickable { ... }` snackbar logic with actual switching:
```kotlin
modifier = Modifier.clickable { viewModel.switchLedger(ledger) }
```

Add a `LaunchedEffect` for the switched state to show a confirmation snackbar. Add an edit (rename) option via a dropdown menu on each ledger item (only for owner). The full screen keeps the existing create dialog and adds a rename dialog.

- [ ] **Step 3: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/
git commit -m "feat: enable real ledger switching and rename in LedgerScreen"
```

---

## Phase 3: Bill Enhancements

### Task 8: Bill list search and filter UI

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt`

**Interfaces:**
- Consumes: `BillListViewModel.setKeyword(keyword)`, existing `setFilter(type)`. Adds `setDateRange(start, end)`, `setCategoryId(id)`.

- [ ] **Step 1: Add date range and category filter to ViewModel**

Add to `BillListUiState`: `categoryId: Long? = null`

Add methods to `BillListViewModel`:
```kotlin
fun setDateRange(start: String?, end: String?) {
    _uiState.value = _uiState.value.copy(startDate = start, endDate = end)
    loadBills(refresh = true)
}

fun setCategoryId(categoryId: Long?) {
    _uiState.value = _uiState.value.copy(categoryId = categoryId)
    loadBills(refresh = true)
}
```

Update `loadBills()` to pass `categoryId = state.categoryId` to `getBillsUseCase`.

- [ ] **Step 2: Add search bar and filter controls to BillListScreen**

Add above the filter chips row:
```kotlin
// Search bar
var searchQuery by remember { mutableStateOf("") }
var searchActive by remember { mutableStateOf(false) }

OutlinedTextField(
    value = searchQuery,
    onValueChange = { query ->
        searchQuery = query
        // Debounce handled via LaunchedEffect below
    },
    placeholder = { Text("搜索备注...") },
    singleLine = true,
    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    trailingIcon = {
        if (searchQuery.isNotEmpty()) {
            IconButton(onClick = { searchQuery = ""; viewModel.setKeyword(null) }) {
                Icon(Icons.Default.Clear, "清除")
            }
        }
    }
)

LaunchedEffect(searchQuery) {
    kotlinx.coroutines.delay(300)
    viewModel.setKeyword(searchQuery.ifBlank { null })
}
```

Add date range and category filter buttons after the type chips row (using `TextButton` that opens a date picker dialog or category picker sheet).

- [ ] **Step 3: Add pull-to-refresh**

Wrap the `LazyColumn` content area with pull-to-refresh using Material 3's `pullToRefresh` modifier or a `SwipeRefresh` pattern using `uiState.isRefreshing`.

- [ ] **Step 4: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt
git commit -m "feat: add search, date range, category filter and pull-to-refresh to bill list"
```

---

### Task 9: Bill form attachments

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormScreen.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormViewModel.kt`

**Interfaces:**
- Consumes: `BillRepository.uploadAttachment(ledgerId, billId, file)`, `BillRepository.deleteAttachment(ledgerId, billId, attachId)`

- [ ] **Step 1: Add attachment state to BillFormViewModel**

Add to `BillFormUiState`:
```kotlin
val existingAttachments: List<BillAttachment> = emptyList(),
val pendingFiles: List<java.io.File> = emptyList(),
val removedAttachmentIds: List<Long> = emptyList()
```

Add methods:
```kotlin
fun addPendingFile(file: java.io.File) {
    _uiState.value = _uiState.value.copy(pendingFiles = _uiState.value.pendingFiles + file)
}

fun removePendingFile(index: Int) {
    _uiState.value = _uiState.value.copy(pendingFiles = _uiState.value.pendingFiles.filterIndexed { i, _ -> i != index })
}

fun removeExistingAttachment(attachId: Long) {
    _uiState.value = _uiState.value.copy(removedAttachmentIds = _uiState.value.removedAttachmentIds + attachId)
}
```

In `save()`, after successful create/update, upload pending files and delete removed attachments:
```kotlin
is Result.Success -> {
    val savedBill = result.data
    // Upload new attachments
    state.pendingFiles.forEach { file ->
        billRepository.uploadAttachment(ledgerId(), savedBill.id, file)
    }
    // Delete removed attachments
    state.removedAttachmentIds.forEach { attachId ->
        billRepository.deleteAttachment(ledgerId(), savedBill.id, attachId)
    }
    _uiState.value = _uiState.value.copy(isSaving = false, isSaved = true)
}
```

- [ ] **Step 2: Add attachment UI to BillFormScreen**

Add after the currency field, before the transfer fields:
```kotlin
// Attachments section
Spacer(modifier = Modifier.height(16.dp))
Text("附件", style = MaterialTheme.typography.titleSmall)
Spacer(modifier = Modifier.height(8.dp))

// Existing attachments (in edit mode)
val existingAttachments = uiState.existingAttachments.filter {
    it.id !in uiState.removedAttachmentIds
}

LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    items(existingAttachments.size) { index ->
        val attach = existingAttachments[index]
        // Thumbnail with remove button
        Box {
            AsyncImage(model = serverUrl + attach.fileUrl, contentDescription = attach.fileName, modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            IconButton(onClick = { viewModel.removeExistingAttachment(attach.id) }, modifier = Modifier.align(Alignment.TopEnd).size(24.dp)) {
                Icon(Icons.Default.Close, "移除", modifier = Modifier.size(16.dp))
            }
        }
    }
    items(uiState.pendingFiles.size) { index ->
        val file = uiState.pendingFiles[index]
        Box {
            AsyncImage(model = file, contentDescription = null, modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)), contentScale = ContentScale.Crop)
            IconButton(onClick = { viewModel.removePendingFile(index) }, modifier = Modifier.align(Alignment.TopEnd).size(24.dp)) {
                Icon(Icons.Default.Close, "移除", modifier = Modifier.size(16.dp))
            }
        }
    }
    item {
        // Add button
        OutlinedCard(modifier = Modifier.size(80.dp), onClick = { /* trigger picker */ }) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                Icon(Icons.Default.Add, "添加附件")
            }
        }
    }
}
```

Use `rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleMedia())` for gallery and `ActivityResultContracts.TakePicture()` for camera. Compress images before adding to pending files.

- [ ] **Step 3: Add image compression utility**

Create `Android/app/src/main/java/com/bookkeeping/app/util/ImageCompressor.kt`:
```kotlin
package com.bookkeeping.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream

object ImageCompressor {
    fun compress(context: Context, uri: Uri, maxDimension: Int = 1920, quality: Int = 80): File? {
        return try {
            val inputStream = context.contentResolver.openInputStream(uri) ?: return null
            val bitmap = BitmapFactory.decodeStream(inputStream)
            inputStream.close()

            val scale = minOf(maxDimension.toFloat() / bitmap.width, maxDimension.toFloat() / bitmap.height, 1f)
            val scaled = if (scale < 1f) Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true) else bitmap

            val file = File(context.cacheDir, "attach_${System.currentTimeMillis()}.jpg")
            FileOutputStream(file).use { out -> scaled.compress(Bitmap.CompressFormat.JPEG, quality, out) }
            if (scaled != bitmap) scaled.recycle()
            bitmap.recycle()
            file
        } catch (e: Exception) { null }
    }
}
```

- [ ] **Step 4: Verify build**

Run: `cd Android && ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 5: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormScreen.kt Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormViewModel.kt Android/app/src/main/java/com/bookkeeping/app/util/ImageCompressor.kt
git commit -m "feat: add attachment upload/delete to bill form"
```

---

### Task 10: Bill detail — attachment preview + transfer display

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailScreen.kt`

- [ ] **Step 1: Replace attachment text list with image thumbnails**

Replace the existing attachments section (which just shows file names as text) with a horizontal row of `AsyncImage` thumbnails. Add a full-screen preview dialog on tap:
```kotlin
if (bill.attachments.isNotEmpty()) {
    Spacer(modifier = Modifier.height(16.dp))
    Text("附件", style = MaterialTheme.typography.titleMedium)
    Spacer(modifier = Modifier.height(8.dp))
    var previewUrl by remember { mutableStateOf<String?>(null) }
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(bill.attachments.size) { index ->
            val attach = bill.attachments[index]
            AsyncImage(
                model = serverBaseUrl + attach.fileUrl,
                contentDescription = attach.fileName,
                modifier = Modifier.size(100.dp).clip(RoundedCornerShape(8.dp)).clickable { previewUrl = serverBaseUrl + attach.fileUrl },
                contentScale = ContentScale.Crop
            )
        }
    }
    // Full-screen preview dialog
    previewUrl?.let { url ->
        AlertDialog(onDismissRequest = { previewUrl = null }, text = {
            AsyncImage(model = url, contentDescription = null, modifier = Modifier.fillMaxWidth())
        }, confirmButton = {})
    }
}
```

The transfer info section already exists and works correctly.

- [ ] **Step 2: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailScreen.kt
git commit -m "feat: add attachment image preview to bill detail"
```

---

## Phase 4: Statistics Enhancements

### Task 11: Statistics date range and granularity controls

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsScreen.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsViewModel.kt`

**Interfaces:**
- Consumes: `StatisticsViewModel.setDateRange(start, end)`, `setGranularity(g)`. Adds `setCategoryLevel(level)`, `setTopLevel(level)`.

- [ ] **Step 1: Add level state to StatisticsViewModel**

Add to `StatisticsUiState`:
```kotlin
val categoryLevel: Int = 1,
val topLevel: Int = 1
```

Add methods:
```kotlin
fun setCategoryLevel(level: Int) {
    _uiState.value = _uiState.value.copy(categoryLevel = level)
    loadAll()
}

fun setTopLevel(level: Int) {
    _uiState.value = _uiState.value.copy(topLevel = level)
    loadAll()
}
```

Update `loadAll()` to pass `level = state.categoryLevel` to `getByCategory` and `level = state.topLevel` to `getTop`.

- [ ] **Step 2: Add date range picker to StatisticsScreen**

Add at the top of the Column, before the type filter:
```kotlin
// Date range selector
var showDateRangePicker by remember { mutableStateOf(false) }
OutlinedCard(
    onClick = { showDateRangePicker = true },
    modifier = Modifier.fillMaxWidth()
) {
    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("${uiState.startDate} ~ ${uiState.endDate}")
        Icon(Icons.Default.DateRange, "选择日期")
    }
}
```

Use Material 3 `DatePickerDialog` with `rememberDateRangePickerState()` for the range picker. On confirm, call `viewModel.setDateRange(startFormatted, endFormatted)`.

- [ ] **Step 3: Add granularity switcher for trend chart**

Before the TrendLineChart:
```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf("day" to "日", "week" to "周", "month" to "月").forEach { (value, label) ->
        FilterChip(selected = uiState.granularity == value, onClick = { viewModel.setGranularity(value) }, label = { Text(label) })
    }
}
```

- [ ] **Step 4: Add level switchers for pie and top charts**

Before PieChart:
```kotlin
Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
        FilterChip(selected = uiState.categoryLevel == level, onClick = { viewModel.setCategoryLevel(level) }, label = { Text(label) })
    }
}
```

Same pattern for TopRankChart with `uiState.topLevel` and `viewModel.setTopLevel(level)`.

- [ ] **Step 5: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/
git commit -m "feat: add date range, granularity, and level controls to statistics"
```

---

### Task 12: Compare bar chart component

**Files:**
- Create: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/components/CompareBarChart.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsScreen.kt`

- [ ] **Step 1: Create CompareBarChart composable**

Create a Canvas-based grouped bar chart (income vs expense per month), following the same pattern as the existing `TrendLineChart`:
```kotlin
package com.bookkeeping.app.presentation.statistics.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.ComparePoint

@Composable
fun CompareBarChart(data: List<ComparePoint>, modifier: Modifier = Modifier) {
    if (data.isEmpty()) return
    val incomeColor = Color(0xFF4CAF50)
    val expenseColor = Color(0xFFF44336)
    val maxValue = data.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            val barGroupWidth = size.width / data.size
            val barWidth = barGroupWidth * 0.3f
            val gap = barGroupWidth * 0.1f

            data.forEachIndexed { index, point ->
                val x = index * barGroupWidth + gap
                val incomeHeight = (point.income / maxValue * size.height).toFloat()
                val expenseHeight = (point.expense / maxValue * size.height).toFloat()

                drawRect(color = incomeColor, topLeft = Offset(x, size.height - incomeHeight), size = Size(barWidth, incomeHeight))
                drawRect(color = expenseColor, topLeft = Offset(x + barWidth + gap, size.height - expenseHeight), size = Size(barWidth, expenseHeight))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text("收入", color = incomeColor, style = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.width(16.dp))
            Text("支出", color = expenseColor, style = MaterialTheme.typography.labelSmall)
        }
    }
}
```

- [ ] **Step 2: Add to StatisticsScreen**

After the TrendLineChart section:
```kotlin
Spacer(modifier = Modifier.height(24.dp))
if (uiState.compare.isNotEmpty()) {
    Text("月度对比", style = MaterialTheme.typography.titleMedium)
    Spacer(modifier = Modifier.height(8.dp))
    CompareBarChart(data = uiState.compare)
}
```

- [ ] **Step 3: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/
git commit -m "feat: add monthly compare bar chart to statistics"
```

---

## Phase 5: Member Management + Category + Profile

### Task 13: Ledger member management

**Files:**
- Create: `Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/MemberSheet.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/LedgerViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/LedgerScreen.kt`

**Interfaces:**
- Consumes: `LedgerRepository.getMembers(ledgerId)`, `addMember(ledgerId, userId, role)`, `removeMember(ledgerId, userId)`

- [ ] **Step 1: Add member state and methods to LedgerViewModel**

Add to `LedgerUiState`:
```kotlin
val members: List<LedgerMember> = emptyList(),
val membersLoading: Boolean = false
```

Add methods:
```kotlin
fun loadMembers(ledgerId: Long) {
    viewModelScope.launch {
        _uiState.value = _uiState.value.copy(membersLoading = true)
        when (val result = ledgerRepository.getMembers(ledgerId)) {
            is Result.Success -> _uiState.value = _uiState.value.copy(members = result.data, membersLoading = false)
            is Result.Error -> _uiState.value = _uiState.value.copy(membersLoading = false)
            is Result.Loading -> {}
        }
    }
}

fun addMember(ledgerId: Long, userId: Long) {
    viewModelScope.launch {
        when (ledgerRepository.addMember(ledgerId, userId, "member")) {
            is Result.Success -> loadMembers(ledgerId)
            is Result.Error -> _uiState.value = _uiState.value.copy(error = "添加失败")
            is Result.Loading -> {}
        }
    }
}

fun removeMember(ledgerId: Long, userId: Long) {
    viewModelScope.launch {
        when (ledgerRepository.removeMember(ledgerId, userId)) {
            is Result.Success -> loadMembers(ledgerId)
            is Result.Error -> _uiState.value = _uiState.value.copy(error = "移除失败")
            is Result.Loading -> {}
        }
    }
}
```

- [ ] **Step 2: Create MemberSheet composable**

Create `MemberSheet.kt` — a `ModalBottomSheet` showing member list with role badges, an "add member" text field (user ID input), and swipe-to-remove. Only show add/remove for shared ledgers where current user is admin/owner.

- [ ] **Step 3: Add member icon to LedgerScreen ledger cards**

For shared ledgers, show a people icon button that opens the MemberSheet.

- [ ] **Step 4: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/ledgers/
git commit -m "feat: add ledger member management UI"
```

---

### Task 14: Category batch create and edit

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryScreen.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryViewModel.kt`

**Interfaces:**
- Consumes: `CategoryRepository.batchCreate(ledgerId, categories)`, `CategoryRepository.updateCategory(ledgerId, id, name, icon, sortOrder)`

- [ ] **Step 1: Add batch create and update methods to CategoryViewModel**

```kotlin
fun batchCreate(items: List<Pair<String, Long?>>) {
    viewModelScope.launch {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return@launch
        val triples = items.map { (name, parentId) -> Triple(name, _uiState.value.selectedType, parentId) }
        when (categoryRepository.batchCreate(ledgerId, triples)) {
            is Result.Success -> loadCategories()
            is Result.Error -> _uiState.value = _uiState.value.copy(error = "批量创建失败")
            is Result.Loading -> {}
        }
    }
}

fun updateCategory(id: Long, name: String, icon: String?, sortOrder: Int?) {
    viewModelScope.launch {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return@launch
        when (categoryRepository.updateCategory(ledgerId, id, name, icon, sortOrder)) {
            is Result.Success -> loadCategories()
            is Result.Error -> _uiState.value = _uiState.value.copy(error = "更新失败")
            is Result.Loading -> {}
        }
    }
}
```

- [ ] **Step 2: Add batch create dialog to CategoryScreen**

Add a "批量添加" button next to the FAB. The dialog contains a dynamic list of name fields (add/remove rows), submitting calls `viewModel.batchCreate(items)`.

- [ ] **Step 3: Add edit dialog to CategoryRow**

Add a long-press or edit icon to each category row that opens an edit dialog (name, icon, sort_order fields).

- [ ] **Step 4: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/categories/
git commit -m "feat: add category batch create and edit UI"
```

---

### Task 15: Settings — profile display, email edit, OAuth

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/settings/SettingsScreen.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/settings/SettingsViewModel.kt`

**Interfaces:**
- Consumes: `AuthRepository.updateProfile(email, avatar)`, `AuthApi.getOAuthUrl(provider)`

- [ ] **Step 1: Add email update to SettingsViewModel**

```kotlin
fun updateEmail(email: String) {
    viewModelScope.launch {
        when (authRepository.updateProfile(email, null)) {
            is Result.Success -> {
                _uiState.value = _uiState.value.copy(message = "邮箱已更新")
                loadUser()
            }
            is Result.Error -> _uiState.value = _uiState.value.copy(message = "更新失败")
            is Result.Loading -> {}
        }
    }
}
```

- [ ] **Step 2: Add email edit dialog and OAuth section to SettingsScreen**

Add an edit icon next to the email display that opens a dialog. Add an "第三方账号" section with GitHub and WeChat buttons that open a Custom Tab to the OAuth URL.

- [ ] **Step 3: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/settings/
git commit -m "feat: add email edit and OAuth binding to settings"
```

---

### Task 16: Login OAuth buttons

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/auth/LoginScreen.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/auth/LoginViewModel.kt`

- [ ] **Step 1: Add OAuth URL fetch to LoginViewModel**

```kotlin
fun getOAuthUrl(provider: String) {
    viewModelScope.launch {
        when (val result = authRepository.getOAuthUrl(provider)) {
            is Result.Success -> _uiState.value = _uiState.value.copy(oauthUrl = result.data["url"])
            is Result.Error -> {}
            is Result.Loading -> {}
        }
    }
}
```

Add `oauthUrl: String? = null` to `LoginUiState`. Add `getOAuthUrl` to `AuthRepository` interface and impl.

- [ ] **Step 2: Add OAuth buttons to LoginScreen**

Below the "没有账号？去注册" button:
```kotlin
Spacer(modifier = Modifier.height(24.dp))
HorizontalDivider()
Spacer(modifier = Modifier.height(16.dp))
Text("其他登录方式", style = MaterialTheme.typography.bodySmall)
Spacer(modifier = Modifier.height(8.dp))
Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    OutlinedButton(onClick = { viewModel.getOAuthUrl("github") }) { Text("GitHub") }
    OutlinedButton(onClick = { viewModel.getOAuthUrl("wechat") }) { Text("微信") }
}
```

Open the URL in a Custom Tab via `CustomTabsIntent`.

- [ ] **Step 3: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/auth/ Android/app/src/main/java/com/bookkeeping/app/domain/repository/AuthRepository.kt Android/app/src/main/java/com/bookkeeping/app/data/repository/AuthRepositoryImpl.kt
git commit -m "feat: add OAuth login buttons (GitHub, WeChat)"
```

---

### Task 17: Misc fixes — drawer username, server URL dynamic

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/MainActivity.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/settings/SettingsViewModel.kt`

- [ ] **Step 1: Show real username in drawer**

In `MainActivity`, fetch the user profile on startup and pass the username to `AppDrawer`:
```kotlin
var username by remember { mutableStateOf("用户") }
LaunchedEffect(tokenManager.isLoggedIn()) {
    if (tokenManager.isLoggedIn()) {
        when (val result = authRepository.getCurrentUser()) {
            is Result.Success -> username = result.data.username
            else -> {}
        }
    }
}
```

Inject `AuthRepository` into `MainActivity` and pass `username` to `AppDrawer`.

- [ ] **Step 2: Make server URL change effective without restart**

In `SettingsViewModel.updateServerUrl()`, after saving to TokenManager, trigger a Retrofit rebuild. The simplest approach: use a `MutableStateFlow<String>` in a `BaseUrlProvider` singleton that OkHttp reads via an interceptor, or recreate the Retrofit instance. Given the singleton constraint, add a `DynamicBaseUrlInterceptor` that reads from TokenManager on each request:

Create `Android/app/src/main/java/com/bookkeeping/app/data/remote/interceptor/DynamicBaseUrlInterceptor.kt`:
```kotlin
package com.bookkeeping.app.data.remote.interceptor

import com.bookkeeping.app.util.TokenManager
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import okhttp3.Response
import javax.inject.Inject

class DynamicBaseUrlInterceptor @Inject constructor(
    private val tokenManager: TokenManager
) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val original = chain.request()
        val baseUrl = tokenManager.serverUrl.let { if (it.endsWith("/")) it else "$it/" }
        val newUrl = baseUrl.toHttpUrl().newBuilder()
            .addPathSegments(original.url.encodedPath.removePrefix("/"))
            .encodedQuery(original.url.encodedQuery)
            .build()
        return chain.proceed(original.newBuilder().url(newUrl).build())
    }
}
```

Add this interceptor first in `NetworkModule.provideOkHttpClient()`. Change `provideRetrofit` to use a placeholder base URL (`http://localhost/`).

- [ ] **Step 3: Update SettingsViewModel message**

Change the message from "重启应用生效" to "服务器地址已更新":
```kotlin
fun updateServerUrl(url: String) {
    tokenManager.serverUrl = url
    _uiState.value = _uiState.value.copy(serverUrl = url, message = "服务器地址已更新")
}
```

- [ ] **Step 4: Verify build and commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/
git commit -m "fix: show real username in drawer, dynamic server URL without restart"
```

---

## Verification

After all phases are complete:

- [ ] Run full build: `cd Android && ./gradlew :app:assembleDebug`
- [ ] Run existing unit tests: `cd Android && ./gradlew :app:testDebugUnitTest`
- [ ] Manual test checklist:
  1. Register new account → auto-selects default ledger → bills page loads (no forbidden)
  2. Login → remembered ledger is restored
  3. Switch ledger via drawer → all pages reload with new data
  4. Create second ledger → switch → create bill → verify it appears in correct ledger
  5. Bill search by keyword → results filter
  6. Bill date range filter → results filter
  7. Add attachment to bill → appears in detail view
  8. Statistics date range change → charts update
  9. Statistics granularity/level switches → charts update
  10. Compare chart renders
  11. Ledger member management (shared ledger)
  12. Category batch create
  13. Settings shows real username, email edit works
  14. Server URL change takes effect immediately
