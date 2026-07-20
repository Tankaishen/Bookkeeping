package com.bookkeeping.app.presentation.categories

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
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
    var showAddDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, "新增分类")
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
                                    onDelete = { viewModel.deleteCategory(parent.id) })
                            }
                            if (uiState.expandedIds.contains(parent.id)) {
                                parent.children.forEach { child ->
                                    item {
                                        CategoryRow(category = child, level = 1,
                                            expanded = uiState.expandedIds.contains(child.id),
                                            onToggle = { viewModel.toggleExpand(child.id) },
                                            onDelete = { viewModel.deleteCategory(child.id) })
                                    }
                                    if (uiState.expandedIds.contains(child.id)) {
                                        child.children.forEach { leaf ->
                                            item {
                                                CategoryRow(category = leaf, level = 2,
                                                    expanded = false, onToggle = {},
                                                    onDelete = { viewModel.deleteCategory(leaf.id) })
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

    if (showAddDialog) {
        var name by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("新增分类") },
            text = {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("分类名称") })
            },
            confirmButton = {
                TextButton(onClick = { viewModel.createCategory(name, null); showAddDialog = false }, enabled = name.isNotBlank()) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("取消") } }
        )
    }
}

@Composable
private fun CategoryRow(
    category: Category, level: Int, expanded: Boolean,
    onToggle: () -> Unit, onDelete: () -> Unit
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
        IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Default.Delete, "删除", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
        }
    }
    HorizontalDivider(modifier = Modifier.padding(start = (16 + level * 24).dp))
}
