package com.bookkeeping.app.presentation.ledgers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.presentation.components.ErrorBanner
import com.bookkeeping.app.presentation.components.LoadingIndicator
import kotlinx.coroutines.launch

@Composable
fun LedgerScreen(viewModel: LedgerViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    Scaffold(
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = { showCreateDialog = true }) {
                Icon(Icons.Default.Add, "新建账本")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            uiState.error?.let { ErrorBanner(message = it) }

            when {
                uiState.isLoading -> LoadingIndicator()
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxSize()) {
                        items(uiState.ledgers) { ledger ->
                            ListItem(
                                headlineContent = { Text(ledger.name) },
                                supportingContent = { Text(if (ledger.type == "personal") "个人账本" else "共享账本") },
                                leadingContent = {
                                    if (ledger.id == uiState.currentLedgerId) {
                                        Icon(Icons.Default.Check, "当前", tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                trailingContent = {
                                    IconButton(onClick = { viewModel.deleteLedger(ledger.id) }) {
                                        Icon(Icons.Default.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                                    }
                                },
                                // TODO: Multi-ledger switching is not yet wired through the app
                                //  (other screens hardcode ledgerId = 1). Avoid misleading the
                                //  user by showing a notice instead of a fake "current" switch.
                                modifier = Modifier.clickable {
                                    scope.launch {
                                        snackbarHostState.showSnackbar("多账本切换将在后续版本支持")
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

    if (showCreateDialog) {
        var name by remember { mutableStateOf("") }
        var type by remember { mutableStateOf("personal") }
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("新建账本") },
            text = {
                Column {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("账本名称") })
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = type == "personal", onClick = { type = "personal" }, label = { Text("个人") })
                        FilterChip(selected = type == "shared", onClick = { type = "shared" }, label = { Text("共享") })
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { viewModel.createLedger(name, type); showCreateDialog = false }, enabled = name.isNotBlank()) { Text("创建") }
            },
            dismissButton = { TextButton(onClick = { showCreateDialog = false }) { Text("取消") } }
        )
    }
}
