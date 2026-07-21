package com.bookkeeping.app.presentation.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.presentation.components.ErrorBanner
import com.bookkeeping.app.presentation.components.LoadingIndicator

@Composable
fun CategoryScreen(viewModel: CategoryViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var showAddSheet by remember { mutableStateOf(false) }
    var showBatchDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<Category?>(null) }

    Scaffold(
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
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // Type tabs
            TabRow(selectedTabIndex = if (uiState.selectedType == "expense") 0 else 1) {
                Tab(selected = uiState.selectedType == "expense", onClick = { viewModel.setType("expense") }, text = { Text("支出") })
                Tab(selected = uiState.selectedType == "income", onClick = { viewModel.setType("income") }, text = { Text("收入") })
            }

            uiState.error?.let { ErrorBanner(message = it) }

            when {
                uiState.isLoading -> LoadingIndicator()
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        uiState.categories.forEach { parent ->
                            item {
                                CategoryRow(category = parent, level = 0,
                                    expanded = uiState.expandedIds.contains(parent.id),
                                    onToggle = { viewModel.toggleExpand(parent.id) },
                                    onDelete = { viewModel.deleteCategory(parent.id) },
                                    onEdit = { editingCategory = parent })
                            }
                            if (uiState.expandedIds.contains(parent.id)) {
                                parent.children.forEach { child ->
                                    item {
                                        CategoryRow(category = child, level = 1,
                                            expanded = uiState.expandedIds.contains(child.id),
                                            onToggle = { viewModel.toggleExpand(child.id) },
                                            onDelete = { viewModel.deleteCategory(child.id) },
                                            onEdit = { editingCategory = child })
                                    }
                                    if (uiState.expandedIds.contains(child.id)) {
                                        child.children.forEach { leaf ->
                                            item {
                                                CategoryRow(category = leaf, level = 2,
                                                    expanded = false, onToggle = {},
                                                    onDelete = { viewModel.deleteCategory(leaf.id) },
                                                    onEdit = { editingCategory = leaf })
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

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

    if (showBatchDialog) {
        BatchCreateDialog(
            onDismiss = { showBatchDialog = false },
            onConfirm = { names ->
                viewModel.batchCreate(names.map { it to null })
                showBatchDialog = false
            }
        )
    }

    editingCategory?.let { category ->
        EditCategoryDialog(
            category = category,
            onDismiss = { editingCategory = null },
            onConfirm = { name, icon, sortOrder ->
                viewModel.updateCategory(category.id, name, icon, sortOrder)
                editingCategory = null
            }
        )
    }
}

@Composable
private fun BatchCreateDialog(
    onDismiss: () -> Unit,
    onConfirm: (List<String>) -> Unit
) {
    var names by remember { mutableStateOf(listOf("")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("批量添加分类") },
        text = {
            Column {
                names.forEachIndexed { index, name ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { newName ->
                                names = names.toMutableList().also { it[index] = newName }
                            },
                            label = { Text("分类 ${index + 1}") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        IconButton(onClick = {
                            if (names.size > 1) {
                                names = names.toMutableList().also { it.removeAt(index) }
                            }
                        }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Default.Delete, "移除", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
                TextButton(onClick = { names = names + "" }) {
                    Text("添加一行")
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(names.filter { it.isNotBlank() }) },
                enabled = names.any { it.isNotBlank() }
            ) { Text("创建") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun EditCategoryDialog(
    category: Category,
    onDismiss: () -> Unit,
    onConfirm: (name: String, icon: String?, sortOrder: Int?) -> Unit
) {
    var name by remember { mutableStateOf(category.name) }
    var icon by remember { mutableStateOf(category.icon ?: "") }
    var sortOrder by remember { mutableStateOf(category.sortOrder?.toString() ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑分类") },
        text = {
            Column {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("分类名称") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = icon,
                    onValueChange = { icon = it },
                    label = { Text("图标（可选）") },
                    singleLine = true
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = sortOrder,
                    onValueChange = { sortOrder = it.filter { c -> c.isDigit() } },
                    label = { Text("排序（可选）") },
                    singleLine = true
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onConfirm(
                        name,
                        icon.ifBlank { null },
                        sortOrder.toIntOrNull()
                    )
                },
                enabled = name.isNotBlank()
            ) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun CategoryRow(
    category: Category, level: Int, expanded: Boolean,
    onToggle: () -> Unit, onDelete: () -> Unit, onEdit: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { if (category.children.isNotEmpty()) onToggle() }
            .padding(start = (16 + level * 24).dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (category.children.isNotEmpty()) {
            Icon(
                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(text = category.name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Edit, "编辑", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Delete, "删除", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = (16 + level * 24).dp))
}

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
