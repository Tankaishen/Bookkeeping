package com.bookkeeping.app.presentation.trash

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.presentation.components.AmountText
import com.bookkeeping.app.presentation.components.ErrorBanner
import com.bookkeeping.app.presentation.components.LoadingIndicator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TrashScreen(viewModel: TrashViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var showEmptyDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("回收站") },
                actions = {
                    IconButton(onClick = { showEmptyDialog = true }) {
                        Icon(Icons.Default.DeleteForever, "清空回收站")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            uiState.error?.let { ErrorBanner(message = it) }

            when {
                uiState.isLoading -> LoadingIndicator()
                uiState.bills.isEmpty() -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Text("回收站为空", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(uiState.bills) { bill ->
                            ListItem(
                                headlineContent = { Text(bill.categoryName ?: bill.type) },
                                supportingContent = { Text(bill.date) },
                                trailingContent = {
                                    Row {
                                        AmountText(amount = bill.amount, type = bill.type)
                                        IconButton(onClick = { viewModel.restore(bill.id) }) {
                                            Icon(Icons.Default.Restore, "恢复")
                                        }
                                    }
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }
        }
    }

    if (showEmptyDialog) {
        AlertDialog(
            onDismissRequest = { showEmptyDialog = false },
            title = { Text("清空回收站") },
            text = { Text("此操作不可撤销，确定要彻底删除所有已删除的账单吗？") },
            confirmButton = {
                TextButton(onClick = { viewModel.emptyTrash(); showEmptyDialog = false }) {
                    Text("确认清空", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = { TextButton(onClick = { showEmptyDialog = false }) { Text("取消") } }
        )
    }
}
