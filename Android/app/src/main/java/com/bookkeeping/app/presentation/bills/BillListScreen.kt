package com.bookkeeping.app.presentation.bills

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshContainer
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.presentation.components.AmountText
import com.bookkeeping.app.presentation.components.LoadingIndicator
import com.bookkeeping.app.util.DateUtils
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun BillListScreen(
    onBillClick: (Long) -> Unit,
    onCreateBill: () -> Unit,
    viewModel: BillListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    // Search state
    var searchQuery by remember { mutableStateOf("") }

    // Date range dialog state
    var showDateRangeDialog by remember { mutableStateOf(false) }
    var startDateInput by remember { mutableStateOf("") }
    var endDateInput by remember { mutableStateOf("") }

    // Category picker state
    var showCategoryPicker by remember { mutableStateOf(false) }

    var showBatchDeleteDialog by remember { mutableStateOf(false) }

    // 多选模式下系统返回键退出多选，而非离开页面
    BackHandler(enabled = uiState.selectionMode) {
        viewModel.exitSelectionMode()
    }

    // Pull to refresh
    val pullToRefreshState = rememberPullToRefreshState()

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

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    // Debounced search
    LaunchedEffect(searchQuery) {
        delay(300)
        viewModel.setKeyword(searchQuery.ifBlank { null })
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (!uiState.selectionMode) {
                FloatingActionButton(onClick = onCreateBill) {
                    Icon(Icons.Default.Add, contentDescription = "记一笔")
                }
            }
        }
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
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { query -> searchQuery = query },
                placeholder = { Text("搜索备注...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                leadingIcon = {
                    Icon(Icons.Default.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = {
                            searchQuery = ""
                            viewModel.setKeyword(null)
                        }) {
                            Icon(Icons.Default.Clear, contentDescription = "清除")
                        }
                    }
                }
            )

            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = uiState.filterType == null,
                    onClick = { viewModel.setFilter(null) },
                    label = { Text("全部") }
                )
                FilterChip(
                    selected = uiState.filterType == "expense",
                    onClick = { viewModel.setFilter("expense") },
                    label = { Text("支出") }
                )
                FilterChip(
                    selected = uiState.filterType == "income",
                    onClick = { viewModel.setFilter("income") },
                    label = { Text("收入") }
                )
            }

            // Date range and category filter buttons
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Date range button
                val dateRangeLabel = if (uiState.startDate != null || uiState.endDate != null) {
                    "${uiState.startDate ?: "..."} ~ ${uiState.endDate ?: "..."}"
                } else {
                    "日期范围"
                }
                OutlinedButton(onClick = {
                    startDateInput = uiState.startDate ?: ""
                    endDateInput = uiState.endDate ?: ""
                    showDateRangeDialog = true
                }) {
                    Icon(Icons.Default.DateRange, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(dateRangeLabel, maxLines = 1)
                }

                // Category filter button
                val categoryLabel = if (uiState.categoryId != null) "已选分类" else "分类筛选"
                OutlinedButton(onClick = { showCategoryPicker = true }) {
                    Text(categoryLabel)
                }

                // Clear filters button (shown when any filter is active)
                if (uiState.startDate != null || uiState.endDate != null || uiState.categoryId != null) {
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .nestedScroll(pullToRefreshState.nestedScrollConnection)
            ) {
                when {
                    uiState.isLoading && uiState.bills.isEmpty() -> LoadingIndicator()
                    else -> {
                        val groupedBills = uiState.bills.groupBy { it.date }

                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(bottom = 80.dp)
                        ) {
                            groupedBills.forEach { (date, bills) ->
                                item {
                                    // Date header
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = DateUtils.toDisplayDate(date),
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            Text(
                                                text = "共${bills.size}笔",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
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
                            }

                            if (uiState.hasMore) {
                                item {
                                    LaunchedEffect(Unit) { viewModel.loadMore() }
                                    Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                                    }
                                }
                            }
                        }
                    }
                }

                // Pull-to-refresh indicator
                PullToRefreshContainer(
                    state = pullToRefreshState,
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }

            // Trigger refresh when pulled
            LaunchedEffect(pullToRefreshState.isRefreshing) {
                if (pullToRefreshState.isRefreshing) {
                    viewModel.refresh()
                }
            }

            // End refresh animation when data is loaded
            LaunchedEffect(uiState.isRefreshing) {
                if (!uiState.isRefreshing) {
                    pullToRefreshState.endRefresh()
                }
            }
        }
    }

    // Date range picker dialog
    if (showDateRangeDialog) {
        AlertDialog(
            onDismissRequest = { showDateRangeDialog = false },
            title = { Text("选择日期范围") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = startDateInput,
                        onValueChange = { startDateInput = it },
                        label = { Text("开始日期 (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endDateInput,
                        onValueChange = { endDateInput = it },
                        label = { Text("结束日期 (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDateRange(
                        startDateInput.ifBlank { null },
                        endDateInput.ifBlank { null }
                    )
                    showDateRangeDialog = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = {
                    viewModel.setDateRange(null, null)
                    showDateRangeDialog = false
                }) { Text("重置") }
            }
        )
    }

    // Category picker bottom sheet
    if (showCategoryPicker) {
        CategoryFilterSheet(
            categories = uiState.categories,
            selectedCategoryId = uiState.categoryId,
            onSelect = { id ->
                viewModel.setCategoryId(id)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false }
        )
    }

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
}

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
