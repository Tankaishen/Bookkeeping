# Android 记账本 App 体验完善与缺陷修复 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 修复横跨"记一笔 / 统计 / 分类管理 / 账单"四个区域的 11 项体验问题，核心是建立"返回即刷新"的数据同步地基，并新增分类可折叠选择器、统计按需加载、分类管理完整表单、账单长按批量删除。

**Architecture:** 在现有 Clean 架构（data/domain/presentation + MVVM + StateFlow + Hilt）内修改。数据同步采用页面生命周期驱动（`DisposableEffect` + `LifecycleEventObserver` 监听 `ON_RESUME`）；统计页拆分为分区块按需加载并以请求序号丢弃过期响应；服务端新增一个批量软删除接口（Gin 静态路由，注册于 `/:id` 通配符之前）。

**Tech Stack:** Kotlin 1.9.22 / Jetpack Compose（BOM 2024.02.00）/ Material 3 / Hilt 2.50 / Retrofit+Moshi / lifecycle 2.7.0 / JUnit5+MockK+coroutines-test；服务端 Go/Gin v1.12 + GORM。

## Global Constraints

- 编译验证命令（Android）：`cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
- 单元测试命令（Android）：`cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:testDebugUnitTest --quiet`
- 服务端构建/测试命令：`cd server && go build ./... && go test ./...`
- 每个任务完成后单独提交（commit），提交信息使用 `feat:` / `fix:` 前缀。
- 不新增架构层；UI 文案使用中文；新增可空 DTO 字段不得破坏既有反序列化（Moshi codegen，字段均可为 null 或有默认值）。
- 服务端软删除语义与单条删除一致（进回收站，`gorm.DeletedAt`），并记录操作日志。

---

## File Structure

**修改的文件：**

| 文件 | 责任 |
|---|---|
| `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt` | 详情页状态；改为保留旧数据的重载 + clearError |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailScreen.kt` | ON_RESUME 重载接线 + Snackbar 错误展示 |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt` | 列表状态；新增 onResume() 首载去重、多选状态、批量删除 |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt` | ON_RESUME 刷新接线、多选工具条、长按多选、批量删除确认框 |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormScreen.kt` | 重写 `CategoryPickerSheet` 为可折叠分组 |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsViewModel.kt` | 拆分 5 个分区块加载函数 + 分区块 loading 标志 + 请求序号 |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsScreen.kt` | 层级 chip 移出条件块、空状态占位、分区块 loading |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryScreen.kt` | 完整添加表单（名称/图标/父级/排序）、带文字按钮、批量默认 1 行 |
| `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryViewModel.kt` | `createCategory` 透传 icon/parentId/sortOrder |
| `Android/app/src/main/java/com/bookkeeping/app/data/remote/dto/CategoryDtos.kt` | `CreateCategoryRequest` 增加 `sort_order` |
| `Android/app/src/main/java/com/bookkeeping/app/data/remote/dto/BillDtos.kt` | 新增 `BatchDeleteRequest` |
| `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt` | 新增 `batchDeleteBills` |
| `Android/app/src/main/java/com/bookkeeping/app/data/repository/BillRepositoryImpl.kt` | 实现 `batchDeleteBills` |
| `Android/app/src/main/java/com/bookkeeping/app/data/repository/CategoryRepositoryImpl.kt` | `createCategory` 透传 sortOrder |
| `Android/app/src/main/java/com/bookkeeping/app/domain/repository/BillRepository.kt` | 接口增加 `batchDeleteBills` |
| `Android/app/src/main/java/com/bookkeeping/app/domain/repository/CategoryRepository.kt` | `createCategory` 签名增加 sortOrder |
| `server/internal/bill/handler.go` | `BatchDelete` handler + 路由 |
| `server/internal/bill/service.go` | `BatchSoftDelete` + `dedupeUintIDs` |
| `server/internal/bill/repository.go` | `FindActiveIDsInLedger` + `SoftDeleteMany` |

**新增的文件：**

| 文件 | 责任 |
|---|---|
| `Android/app/src/main/java/com/bookkeeping/app/domain/usecase/bill/BatchDeleteBillsUseCase.kt` | 批量删除用例（与既有 DeleteBillUseCase 同构） |
| `Android/app/src/test/java/com/bookkeeping/app/data/repository/CategoryRepositoryImplTest.kt` | createCategory 透传 sort_order 的单测 |

**测试修改：**

| 文件 | 责任 |
|---|---|
| `Android/app/src/test/java/com/bookkeeping/app/data/repository/BillRepositoryImplTest.kt` | 增加 batchDeleteBills 成功/失败两个用例 |
| `server/internal/bill/service_test.go` | 增加 `TestDedupeUintIDs` |

---

## Task 1: 账单详情页 — ON_RESUME 重载与错误展示（第一部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailScreen.kt`

**Interfaces:**
- Consumes: `billRepository.getBill(ledgerId, billId): Result<Bill>`（既有）
- Produces: `BillDetailViewModel.loadBill()`（供 Screen 在 ON_RESUME 调用）、`BillDetailViewModel.clearError()`（供 Snackbar 消费后清除）

- [ ] **Step 1: 修改 BillDetailViewModel — 移除 init 加载，loadBill 保留旧数据，新增 clearError**

将 `BillDetailViewModel.kt` 中第 41–63 行替换为：

```kotlin
    fun loadBill() {
        viewModelScope.launch {
            // 已有旧数据时继续展示旧数据，加载完成后原地更新（避免从编辑页返回时整屏闪烁）
            if (_uiState.value.bill == null) {
                _uiState.value = _uiState.value.copy(isLoading = true)
            }
            when (val result = billRepository.getBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(bill = result.data, isLoading = false, error = null)
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun deleteBill() {
        viewModelScope.launch {
            when (billRepository.deleteBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(isDeleted = true)
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败")
                is Result.Loading -> {}
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
```

注意：删除原有的 `init { loadBill() }`（第 41 行）。加载改由 Screen 侧的 ON_RESUME 触发，首次进入页面时 Navigation Compose 会使目的地进入 RESUMED 状态，因此首次也会加载，且之后每次返回都会重载。

- [ ] **Step 2: 修改 BillDetailScreen — 添加 ON_RESUME 观察者与 Snackbar**

在 `BillDetailScreen.kt` 顶部追加 import：

```kotlin
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
```

在 `BillDetailScreen` 函数体内，`var showDeleteDialog by remember { mutableStateOf(false) }`（第 34 行）之后插入：

```kotlin
    val snackbarHostState = remember { SnackbarHostState() }

    // 页面每次可见（含首次进入与从编辑页返回）时重载账单
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.loadBill()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }
```

并在 `Scaffold(` 的参数中，`topBar = { ... }` 之后追加：

```kotlin
        snackbarHost = { SnackbarHost(snackbarHostState) },
```

- [ ] **Step 3: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL（无输出即成功）

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailViewModel.kt Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillDetailScreen.kt
git commit -m "fix: 账单详情页返回时自动重载并展示删除失败提示"
```

---

## Task 2: 账单列表页 — ON_RESUME 刷新与首载去重（第一部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt`

**Interfaces:**
- Consumes: 既有 `refresh()`（`BillListViewModel.kt:121`）
- Produces: `BillListViewModel.onResume()`（首次进入跳过、其后每次返回调用 `refresh()`）

- [ ] **Step 1: BillListViewModel — 增加首载标记与 onResume()**

在 `BillListViewModel` 类体内，`private val _uiState = ...`（第 43 行）之后插入：

```kotlin
    // 首次进入由 init 中的账本监听负责加载；首次加载完成后，其后每次 ON_RESUME 都刷新
    private var hasLoadedOnce = false

    /** 页面（重新）可见时调用。首次进入跳过（避免与 init 加载重复请求），其后返回时刷新最新数据。 */
    fun onResume() {
        if (hasLoadedOnce) {
            refresh()
        }
    }
```

在 `loadBills` 的 `is Result.Success ->` 分支中，`val pageData = result.data` 之前插入一行：

```kotlin
                    hasLoadedOnce = true
```

在 `is Result.Error ->` 分支中，`_uiState.value = _uiState.value.copy(` 之前插入一行：

```kotlin
                    hasLoadedOnce = true
```

- [ ] **Step 2: BillListScreen — 添加 ON_RESUME 观察者**

在 `BillListScreen.kt` 顶部追加 import：

```kotlin
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
```

在 `BillListScreen` 函数体内，`val pullToRefreshState = rememberPullToRefreshState()`（第 50 行）之后插入：

```kotlin
    // 从详情/编辑/新建页返回时刷新列表（删除、修改、新建后立即可见）
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val lifecycle = lifecycleOwner.lifecycle
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onResume()
            }
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }
```

- [ ] **Step 3: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt
git commit -m "fix: 账单列表页返回时自动刷新（新建/编辑/删除后立即可见）"
```

---

## Task 3: 记一笔 — 分类选择器重写为可折叠分组（第二部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormScreen.kt`（替换第 259–295 行的 `CategoryPickerSheet`）

**Interfaces:**
- Consumes: `Category(id, name, type, parentId, icon, sortOrder, children)` 树（`domain/model/Category.kt`）
- Produces: `CategoryPickerSheet(categories, onSelect: (Long, String) -> Unit, onDismiss)` — 签名不变，调用方（`BillFormScreen.kt:245-256`）无需改动

交互规则（用户已确认"可折叠分组"方案）：
- 一级：点名称 = 选中该父分类；行尾箭头 = 展开/收起其二级（无子级则不显示箭头）。
- 二级（展开后缩进）：点名称 = 选中二级本身；若有三级子级，箭头控制三级展开/收起。
- 三级（再缩进）：叶子，点名称选中，显示名 `"二级名 > 三级名"`。
- 默认全部收起；展开状态记录于 `remember { mutableStateOf(setOf<Long>()) }`。
- 无任何分类时显示"暂无分类"提示。

- [ ] **Step 1: 追加 import**

在 `BillFormScreen.kt` 顶部追加：

```kotlin
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
```

（`rememberScrollState`、`verticalScroll`、`Alignment`、`IconButton`、`Icon`、`TextButton` 均已存在。）

- [ ] **Step 2: 替换 CategoryPickerSheet**

将 `BillFormScreen.kt` 第 259–295 行（整个 `CategoryPickerSheet` 函数）替换为：

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryPickerSheet(
    categories: List<Category>,
    onSelect: (Long, String) -> Unit,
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
            Text("选择分类", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(8.dp))

            if (categories.isEmpty()) {
                Text(
                    text = "暂无分类，请先在分类管理中添加",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            }

            categories.forEach { parent ->
                // 一级：点名称直接选中；点箭头展开/收起二级
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(parent.id, parent.name) }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = parent.name,
                        style = MaterialTheme.typography.titleMedium,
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
                        // 二级：点名称选中二级本身；有三级子级时箭头控制三级展开/收起
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 24.dp)
                                .clickable { onSelect(child.id, child.name) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = child.name,
                                style = MaterialTheme.typography.bodyLarge,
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
                            // 三级：叶子节点，显示名 "二级名 > 三级名"
                            child.children.forEach { leaf ->
                                TextButton(
                                    onClick = { onSelect(leaf.id, "${child.name} > ${leaf.name}") },
                                    modifier = Modifier.padding(start = 48.dp)
                                ) { Text(leaf.name) }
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

- [ ] **Step 3: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 4: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillFormScreen.kt
git commit -m "feat: 分类选择器改为可折叠分组，任意层级可选"
```

---

## Task 4: 统计 — ViewModel 分区块按需加载（第三部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsViewModel.kt`（整体重写）

**Interfaces:**
- Consumes: `GetStatisticsUseCase.getSummary/getByCategory/getTrend/getCompare/getTop`（签名见 `domain/usecase/statistics/GetStatisticsUseCase.kt`）
- Produces: `StatisticsUiState` 新增 `summaryLoading`/`categoryLoading`/`trendLoading`/`compareLoading`/`topLoading` 五个分区块标志；`loadAll()` 保留（供 init 与日期范围变更使用）

加载映射表（设计规格）：

| 触发 | 重载接口 |
|---|---|
| `setGranularity` | getTrend |
| `setCategoryLevel` | getByCategory |
| `setTopLevel` | getTop |
| `setType` | getSummary + getByCategory + getTop |
| `setDateRange` | 全部 5 个 |

竞态处理：每个区块维护自增请求序号，响应回来时序号已过期则丢弃（不写状态）。

- [ ] **Step 1: 整体重写 StatisticsViewModel.kt**

将文件完整替换为：

```kotlin
package com.bookkeeping.app.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.*
import com.bookkeeping.app.domain.usecase.statistics.GetStatisticsUseCase
import com.bookkeeping.app.util.DateUtils
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatisticsUiState(
    val summary: Summary? = null,
    val categoryStats: List<CategoryStat> = emptyList(),
    val trend: List<TrendPoint> = emptyList(),
    val compare: List<ComparePoint> = emptyList(),
    val topCategories: List<TopCategory> = emptyList(),
    val isLoading: Boolean = false,
    val summaryLoading: Boolean = false,
    val categoryLoading: Boolean = false,
    val trendLoading: Boolean = false,
    val compareLoading: Boolean = false,
    val topLoading: Boolean = false,
    val error: String? = null,
    val startDate: String = DateUtils.startOfMonth(),
    val endDate: String = DateUtils.endOfMonth(),
    val type: String = "expense",
    val granularity: String = "day",
    val categoryLevel: Int = 1,
    val topLevel: Int = 1
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val getStatisticsUseCase: GetStatisticsUseCase,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    // 请求序号：快速切换时丢弃过期响应，避免旧数据闪现
    private var summarySeq = 0
    private var categorySeq = 0
    private var trendSeq = 0
    private var compareSeq = 0
    private var topSeq = 0

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadAll()
                }
            }
        }
    }

    /** 全量加载：首次进入、切换账本、修改日期范围。仅在完全无数据时显示整屏 loading。 */
    fun loadAll() {
        if (_uiState.value.summary == null && _uiState.value.trend.isEmpty()) {
            _uiState.value = _uiState.value.copy(isLoading = true)
        }
        loadSummary()
        loadCategory()
        loadTrend()
        loadCompare()
        loadTop()
    }

    fun setDateRange(start: String, end: String) {
        _uiState.value = _uiState.value.copy(startDate = start, endDate = end)
        loadAll()
    }

    fun setType(type: String) {
        _uiState.value = _uiState.value.copy(type = type)
        loadSummary()
        loadCategory()
        loadTop()
    }

    fun setGranularity(granularity: String) {
        _uiState.value = _uiState.value.copy(granularity = granularity)
        loadTrend()
    }

    fun setCategoryLevel(level: Int) {
        _uiState.value = _uiState.value.copy(categoryLevel = level)
        loadCategory()
    }

    fun setTopLevel(level: Int) {
        _uiState.value = _uiState.value.copy(topLevel = level)
        loadTop()
    }

    private fun loadSummary() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++summarySeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(summaryLoading = true)
            when (val r = getStatisticsUseCase.getSummary(ledgerId, state.startDate, state.endDate, state.type)) {
                is Result.Success -> if (seq == summarySeq) {
                    _uiState.value = _uiState.value.copy(summary = r.data, summaryLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == summarySeq) {
                    _uiState.value = _uiState.value.copy(summaryLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadCategory() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++categorySeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(categoryLoading = true)
            when (val r = getStatisticsUseCase.getByCategory(ledgerId, state.startDate, state.endDate, state.type, level = state.categoryLevel)) {
                is Result.Success -> if (seq == categorySeq) {
                    _uiState.value = _uiState.value.copy(categoryStats = r.data, categoryLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == categorySeq) {
                    _uiState.value = _uiState.value.copy(categoryLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadTrend() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++trendSeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(trendLoading = true)
            when (val r = getStatisticsUseCase.getTrend(ledgerId, state.startDate, state.endDate, state.granularity)) {
                is Result.Success -> if (seq == trendSeq) {
                    _uiState.value = _uiState.value.copy(trend = r.data, trendLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == trendSeq) {
                    _uiState.value = _uiState.value.copy(trendLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadCompare() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++compareSeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(compareLoading = true)
            when (val r = getStatisticsUseCase.getCompare(ledgerId, state.startDate, state.endDate)) {
                is Result.Success -> if (seq == compareSeq) {
                    _uiState.value = _uiState.value.copy(compare = r.data, compareLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == compareSeq) {
                    _uiState.value = _uiState.value.copy(compareLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadTop() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++topSeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(topLoading = true)
            when (val r = getStatisticsUseCase.getTop(ledgerId, state.startDate, state.endDate, state.type, level = state.topLevel)) {
                is Result.Success -> if (seq == topSeq) {
                    _uiState.value = _uiState.value.copy(topCategories = r.data, topLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == topSeq) {
                    _uiState.value = _uiState.value.copy(topLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL（Screen 仍引用 `uiState.isLoading` 等既有字段，兼容）

- [ ] **Step 3: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsViewModel.kt
git commit -m "perf: 统计页按需加载，切换标签只刷新受影响的接口"
```

---

## Task 5: 统计 — Screen 区块重构（第三部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsScreen.kt`

**Interfaces:**
- Consumes: Task 4 产出的 `StatisticsUiState` 分区块 loading 标志
- Produces: 层级/粒度 FilterChip 始终可见；空数据显示"暂无数据"占位；分区块小型 loading

- [ ] **Step 1: 整体重写 StatisticsScreen.kt**

将文件完整替换为（日期选择弹窗保持原样；新增 `ErrorBanner`、`SectionLoading`、`EmptyPlaceholder`）：

```kotlin
package com.bookkeeping.app.presentation.statistics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.presentation.components.ErrorBanner
import com.bookkeeping.app.presentation.components.LoadingIndicator
import com.bookkeeping.app.presentation.statistics.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDateRangePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Date range selector
        OutlinedCard(
            onClick = { showDateRangePicker = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${uiState.startDate} ~ ${uiState.endDate}")
                Icon(Icons.Default.DateRange, contentDescription = "选择日期")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Type filter
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = uiState.type == "expense", onClick = { viewModel.setType("expense") }, label = { Text("支出") })
            FilterChip(selected = uiState.type == "income", onClick = { viewModel.setType("income") }, label = { Text("收入") })
        }

        Spacer(modifier = Modifier.height(16.dp))

        uiState.error?.let { ErrorBanner(message = it) }

        if (uiState.isLoading) {
            LoadingIndicator()
        } else {
            // Summary cards
            uiState.summary?.let { SummaryCards(summary = it) }

            Spacer(modifier = Modifier.height(24.dp))

            // 分类占比：层级切换始终可见；空数据显示占位，区块不再消失
            Text("分类占比", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
                    FilterChip(selected = uiState.categoryLevel == level, onClick = { viewModel.setCategoryLevel(level) }, label = { Text(label) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.categoryLoading -> SectionLoading()
                uiState.categoryStats.isEmpty() -> EmptyPlaceholder()
                else -> PieChart(data = uiState.categoryStats)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 收支趋势
            Text("收支趋势", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("day" to "日", "week" to "周", "month" to "月").forEach { (value, label) ->
                    FilterChip(selected = uiState.granularity == value, onClick = { viewModel.setGranularity(value) }, label = { Text(label) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.trendLoading -> SectionLoading()
                uiState.trend.isEmpty() -> EmptyPlaceholder()
                else -> TrendLineChart(data = uiState.trend)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 月度对比
            Text("月度对比", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.compareLoading -> SectionLoading()
                uiState.compare.isEmpty() -> EmptyPlaceholder()
                else -> CompareBarChart(data = uiState.compare)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Top 分类：层级切换始终可见
            Text("Top 分类", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
                    FilterChip(selected = uiState.topLevel == level, onClick = { viewModel.setTopLevel(level) }, label = { Text(label) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.topLoading -> SectionLoading()
                uiState.topCategories.isEmpty() -> EmptyPlaceholder()
                else -> TopRankChart(data = uiState.topCategories)
            }
        }
    }

    // Date range picker dialog
    if (showDateRangePicker) {
        var startText by remember { mutableStateOf(uiState.startDate) }
        var endText by remember { mutableStateOf(uiState.endDate) }

        AlertDialog(
            onDismissRequest = { showDateRangePicker = false },
            title = { Text("选择日期范围") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text("开始日期 (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = { Text("结束日期 (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDateRange(startText, endText)
                    showDateRangePicker = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun SectionLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun EmptyPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("暂无数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
```

- [ ] **Step 2: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 3: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/statistics/StatisticsScreen.kt
git commit -m "fix: 统计页层级切换始终可见，空数据显示占位且分区块加载"
```

---

## Task 6: 分类管理 — 数据层补齐 sort_order（第四部分，TDD）

**Files:**
- Create: `Android/app/src/test/java/com/bookkeeping/app/data/repository/CategoryRepositoryImplTest.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/remote/dto/CategoryDtos.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/domain/repository/CategoryRepository.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/repository/CategoryRepositoryImpl.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryViewModel.kt`

**Interfaces:**
- Consumes: `CategoryApi.createCategory(ledgerId, CreateCategoryRequest)`（既有）
- Produces: `CreateCategoryRequest(name, type, parent_id, icon, sort_order)`；`CategoryRepository.createCategory(ledgerId, name, type, parentId, icon, sortOrder)`；`CategoryViewModel.createCategory(name, icon, parentId, sortOrder)`

- [ ] **Step 1: 编写失败测试**

创建 `Android/app/src/test/java/com/bookkeeping/app/data/repository/CategoryRepositoryImplTest.kt`：

```kotlin
package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.local.dao.CategoryDao
import com.bookkeeping.app.data.remote.api.CategoryApi
import com.bookkeeping.app.data.remote.dto.ApiResponse
import com.bookkeeping.app.data.remote.dto.CategoryDto
import com.bookkeeping.app.data.remote.dto.CreateCategoryRequest
import com.bookkeeping.app.domain.model.Result
import io.mockk.coEvery
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

class CategoryRepositoryImplTest {

    private lateinit var categoryApi: CategoryApi
    private lateinit var categoryDao: CategoryDao
    private lateinit var repository: CategoryRepositoryImpl

    @BeforeEach
    fun setup() {
        categoryApi = mockk()
        categoryDao = mockk()
        repository = CategoryRepositoryImpl(categoryApi, categoryDao)
    }

    @Test
    fun `createCategory passes icon parent and sort_order`() = runTest {
        val captured = slot<CreateCategoryRequest>()
        val responseDto = CategoryDto(10, "零食", "expense", 1, "snack", 5, null)
        coEvery { categoryApi.createCategory(1, capture(captured)) } returns ApiResponse(0, "success", responseDto)

        val result = repository.createCategory(1, "零食", "expense", 1, "snack", 5)

        assertTrue(result is Result.Success)
        assertEquals("零食", captured.captured.name)
        assertEquals("expense", captured.captured.type)
        assertEquals(1L, captured.captured.parent_id)
        assertEquals("snack", captured.captured.icon)
        assertEquals(5, captured.captured.sort_order)
    }
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:testDebugUnitTest --tests "com.bookkeeping.app.data.repository.CategoryRepositoryImplTest" --quiet`
Expected: 编译失败（`createCategory` 尚无 6 参数版本 / `CreateCategoryRequest` 尚无 `sort_order`）

- [ ] **Step 3: 修改 CreateCategoryRequest — 增加 sort_order**

将 `CategoryDtos.kt` 第 9 行替换为：

```kotlin
@JsonClass(generateAdapter = true)
data class CreateCategoryRequest(val name: String, val type: String, val parent_id: Long?, val icon: String?, val sort_order: Int?)
```

- [ ] **Step 4: 修改 CategoryRepository 接口**

将 `CategoryRepository.kt` 第 8 行替换为：

```kotlin
    suspend fun createCategory(ledgerId: Long, name: String, type: String, parentId: Long?, icon: String?, sortOrder: Int?): Result<Category>
```

- [ ] **Step 5: 修改 CategoryRepositoryImpl**

将 `CategoryRepositoryImpl.kt` 第 43–46 行（`createCategory`）替换为：

```kotlin
    override suspend fun createCategory(ledgerId: Long, name: String, type: String, parentId: Long?, icon: String?, sortOrder: Int?): Result<Category> = safeApiCall {
        val r = categoryApi.createCategory(ledgerId, CreateCategoryRequest(name, type, parentId, icon, sortOrder))
        if (r.code == 0 && r.data != null) r.data.toDomain() else throw ApiException(r.code, r.message)
    }
```

并将第 58–61 行 `batchCreate` 中的构造调用替换为（批量仍只传名称，icon/sort_order 为 null）：

```kotlin
    override suspend fun batchCreate(ledgerId: Long, categories: List<Triple<String, String, Long?>>): Result<Unit> = safeApiCall {
        val r = categoryApi.batchCreateCategories(ledgerId, BatchCreateCategoryRequest(categories.map { CreateCategoryRequest(it.first, it.second, it.third, null, null) }))
        if (r.code != 0) throw ApiException(r.code, r.message)
    }
```

- [ ] **Step 6: 修改 CategoryViewModel.createCategory**

将 `CategoryViewModel.kt` 第 78–87 行替换为：

```kotlin
    fun createCategory(name: String, icon: String?, parentId: Long?, sortOrder: Int?) {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            when (categoryRepository.createCategory(ledgerId, name, _uiState.value.selectedType, parentId, icon, sortOrder)) {
                is Result.Success -> loadCategories()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "创建失败")
                is Result.Loading -> {}
            }
        }
    }
```

- [ ] **Step 7: 同步更新 CategoryScreen 调用点（保证可编译）**

`CategoryScreen.kt` 第 101 行仍调用旧签名，需同步更新（Task 7 会整体重写该弹窗，此处仅为保证编译通过）：

```kotlin
                TextButton(onClick = { viewModel.createCategory(name, null, null, null); showAddDialog = false }, enabled = name.isNotBlank()) { Text("创建") }
```

- [ ] **Step 8: 运行测试确认通过**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:testDebugUnitTest --quiet`
Expected: BUILD SUCCESSFUL，全部测试通过（含既有 BillRepositoryImplTest 等）

- [ ] **Step 9: Commit**

```bash
git add Android/app/src/test/java/com/bookkeeping/app/data/repository/CategoryRepositoryImplTest.kt Android/app/src/main/java/com/bookkeeping/app/data/remote/dto/CategoryDtos.kt Android/app/src/main/java/com/bookkeeping/app/domain/repository/CategoryRepository.kt Android/app/src/main/java/com/bookkeeping/app/data/repository/CategoryRepositoryImpl.kt Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryViewModel.kt Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryScreen.kt
git commit -m "feat: 创建分类支持图标/父级/排序字段透传"
```

---

## Task 7: 分类管理 — UI 完善（第四部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryScreen.kt`

**Interfaces:**
- Consumes: Task 6 产出的 `CategoryViewModel.createCategory(name, icon, parentId, sortOrder)`；`uiState.categories`（已按当前页签类型过滤的分类树）
- Produces: 带文字的"新增分类"/"批量添加"按钮；完整添加表单（ModalBottomSheet）；批量弹窗默认 1 行

- [ ] **Step 1: 追加 import 与 OptIn**

在 `CategoryScreen.kt` 顶部追加：

```kotlin
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
```

（`clickable`、`Alignment`、`Icons.Default.Add/Delete/Edit` 均已存在；`RadioButton`/`ModalBottomSheet`/`ExtendedFloatingActionButton` 包含在 `material3.*`。）

- [ ] **Step 2: 状态变量改名（showAddDialog → showAddSheet）**

将第 26 行：

```kotlin
    var showAddDialog by remember { mutableStateOf(false) }
```

替换为：

```kotlin
    var showAddSheet by remember { mutableStateOf(false) }
```

- [ ] **Step 3: 替换两个 FAB 为带文字的按钮**

将 `CategoryScreen.kt` 第 31–41 行（`floatingActionButton = { ... }`）替换为：

```kotlin
        floatingActionButton = {
            Column(horizontalAlignment = Alignment.End) {
                ExtendedFloatingActionButton(
                    onClick = { showBatchDialog = true },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("批量添加")
                }
                Spacer(modifier = Modifier.height(12.dp))
                ExtendedFloatingActionButton(onClick = { showAddSheet = true }) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("新增分类")
                }
            }
        }
```

- [ ] **Step 4: 替换单个添加弹窗为完整表单 Sheet**

将第 92–105 行（`if (showAddDialog) { ... }`）替换为：

```kotlin
    if (showAddSheet) {
        AddCategorySheet(
            categories = uiState.categories,
            typeLabel = if (uiState.selectedType == "expense") "支出" else "收入",
            onDismiss = { showAddSheet = false },
            onConfirm = { name, icon, parentId, sortOrder ->
                viewModel.createCategory(name, icon, parentId, sortOrder)
                showAddSheet = false
            }
        )
    }
```

- [ ] **Step 5: 批量弹窗默认 1 行**

将 `BatchCreateDialog` 中第 134 行：

```kotlin
    var names by remember { mutableStateOf(listOf("", "", "")) }
```

替换为：

```kotlin
    var names by remember { mutableStateOf(listOf("")) }
```

- [ ] **Step 6: 在文件末尾新增 AddCategorySheet 与 ParentOptionRow**

在 `CategoryScreen.kt` 文件末尾（`CategoryRow` 函数之后）追加：

```kotlin
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddCategorySheet(
    categories: List<Category>,
    typeLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (name: String, icon: String?, parentId: Long?, sortOrder: Int?) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("") }
    var sortOrder by remember { mutableStateOf("") }
    var selectedParentId by remember { mutableStateOf<Long?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Text("新增分类（$typeLabel）", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(16.dp))

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("分类名称") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = icon,
                onValueChange = { icon = it },
                label = { Text("图标（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = sortOrder,
                onValueChange = { sortOrder = it.filter { c -> c.isDigit() } },
                label = { Text("排序（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))
            Text("父级分类（可选）", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(4.dp))

            ParentOptionRow(
                label = "无（顶级分类）",
                selected = selectedParentId == null,
                onClick = { selectedParentId = null }
            )
            categories.forEach { parent ->
                ParentOptionRow(
                    label = parent.name,
                    selected = selectedParentId == parent.id,
                    onClick = { selectedParentId = parent.id },
                    indent = 1
                )
                parent.children.forEach { child ->
                    ParentOptionRow(
                        label = "${parent.name} > ${child.name}",
                        selected = selectedParentId == child.id,
                        onClick = { selectedParentId = child.id },
                        indent = 2
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Button(
                onClick = { onConfirm(name, icon.ifBlank { null }, selectedParentId, sortOrder.toIntOrNull()) },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) { Text("创建") }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@Composable
private fun ParentOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    indent: Int = 0
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = (indent * 16).dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(modifier = Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}
```

说明：父级选项仅列出当前页签类型的一级与二级分类（`uiState.categories` 已按类型过滤），选二级作父级时新分类为三级（最大深度）；服务端会校验层级并返回错误，由既有 `error = "创建失败"` 展示。

- [ ] **Step 7: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/categories/CategoryScreen.kt
git commit -m "feat: 分类管理补齐添加表单字段，按钮加文字，批量默认单行"
```

---

## Task 8: 服务端 — 批量删除接口（第五部分，TDD）

**Files:**
- Modify: `server/internal/bill/service.go`
- Modify: `server/internal/bill/repository.go`
- Modify: `server/internal/bill/handler.go`
- Modify: `server/internal/bill/service_test.go`

**Interfaces:**
- Consumes: `models.Bill`（GORM 软删除）、`common.GetUserID/Success/ErrorBadRequest`、`handleServiceError`
- Produces: `DELETE /api/v1/ledgers/:ledgerId/bills/batch`，请求体 `{"ids":[1,2,3]}`，成功返回 `common.Success(c, nil)`；非法/不属于该账本/已删除的 ID 被跳过

- [ ] **Step 1: 编写失败测试**

在 `server/internal/bill/service_test.go` 文件末尾追加：

```go
func TestDedupeUintIDs(t *testing.T) {
	tests := []struct {
		name string
		in   []uint
		want []uint
	}{
		{"no duplicates", []uint{1, 2, 3}, []uint{1, 2, 3}},
		{"with duplicates", []uint{3, 1, 3, 2, 1}, []uint{3, 1, 2}},
		{"single repeated", []uint{7, 7, 7}, []uint{7}},
		{"empty", []uint{}, []uint{}},
		{"nil", nil, []uint{}},
	}

	for _, tt := range tests {
		t.Run(tt.name, func(t *testing.T) {
			got := dedupeUintIDs(tt.in)
			if len(got) != len(tt.want) {
				t.Fatalf("expected %v, got %v", tt.want, got)
			}
			for i := range got {
				if got[i] != tt.want[i] {
					t.Errorf("expected %v, got %v", tt.want, got)
					break
				}
			}
		})
	}
}
```

- [ ] **Step 2: 运行测试确认失败**

Run: `cd server && go test ./internal/bill/...`
Expected: 编译失败（`dedupeUintIDs` 未定义）

- [ ] **Step 3: service.go — 增加批量删除逻辑**

在 `service.go` 的 `UpdateBillInput` 结构体（第 73 行）之后插入：

```go
// BatchDeleteInput holds the batch delete request data.
type BatchDeleteInput struct {
	IDs []uint `json:"ids"`
}
```

在 `SoftDelete` 方法（第 313 行）之后插入：

```go
// BatchSoftDelete soft-deletes multiple bills at once. IDs that do not exist,
// are already soft-deleted, or belong to another ledger are skipped. Returns
// the number of bills actually soft-deleted.
func (s *Service) BatchSoftDelete(userID, ledgerID uint, ids []uint) (int, error) {
	if err := s.repo.CheckMembership(ledgerID, userID); err != nil {
		return 0, err
	}

	ids = dedupeUintIDs(ids)
	if len(ids) == 0 {
		return 0, fmt.Errorf("%w: ids must not be empty", ErrInvalidInput)
	}

	validIDs, err := s.repo.FindActiveIDsInLedger(ledgerID, ids)
	if err != nil {
		return 0, fmt.Errorf("database error: %w", err)
	}
	if len(validIDs) == 0 {
		return 0, nil
	}

	if err := s.repo.SoftDeleteMany(validIDs); err != nil {
		return 0, fmt.Errorf("failed to delete bills: %w", err)
	}

	for _, id := range validIDs {
		s.logOperation(ledgerID, userID, "delete", id)
	}
	return len(validIDs), nil
}

// dedupeUintIDs removes duplicate IDs while preserving first-seen order.
func dedupeUintIDs(ids []uint) []uint {
	seen := make(map[uint]struct{}, len(ids))
	result := make([]uint, 0, len(ids))
	for _, id := range ids {
		if _, ok := seen[id]; ok {
			continue
		}
		seen[id] = struct{}{}
		result = append(result, id)
	}
	return result
}
```

- [ ] **Step 4: repository.go — 增加批量软删与有效 ID 查询**

在 `repository.go` 的 `SoftDelete` 方法（第 96 行）之后插入：

```go
// SoftDeleteMany soft-deletes multiple bills by their primary keys.
func (r *Repository) SoftDeleteMany(ids []uint) error {
	return r.db.Delete(&models.Bill{}, ids).Error
}

// FindActiveIDsInLedger returns the subset of ids that belong to the given
// ledger and are not already soft-deleted.
func (r *Repository) FindActiveIDsInLedger(ledgerID uint, ids []uint) ([]uint, error) {
	var found []uint
	err := r.db.Model(&models.Bill{}).
		Where("ledger_id = ? AND id IN ?", ledgerID, ids).
		Pluck("id", &found).Error
	return found, err
}
```

- [ ] **Step 5: handler.go — 增加 BatchDelete handler 与路由**

在 `handler.go` 的 `Delete` 方法（第 229 行）之后插入：

```go
// BatchDelete soft-deletes multiple bills by ID. IDs that are invalid or do
// not belong to the ledger are skipped.
func (h *Handler) BatchDelete(c *gin.Context) {
	userID := common.GetUserID(c)
	if userID == 0 {
		common.ErrorUnauthorized(c, "unauthorized")
		return
	}

	ledgerID, err := parseIDParam(c, "ledgerId")
	if err != nil {
		common.ErrorBadRequest(c, "invalid ledger id")
		return
	}

	var input BatchDeleteInput
	if err := c.ShouldBindJSON(&input); err != nil {
		common.ErrorBadRequest(c, "invalid request body: "+err.Error())
		return
	}

	if _, err := h.svc.BatchSoftDelete(userID, ledgerID, input.IDs); err != nil {
		handleServiceError(c, err)
		return
	}

	common.Success(c, nil)
}
```

在 `RegisterRoutes` 中，`r.DELETE("/trash", h.EmptyTrash)`（第 36 行）之后、`r.GET("/:id", h.Get)` 之前插入：

```go
		// Batch route must come before /:id (same reason as /trash).
		r.DELETE("/batch", h.BatchDelete)
```

- [ ] **Step 6: 构建并运行测试**

Run: `cd server && go build ./... && go test ./...`
Expected: 全部通过，含 `TestDedupeUintIDs` 的 5 个子用例

- [ ] **Step 7: Commit**

```bash
git add server/internal/bill/service.go server/internal/bill/repository.go server/internal/bill/handler.go server/internal/bill/service_test.go
git commit -m "feat: 服务端新增账单批量软删除接口 DELETE /bills/batch"
```

---

## Task 9: Android — 批量删除数据层（第五部分，TDD）

**Files:**
- Create: `Android/app/src/main/java/com/bookkeeping/app/domain/usecase/bill/BatchDeleteBillsUseCase.kt`
- Modify: `Android/app/src/test/java/com/bookkeeping/app/data/repository/BillRepositoryImplTest.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/remote/dto/BillDtos.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/domain/repository/BillRepository.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/data/repository/BillRepositoryImpl.kt`

**Interfaces:**
- Consumes: Task 8 产出的服务端接口（成功时 `data` 为 null，故客户端用 `ApiResponse<Unit>`，与既有 `deleteBill` 一致）
- Produces: `BillRepository.batchDeleteBills(ledgerId, ids): Result<Unit>`；`BatchDeleteBillsUseCase(ledgerId, ids)`

- [ ] **Step 1: 编写失败测试**

在 `BillRepositoryImplTest.kt` 顶部 import 区追加：

```kotlin
import com.bookkeeping.app.data.remote.dto.BatchDeleteRequest
```

并在类末尾追加两个测试：

```kotlin
    @Test
    fun `batchDeleteBills success`() = runTest {
        coEvery { billApi.batchDeleteBills(1, BatchDeleteRequest(listOf(1, 2))) } returns ApiResponse(0, "success", null)

        val result = repository.batchDeleteBills(1, listOf(1, 2))
        assertTrue(result is Result.Success)
    }

    @Test
    fun `batchDeleteBills api error returns error`() = runTest {
        coEvery { billApi.batchDeleteBills(1, any()) } returns ApiResponse(1, "fail", null)

        val result = repository.batchDeleteBills(1, listOf(1, 2))
        assertTrue(result is Result.Error)
    }
```

- [ ] **Step 2: 运行测试确认失败**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:testDebugUnitTest --tests "com.bookkeeping.app.data.repository.BillRepositoryImplTest" --quiet`
Expected: 编译失败（`BatchDeleteRequest` / `batchDeleteBills` 未定义）

- [ ] **Step 3: BillDtos.kt — 新增 BatchDeleteRequest**

在 `BillDtos.kt` 文件末尾追加：

```kotlin
@JsonClass(generateAdapter = true)
data class BatchDeleteRequest(val ids: List<Long>)
```

- [ ] **Step 4: BillApi.kt — 新增 batchDeleteBills**

在 `BillApi.kt` 的 `deleteBill`（第 21 行）之后插入：

```kotlin
    @DELETE("api/v1/ledgers/{ledgerId}/bills/batch")
    suspend fun batchDeleteBills(@Path("ledgerId") ledgerId: Long, @Body request: BatchDeleteRequest): ApiResponse<Unit>
```

- [ ] **Step 5: BillRepository.kt — 接口增加方法**

在 `BillRepository.kt` 的 `deleteBill`（第 13 行）之后插入：

```kotlin
    suspend fun batchDeleteBills(ledgerId: Long, ids: List<Long>): Result<Unit>
```

- [ ] **Step 6: BillRepositoryImpl.kt — 实现**

在 `BillRepositoryImpl.kt` 的 `deleteBill`（第 64 行）之后插入：

```kotlin
    override suspend fun batchDeleteBills(ledgerId: Long, ids: List<Long>): Result<Unit> = safeApiCall {
        val r = billApi.batchDeleteBills(ledgerId, BatchDeleteRequest(ids)); if (r.code != 0) throw ApiException(r.code, r.message)
    }
```

- [ ] **Step 7: 新增 BatchDeleteBillsUseCase**

创建 `Android/app/src/main/java/com/bookkeeping/app/domain/usecase/bill/BatchDeleteBillsUseCase.kt`：

```kotlin
package com.bookkeeping.app.domain.usecase.bill

import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import javax.inject.Inject

class BatchDeleteBillsUseCase @Inject constructor(private val billRepository: BillRepository) {
    suspend operator fun invoke(ledgerId: Long, ids: List<Long>): Result<Unit> = billRepository.batchDeleteBills(ledgerId, ids)
}
```

- [ ] **Step 8: 运行测试确认通过**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:testDebugUnitTest --quiet`
Expected: BUILD SUCCESSFUL，全部测试通过

- [ ] **Step 9: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/domain/usecase/bill/BatchDeleteBillsUseCase.kt Android/app/src/test/java/com/bookkeeping/app/data/repository/BillRepositoryImplTest.kt Android/app/src/main/java/com/bookkeeping/app/data/remote/dto/BillDtos.kt Android/app/src/main/java/com/bookkeeping/app/data/remote/api/BillApi.kt Android/app/src/main/java/com/bookkeeping/app/domain/repository/BillRepository.kt Android/app/src/main/java/com/bookkeeping/app/data/repository/BillRepositoryImpl.kt
git commit -m "feat: Android 批量删除账单数据层（API/DTO/Repository/UseCase）"
```

---

## Task 10: Android — 长按多选与批量删除 UI（第五部分）

**Files:**
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt`
- Modify: `Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt`

**Interfaces:**
- Consumes: Task 9 产出的 `BatchDeleteBillsUseCase`；Task 2 产出的 `onResume()`
- Produces: 长按进入多选模式；选择工具条（已选 N 项 / 全选 / 删除 / 取消）；确认后批量删除并本地移除已删条目

- [ ] **Step 1: BillListViewModel — 多选状态与批量删除**

在 `BillListUiState` 中，`val categories: List<Category> = emptyList()`（第 32 行）之后追加三个字段：

```kotlin
    val selectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isBatchDeleting: Boolean = false
```

在 `BillListViewModel` 构造函数中，`private val deleteBillUseCase: DeleteBillUseCase,`（第 38 行）之后追加：

```kotlin
    private val batchDeleteBillsUseCase: BatchDeleteBillsUseCase,
```

并在 import 区追加：

```kotlin
import com.bookkeeping.app.domain.usecase.bill.BatchDeleteBillsUseCase
```

在 `deleteBill` 方法（第 165 行）之后插入：

```kotlin
    fun enterSelectionMode(firstId: Long) {
        _uiState.value = _uiState.value.copy(selectionMode = true, selectedIds = setOf(firstId))
    }

    fun exitSelectionMode() {
        _uiState.value = _uiState.value.copy(selectionMode = false, selectedIds = emptySet())
    }

    fun toggleSelect(id: Long) {
        val current = _uiState.value.selectedIds
        _uiState.value = _uiState.value.copy(
            selectedIds = if (current.contains(id)) current - id else current + id
        )
    }

    fun toggleSelectAll() {
        val state = _uiState.value
        val allIds = state.bills.map { it.id }.toSet()
        _uiState.value = state.copy(
            selectedIds = if (state.selectedIds == allIds) emptySet() else allIds
        )
    }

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

- [ ] **Step 2: BillListScreen — 追加 import**

在 `BillListScreen.kt` 顶部追加：

```kotlin
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
```

- [ ] **Step 3: BillListScreen — 选择工具条与返回拦截**

将 `BillListScreen` 的 `@OptIn(ExperimentalMaterial3Api::class)`（第 28 行）替换为：

```kotlin
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
```

在函数体内 `var showCategoryPicker by remember { mutableStateOf(false) }`（第 47 行）之后插入：

```kotlin
    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    // 多选模式下系统返回键退出多选，而非离开页面
    BackHandler(enabled = uiState.selectionMode) {
        viewModel.exitSelectionMode()
    }
```

将 `floatingActionButton` 参数（第 67–71 行）替换为（多选时隐藏 FAB）：

```kotlin
        floatingActionButton = {
            if (!uiState.selectionMode) {
                FloatingActionButton(onClick = onCreateBill) {
                    Icon(Icons.Default.Add, contentDescription = "记一笔")
                }
            }
        }
```

通过两处精确替换，把原有"搜索框 + 筛选 chips + 日期/分类按钮"三段包进 `else` 分支（中间代码原样保留，无需重新缩进，Kotlin 对缩进无要求）。

替换一：将

```kotlin
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // Search bar
```

替换为

```kotlin
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            if (uiState.selectionMode) {
                // 多选工具条
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TextButton(onClick = { viewModel.exitSelectionMode() }) { Text("取消") }
                        Text(
                            text = "已选 ${uiState.selectedIds.size} 项",
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier
                                .weight(1f)
                                .padding(start = 8.dp)
                        )
                        TextButton(onClick = { viewModel.toggleSelectAll() }) {
                            Text(
                                if (uiState.selectedIds.size == uiState.bills.size && uiState.bills.isNotEmpty()) "取消全选"
                                else "全选"
                            )
                        }
                        Button(
                            onClick = { showBatchDeleteDialog = true },
                            enabled = uiState.selectedIds.isNotEmpty() && !uiState.isBatchDeleting,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                        ) {
                            if (uiState.isBatchDeleting) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onError)
                            else Text("删除")
                        }
                    }
                }
            } else {
            // Search bar
```

替换二：将（"清除"按钮块之后、账单列表注释之前）

```kotlin
                    TextButton(onClick = {
                        viewModel.setDateRange(null, null)
                        viewModel.setCategoryId(null)
                    }) {
                        Text("清除")
                    }
                }
            }

            // Bill list with pull-to-refresh
```

替换为（新增一个 `}` 闭合 `else` 分支）

```kotlin
                    TextButton(onClick = {
                        viewModel.setDateRange(null, null)
                        viewModel.setCategoryId(null)
                    }) {
                        Text("清除")
                    }
                }
            }
            }

            // Bill list with pull-to-refresh
```

- [ ] **Step 4: BillListScreen — 列表项接入多选**

将列表项渲染（第 200–203 行）：

```kotlin
                                items(bills, key = { it.id }) { bill ->
                                    BillListItem(bill = bill, onClick = { onBillClick(bill.id) })
                                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                                }
```

替换为：

```kotlin
                                items(bills, key = { it.id }) { bill ->
                                    BillListItem(
                                        bill = bill,
                                        selectionMode = uiState.selectionMode,
                                        selected = uiState.selectedIds.contains(bill.id),
                                        onClick = {
                                            if (uiState.selectionMode) viewModel.toggleSelect(bill.id)
                                            else onBillClick(bill.id)
                                        },
                                        onLongClick = {
                                            if (!uiState.selectionMode) viewModel.enterSelectionMode(bill.id)
                                        }
                                    )
                                    HorizontalDivider(modifier = Modifier.padding(start = 16.dp))
                                }
```

- [ ] **Step 5: BillListScreen — 批量删除确认框**

在 `CategoryFilterSheet` 调用块（第 283–293 行 `if (showCategoryPicker) { ... }`）之后追加：

```kotlin
    // 批量删除确认框
    if (showBatchDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteDialog = false },
            title = { Text("确认删除") },
            text = { Text("确定删除选中的 ${uiState.selectedIds.size} 笔账单？删除后可在回收站恢复。") },
            confirmButton = {
                TextButton(onClick = {
                    showBatchDeleteDialog = false
                    viewModel.batchDeleteSelected()
                }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteDialog = false }) { Text("取消") }
            }
        )
    }
```

- [ ] **Step 6: BillListItem — 支持长按与勾选框**

将 `BillListItem`（第 360–377 行）整体替换为：

```kotlin
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BillListItem(
    bill: Bill,
    selectionMode: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    ListItem(
        headlineContent = {
            Text(text = bill.categoryName ?: bill.type)
        },
        supportingContent = {
            bill.note?.let { Text(text = it, maxLines = 1) }
        },
        leadingContent = if (selectionMode) {
            { Checkbox(checked = selected, onCheckedChange = { onClick() }) }
        } else {
            null
        },
        trailingContent = {
            AmountText(amount = bill.amount, type = bill.type)
        },
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick),
        colors = ListItemDefaults.colors()
    )
}
```

- [ ] **Step 7: 编译验证**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin --quiet`
Expected: BUILD SUCCESSFUL

- [ ] **Step 8: Commit**

```bash
git add Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListViewModel.kt Android/app/src/main/java/com/bookkeeping/app/presentation/bills/BillListScreen.kt
git commit -m "feat: 账单列表长按多选与批量删除"
```

---

## Task 11: 整体验证

**Files:** 无新增修改，仅验证。

- [ ] **Step 1: Android 全量编译 + 单元测试**

Run: `cd Android && JAVA_HOME="C:/Program Files/Android/Android Studio/jbr" ./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --quiet`
Expected: BUILD SUCCESSFUL，全部测试通过

- [ ] **Step 2: 服务端构建 + 测试**

Run: `cd server && go build ./... && go test ./...`
Expected: 全部通过

- [ ] **Step 3: 端到端手工验证（启动服务端与 App，逐项过）**

验证矩阵（对应设计规格"验证与测试"）：

1. 地基：新建账单→返回列表立即可见；编辑账单备注→返回详情立即显示新值→再返回列表也显示新值；详情页删除账单→返回列表立即消失；断开服务端后点删除→详情页出现"删除失败"提示。
2. 分类选择器：记支出时点开分类，默认只显示一级；点一级名称可直接选中；点箭头展开二级；无子级的一级分类整行可点选中；有三级时二级名称选中二级、箭头展开三级；选中三级后表单显示"二级名 > 三级名"；切到收入类型只显示收入分类。
3. 统计：切"日/周/月"只有趋势图出现小 loading，其余图表不闪烁；切"一/二/三级"只有对应区块 loading；切到无数据的三级时显示"暂无数据"且层级按钮仍在、可切回一级；首次进入显示整屏 loading。
4. 分类管理：两个按钮分别显示"新增分类""批量添加"；新增分类可填名称/图标/父级/排序，创建后出现在对应层级；批量添加打开时只有 1 个输入框，可"添加一行"，每行可删除但至少保留 1 行。
5. 批量删除：长按账单进入多选（首项自动勾选）；点击其他条目切换勾选；全选/取消全选正常；删除按钮弹确认框，确认后账单从列表消失且出现在回收站；删除失败时保留多选状态并提示；多选模式下系统返回键退出多选而非离开页面。

- [ ] **Step 4: 如有修复则提交**

若手工验证发现问题，修复后重新执行 Step 1–2 并单独提交：

```bash
git add <修复文件>
git commit -m "fix: <问题描述>"
```
