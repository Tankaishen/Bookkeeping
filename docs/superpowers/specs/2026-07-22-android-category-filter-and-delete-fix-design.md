# Android: Category Filter Sheet Rewrite + Delete Failure Fix

## Date: 2026-07-22

## Background

Two bugs reported on the Android mobile app:

1. **Category filter in bill list page**: The `CategoryFilterSheet` (used to filter bills by category on the bill list page) only allows selecting child/leaf categories. Parent categories are non-clickable labels, there is no collapse/expand functionality, and intermediate children with their own sub-categories are hidden.

2. **Delete failure**: Both single delete (from bill detail screen) and batch delete (from bill list screen) fail with a generic "删除失败" error. The server is running from the latest Go source code, so the issue is on the Android client side.

## Root Cause Analysis

### Issue 1: CategoryFilterSheet

The `CategoryFilterSheet` composable in `BillListScreen.kt` renders categories as a flat list:

- Parent categories are plain `Text` composables (non-clickable) — they serve as section headers only.
- Children are rendered as `TextButton`s, but only if they have no children of their own (leaf nodes).
- If a child has its own children, only the leaf grandchildren are shown (with "childName > leafName" format). The intermediate child itself is not shown or selectable.
- There is no collapse/expand functionality — all categories are visible at once.

This is inconsistent with the `CategoryPickerSheet` in `BillFormScreen.kt` (the "记一笔" form), which was already fixed in commit `62a2e69` to support selecting at any level with a collapsible tree.

### Issue 2: Delete Failure

The delete API methods in `BillApi.kt` return `ApiResponse<Unit>`:

```kotlin
@DELETE("api/v1/ledgers/{ledgerId}/bills/{id}")
suspend fun deleteBill(...): ApiResponse<Unit>
```

The Moshi instance is configured with only `KotlinJsonAdapterFactory()`:

```kotlin
fun provideMoshi(): Moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
```

When the server returns `{"code":0,"message":"success","data":null}`, Moshi must parse the `data` field as `Unit?`. The `KotlinJsonAdapterFactory` creates a reflective adapter for `ApiResponse<Unit>`, which needs to handle the `Unit` type parameter. `Unit` is a Kotlin singleton object with no properties — the reflective adapter may not handle this correctly, causing a parsing exception that is caught by `safeApiCall` as a generic `Exception` and returned as `Result.Error(AppError.NetworkError(...))`.

Additionally, the `BillDetailViewModel` and `BillListViewModel` show only a generic "删除失败" message for all error types, making it impossible to diagnose the specific failure.

## Design

### Fix 1: Rewrite CategoryFilterSheet

**File:** `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt`

Rewrite the `CategoryFilterSheet` composable to match the `CategoryPickerSheet` pattern from `BillFormScreen.kt`.

**New behavior:**

- "全部分类" option at the top (preserved) — clears the category filter.
- Collapsible 3-level tree:
  - Level 1 (parent): Row with `clickable` modifier (selects the parent) + `IconButton` arrow (expands/collapses children). Indentation: 0dp.
  - Level 2 (child): Row with `clickable` modifier (selects the child) + `IconButton` arrow (expands/collapses leaves). Indentation: 24dp.
  - Level 3 (leaf): `TextButton` (selects the leaf, displayed as "childName > leafName"). Indentation: 48dp.
- Local `expandedIds: Set<Long>` state tracks which nodes are expanded.
- Selected category highlighted with `MaterialTheme.colorScheme.primary`.
- Parent/child rows with no children don't show the expand/collapse arrow.
- Uses `verticalScroll` for long lists.

**Call site unchanged:** The `BillListScreen` already calls `CategoryFilterSheet(categories, selectedCategoryId, onSelect, onDismiss)`. No changes to the call site.

**No ViewModel changes needed:** `BillListViewModel.loadCategories()` already loads all categories without a type filter, which is appropriate for the filter sheet (the user may want to filter by any category regardless of bill type).

### Fix 2: Change ApiResponse<Unit> to ApiResponse<Any?>

**Files:**

1. `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt`:
   - `deleteBill`: `ApiResponse<Unit>` → `ApiResponse<Any?>`
   - `batchDeleteBills`: `ApiResponse<Unit>` → `ApiResponse<Any?>`
   - `restoreBill`: `ApiResponse<Unit>` → `ApiResponse<Any?>`
   - `emptyTrash`: `ApiResponse<Unit>` → `ApiResponse<Any?>`
   - `deleteAttachment`: `ApiResponse<Unit>` → `ApiResponse<Any?>`

2. `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/CategoryApi.kt`:
   - `deleteCategory`: `ApiResponse<Unit>` → `ApiResponse<Any?>`
   - `batchCreateCategories`: `ApiResponse<Unit>` → `ApiResponse<Any?>`

**Why this works:** `Any?` uses Moshi's built-in `ObjectJsonAdapter`, which handles any JSON value (including `null`) robustly. This avoids the potential reflective adapter issue with `Unit` as a generic type parameter. The repository code (`if (r.code != 0) throw ApiException(...)`) works regardless of the `data` field type — it only checks `code` and `message`.

**No repository changes needed:** `BillRepositoryImpl` and `CategoryRepositoryImpl` check `r.code != 0` and don't use `r.data`. The `safeApiCall` block returns `Unit` (the implicit return of the lambda body). This is unaffected by the `data` field type.

### Fix 3: Improve Delete Error Messages

The `AppError` sealed class has four variants. `NetworkError`, `ApiError`, and `ConflictError` have a `message` property, but `AuthError` is a `data object` with no `message` property. The error message code must use a `when` expression to handle all variants, following the existing pattern in `BillFormViewModel.save()`.

**Files:**

1. `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt`:
   - Change `error = "删除失败"` to:
   ```kotlin
   error = "删除失败: " + when (val err = result.error) {
       is AppError.NetworkError -> err.message
       is AppError.ApiError -> err.message
       is AppError.ConflictError -> err.message
       is AppError.AuthError -> "登录已过期，请重新登录"
   }
   ```

2. `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt`:
   - Single delete: Change `error = "删除失败"` to the same `when` pattern with `"删除失败: "` prefix.
   - Batch delete: Change `error = "批量删除失败"` to the same `when` pattern with `"批量删除失败: "` prefix.

**Why:** The `AppError` sealed class has a `message` property on `NetworkError`, `ApiError`, and `ConflictError`, but `AuthError` is a `data object` without a `message` property. Using a `when` expression ensures all variants are handled and the actual error is visible to the user.

## Files Changed Summary

| File | Change |
|------|--------|
| `BillListScreen.kt` | Rewrite `CategoryFilterSheet` composable |
| `BillApi.kt` | Change 5 methods: `ApiResponse<Unit>` → `ApiResponse<Any?>` |
| `CategoryApi.kt` | Change 2 methods: `ApiResponse<Unit>` → `ApiResponse<Any?>` |
| `BillDetailViewModel.kt` | Improve delete error message |
| `BillListViewModel.kt` | Improve single + batch delete error messages |

**No server-side changes.** No new files. No dependency changes.

## Testing

- Manual test: Open bill list → tap "分类筛选" → verify collapsible tree, any level selectable, parent categories selectable.
- Manual test: Open a bill → tap delete → confirm → verify bill is removed and no error shown.
- Manual test: Open bill list → long-press a bill → select multiple → tap delete → verify bills removed.
- Existing unit tests in `BillRepositoryImplTest.kt` and `CategoryRepositoryImplTest.kt` should still pass (they mock the API, so the return type change doesn't affect them).
