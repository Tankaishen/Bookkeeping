# Android: Category Filter Rewrite + Delete Fix Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Fix two Android bugs: (1) CategoryFilterSheet in the bill list page doesn't support parent-category selection or collapse/expand, (2) single and batch bill deletion fails silently.

**Architecture:** Three independent fixes: rewrite the CategoryFilterSheet composable to match the CategoryPickerSheet pattern (collapsible tree, any-level selection), change `ApiResponse<Unit>` to `ApiResponse<Any?>` on 7 void-returning API methods to avoid Moshi `Unit` generic parsing issues, and improve delete error messages to include the actual error detail.

**Tech Stack:** Kotlin, Jetpack Compose, Retrofit, Moshi (with KotlinJsonAdapterFactory), Hilt, JUnit 5 + Mockk for tests.

## Global Constraints

- Android app is at `Android/app/src/main/java/com/bookkeeping/app/`
- Test files are at `Android/app/src/test/java/com/bookkeeping/app/`
- Run tests with: `cd Android && ./gradlew test --tests "*.BillRepositoryImplTest" --tests "*.CategoryRepositoryImplTest"` (use `--no-daemon` if needed)
- Commit messages follow the existing pattern: `fix: <description>` or `feat: <description>`
- The project uses `@JsonClass(generateAdapter = true)` on DTOs, but the Moshi builder only registers `KotlinJsonAdapterFactory()` (reflective, not codegen)
- `ApiResponse<T>` is defined in `data/remote/dto/ApiResponse.kt` as: `data class ApiResponse<T>(val code: Int, val message: String, val data: T?)`
- `AppError` sealed class in `domain/model/AppError.kt` has: `NetworkError(message)`, `ApiError(code, message)`, `AuthError` (data object, no message), `ConflictError(message)`

---

### Task 1: Fix ApiResponse<Unit> → ApiResponse<Any?> on void-returning API methods

The `KotlinJsonAdapterFactory` (the only Moshi factory registered) may not correctly handle `Unit` as a generic type parameter when parsing `{"code":0,"message":"success","data":null}`. Changing to `Any?` uses Moshi's robust built-in `ObjectJsonAdapter`.

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt` (lines 20-21, 23-24, 26-27, 32-33, 39-40)
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/CategoryApi.kt` (lines 14, 19-20)
- Test: `Android/app/src/test/java/com/bookkeeping/app/data/repository/BillRepositoryImplTest.kt` (existing, verify still passes)

**Interfaces:**
- Consumes: `ApiResponse<T>` data class (unchanged)
- Produces: API methods now return `ApiResponse<Any?>` instead of `ApiResponse<Unit>`. Repository code (`if (r.code != 0) throw ApiException(...)`) is unaffected — it only checks `code` and `message`, never `data`.

- [ ] **Step 1: Modify BillApi.kt — change 5 methods**

Open `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt`. Change the return type of these 5 methods from `ApiResponse<Unit>` to `ApiResponse<Any?>`:

```kotlin
// Line 20-21: deleteBill
@DELETE("api/v1/ledgers/{ledgerId}/bills/{id}")
suspend fun deleteBill(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<Any?>

// Line 23-24: batchDeleteBills
@DELETE("api/v1/ledgers/{ledgerId}/bills/batch")
suspend fun batchDeleteBills(@Path("ledgerId") ledgerId: Long, @Body request: BatchDeleteRequest): ApiResponse<Any?>

// Line 26-27: restoreBill
@POST("api/v1/ledgers/{ledgerId}/bills/{id}/restore")
suspend fun restoreBill(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<Any?>

// Line 32-33: emptyTrash
@DELETE("api/v1/ledgers/{ledgerId}/bills/trash")
suspend fun emptyTrash(@Path("ledgerId") ledgerId: Long): ApiResponse<Any?>

// Line 39-40: deleteAttachment
@DELETE("api/v1/ledgers/{ledgerId}/bills/{id}/attachments/{attachId}")
suspend fun deleteAttachment(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long, @Path("attachId") attachId: Long): ApiResponse<Any?>
```

Leave the other methods (`getBills`, `createBill`, `getBill`, `updateBill`, `getTrash`, `uploadAttachment`) unchanged — they return `ApiResponse<BillListResponse>`, `ApiResponse<BillDto>`, or `ApiResponse<AttachmentDto>`.

- [ ] **Step 2: Modify CategoryApi.kt — change 2 methods**

Open `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/CategoryApi.kt`. Change these 2 methods:

```kotlin
// Line 14: batchCreateCategories
@POST("api/v1/ledgers/{ledgerId}/categories/batch")
suspend fun batchCreateCategories(@Path("ledgerId") ledgerId: Long, @Body request: BatchCreateCategoryRequest): ApiResponse<Any?>

// Line 19-20: deleteCategory
@DELETE("api/v1/ledgers/{ledgerId}/categories/{id}")
suspend fun deleteCategory(@Path("ledgerId") ledgerId: Long, @Path("id") id: Long): ApiResponse<Any?>
```

- [ ] **Step 3: Run existing tests to verify they still pass**

Run:
```bash
cd Android && ./gradlew test --tests "*.BillRepositoryImplTest" --tests "*.CategoryRepositoryImplTest" --no-daemon
```

Expected: All tests PASS. The existing tests mock the API methods and return `ApiResponse(0, "success", null)` or `ApiResponse(1, "fail", null)`. Kotlin infers these as `ApiResponse<Any?>` from the method return type, so the mocks work without changes.

If any test fails with a type mismatch, update the mock return value to explicitly specify the type: `ApiResponse<Any?>(0, "success", null)`.

- [ ] **Step 4: Commit**

```bash
cd Android && git add app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt app/src/main/java/com/bookkeeping/app/data/remote/api/CategoryApi.kt
git commit -m "fix: 将 void 返回的 API 方法从 ApiResponse<Unit> 改为 ApiResponse<Any?> 避免 Moshi 解析问题"
```

---

### Task 2: Improve delete error messages to include actual error detail

The current error messages are just "删除失败" and "批量删除失败" with no detail. The `AppError` sealed class has `message` on `NetworkError`, `ApiError`, `ConflictError` but not on `AuthError` (which is a `data object`). Use a `when` expression to handle all variants.

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt` (line 59)
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt` (lines 177, 226)

**Interfaces:**
- Consumes: `AppError` sealed class from `domain/model/AppError.kt` (unchanged)
- Produces: More descriptive error strings in `BillDetailUiState.error` and `BillListUiState.error`

- [ ] **Step 1: Modify BillDetailViewModel.kt — improve single delete error**

Open `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt`. Find the `deleteBill()` method (lines 55-63). The current code uses `when (billRepository.deleteBill(...))` without binding the result, so `result.error` is not accessible. Replace the ENTIRE `deleteBill()` method:

Replace:
```kotlin
    fun deleteBill() {
        viewModelScope.launch {
            when (billRepository.deleteBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(isDeleted = true)
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败")
                is Result.Loading -> {}
            }
        }
    }
```

With:
```kotlin
    fun deleteBill() {
        viewModelScope.launch {
            when (val result = billRepository.deleteBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(isDeleted = true)
                is Result.Error -> {
                    val msg = when (val err = result.error) {
                        is AppError.NetworkError -> err.message
                        is AppError.ApiError -> err.message
                        is AppError.ConflictError -> err.message
                        is AppError.AuthError -> "登录已过期，请重新登录"
                    }
                    _uiState.value = _uiState.value.copy(error = "删除失败: $msg")
                }
                is Result.Loading -> {}
            }
        }
    }
```

Add the import at the top of the file (the file currently imports `com.bookkeeping.app.domain.model.Bill` and `com.bookkeeping.app.domain.model.Result` but NOT `AppError`):
```kotlin
import com.bookkeeping.app.domain.model.AppError
```

- [ ] **Step 2: Modify BillListViewModel.kt — improve single delete error**

Open `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt`. Find the `deleteBill(billId: Long)` method (lines 167-182). The current `when` doesn't bind the result. Replace the ENTIRE method:

Replace:
```kotlin
    fun deleteBill(billId: Long) {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        viewModelScope.launch {
            val state = _uiState.value
            when (deleteBillUseCase(ledgerId, billId)) {
                is Result.Success -> {
                    _uiState.value = state.copy(bills = state.bills.filter { it.id != billId })
                }
                is Result.Error -> {
                    _uiState.value = state.copy(error = "删除失败")
                }
                is Result.Loading -> {}
            }
        }
    }
```

With:
```kotlin
    fun deleteBill(billId: Long) {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        viewModelScope.launch {
            val state = _uiState.value
            when (val result = deleteBillUseCase(ledgerId, billId)) {
                is Result.Success -> {
                    _uiState.value = state.copy(bills = state.bills.filter { it.id != billId })
                }
                is Result.Error -> {
                    val msg = when (val err = result.error) {
                        is com.bookkeeping.app.domain.model.AppError.NetworkError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ApiError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ConflictError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.AuthError -> "登录已过期，请重新登录"
                    }
                    _uiState.value = state.copy(error = "删除失败: $msg")
                }
                is Result.Loading -> {}
            }
        }
    }
```

Note: This file already uses fully-qualified `com.bookkeeping.app.domain.model.AppError.*` names in the `loadBills` method (lines 127-128), so we use the same style here for consistency.

- [ ] **Step 3: Modify BillListViewModel.kt — improve batch delete error**

In the same file, find the `batchDeleteSelected()` method (lines 207-231). The current `when` doesn't bind the result. Replace the ENTIRE method:

Replace:
```kotlin
    fun batchDeleteSelected() {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        val ids = _uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBatchDeleting = true)
            when (batchDeleteBillsUseCase(ledgerId, ids)) {
                is Result.Success -> {
                    val state = _uiState.value
                    _uiState.value = state.copy(
                        bills = state.bills.filter { it.id !in state.selectedIds },
                        selectionMode = false,
                        selectedIds = emptySet(),
                        isBatchDeleting = false
                    )
                }
                is Result.Error -> {
                    // 失败时保留多选状态以便重试
                    _uiState.value = _uiState.value.copy(isBatchDeleting = false, error = "批量删除失败")
                }
                is Result.Loading -> {}
            }
        }
    }
```

With:
```kotlin
    fun batchDeleteSelected() {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        val ids = _uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBatchDeleting = true)
            when (val result = batchDeleteBillsUseCase(ledgerId, ids)) {
                is Result.Success -> {
                    val state = _uiState.value
                    _uiState.value = state.copy(
                        bills = state.bills.filter { it.id !in state.selectedIds },
                        selectionMode = false,
                        selectedIds = emptySet(),
                        isBatchDeleting = false
                    )
                }
                is Result.Error -> {
                    // 失败时保留多选状态以便重试
                    val msg = when (val err = result.error) {
                        is com.bookkeeping.app.domain.model.AppError.NetworkError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ApiError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ConflictError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.AuthError -> "登录已过期，请重新登录"
                    }
                    _uiState.value = _uiState.value.copy(isBatchDeleting = false, error = "批量删除失败: $msg")
                }
                is Result.Loading -> {}
            }
        }
    }
```

- [ ] **Step 4: Verify compilation**

Run:
```bash
cd Android && ./gradlew compileDebugKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL. If there are compilation errors, fix them before proceeding.

- [ ] **Step 5: Commit**

```bash
cd Android && git add app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt
git commit -m "fix: 账单删除失败时显示具体错误信息而非通用提示"
```

---

### Task 3: Rewrite CategoryFilterSheet as collapsible tree with any-level selection

The current `CategoryFilterSheet` renders parent categories as non-clickable `Text` labels and shows all categories in a flat list. Rewrite it to match the `CategoryPickerSheet` pattern from `BillFormScreen.kt` — collapsible tree with expand/collapse arrows, any level selectable.

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt` (the `CategoryFilterSheet` composable, lines 390-452)

**Interfaces:**
- Consumes: `Category` domain model (`id: Long, name: String, type: String, parentId: Long?, icon: String?, sortOrder: Int?, children: List<Category>`)
- Produces: The same callback signature `onSelect: (Long?) -> Unit` — no changes to the call site

- [ ] **Step 1: Rewrite the CategoryFilterSheet composable**

Open `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt`. Find the `CategoryFilterSheet` composable function (starts around line 390). Replace the ENTIRE function body with the new implementation below.

The old function signature stays the same:
```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilterSheet(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit
)
```

Replace the entire function body with:

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryFilterSheet(
    categories: List<Category>,
    selectedCategoryId: Long?,
    onSelect: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var expandedIds by remember { mutableStateOf(setOf<Long>()) }

    fun toggle(id: Long) {
        expandedIds = if (expandedIds.contains(id)) expandedIds - id else expandedIds + id
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
        ) {
            Text("筛选分类", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))

            // "All" option to clear filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelect(null) }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "全部分类",
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (selectedCategoryId == null) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface
                )
            }

            if (categories.isEmpty()) {
                Text(
                    text = "暂无分类",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            categories.forEach { parent ->
                // 一级：点名称选中；点箭头展开/收起二级
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(parent.id) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = parent.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (selectedCategoryId == parent.id) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 8.dp)
                    )
                    if (parent.children.isNotEmpty()) {
                        IconButton(onClick = { toggle(parent.id) }, modifier = Modifier.size(36.dp)) {
                            Icon(
                                if (expandedIds.contains(parent.id)) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (expandedIds.contains(parent.id)) "收起" else "展开"
                            )
                        }
                    }
                }

                if (expandedIds.contains(parent.id)) {
                    parent.children.forEach { child ->
                        // 二级：点名称选中；有三级子级时箭头控制展开/收起
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp)
                                .clickable { onSelect(child.id) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = if (selectedCategoryId == child.id) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(vertical = 8.dp)
                            )
                            if (child.children.isNotEmpty()) {
                                IconButton(onClick = { toggle(child.id) }, modifier = Modifier.size(36.dp)) {
                                    Icon(
                                        if (expandedIds.contains(child.id)) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                        contentDescription = if (expandedIds.contains(child.id)) "收起" else "展开"
                                    )
                                }
                            }
                        }

                        if (expandedIds.contains(child.id)) {
                            // 三级：叶子节点
                            child.children.forEach { leaf ->
                                TextButton(
                                    onClick = { onSelect(leaf.id) },
                                    modifier = Modifier.padding(start = 48.dp)
                                ) {
                                    Text(
                                        text = leaf.name,
                                        color = if (selectedCategoryId == leaf.id) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
```

- [ ] **Step 2: Add missing imports if needed**

The `CategoryFilterSheet` now uses `verticalScroll`, `rememberScrollState`, `clickable`, `ExpandLess`, `ExpandMore`, and `IconButton`. Check the existing imports at the top of `BillListScreen.kt`. Add any that are missing:

```kotlin
import androidx.compose.foundation.clickable          // may already exist
import androidx.compose.foundation.rememberScrollState // may already exist
import androidx.compose.foundation.verticalScroll      // may already exist
import androidx.compose.material.icons.Icons           // already exists (line 9)
import androidx.compose.material.icons.filled.ExpandLess // NEW - add this
import androidx.compose.material.icons.filled.ExpandMore // NEW - add this
```

The existing imports include `Icons`, `Icons.Default.Add`, `Icons.Default.Clear`, `Icons.Default.DateRange`, `Icons.Default.Search`. Add `ExpandLess` and `ExpandMore` to the existing `import androidx.compose.material.icons.Icons` block.

- [ ] **Step 3: Verify compilation**

Run:
```bash
cd Android && ./gradlew compileDebugKotlin --no-daemon
```

Expected: BUILD SUCCESSFUL.

- [ ] **Step 4: Run all tests**

Run:
```bash
cd Android && ./gradlew test --no-daemon
```

Expected: All tests PASS. No test changes needed — the `CategoryFilterSheet` is a UI composable with no existing unit tests.

- [ ] **Step 5: Commit**

```bash
cd Android && git add app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt
git commit -m "fix: 账单列表分类筛选改为可折叠树形结构，支持任意层级选择"
```

---

## Self-Review Checklist

After all tasks are complete, verify:

- [ ] Open the Android app → bill list page → tap "分类筛选" → verify: parent categories are clickable, expand/collapse arrows work, any level (parent/child/leaf) can be selected, "全部分类" clears the filter.
- [ ] Open a bill → tap delete icon → confirm → verify: bill is removed from the list (or the error message shows the specific error if it still fails).
- [ ] Open bill list → long-press a bill → select multiple → tap delete → verify: bills are removed (or the error message shows the specific error).
- [ ] If delete still fails after the `ApiResponse<Any?>` fix, the improved error message will now show the actual error (e.g., "删除失败: 网络连接失败，请检查网络" or "删除失败: bill not found"), which will help diagnose the remaining issue.
