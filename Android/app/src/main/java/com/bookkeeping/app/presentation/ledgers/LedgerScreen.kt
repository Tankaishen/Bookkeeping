package com.bookkeeping.app.presentation.ledgers

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.People
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.presentation.components.ErrorBanner
import com.bookkeeping.app.presentation.components.LoadingIndicator

@Composable
fun LedgerScreen(viewModel: LedgerViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Ledger?>(null) }
    var memberSheetTarget by remember { mutableStateOf<Ledger?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.switched) {
        if (uiState.switched) {
            val name = uiState.ledgers.firstOrNull { it.id == uiState.currentLedgerId }?.name
            snackbarHostState.showSnackbar("已切换到 ${name ?: ""}")
            viewModel.clearSwitched()
        }
    }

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
                            var showMenu by remember { mutableStateOf(false) }
                            ListItem(
                                headlineContent = { Text(ledger.name) },
                                supportingContent = { Text(if (ledger.type == "personal") "个人账本" else "共享账本") },
                                leadingContent = {
                                    if (ledger.id == uiState.currentLedgerId) {
                                        Icon(Icons.Default.Check, "当前", tint = MaterialTheme.colorScheme.primary)
                                    }
                                },
                                trailingContent = {
                                    Row {
                                        if (ledger.type == "shared") {
                                            IconButton(onClick = {
                                                memberSheetTarget = ledger
                                                viewModel.loadMembers(ledger.id)
                                            }) {
                                                Icon(Icons.Default.People, "成员")
                                            }
                                        }
                                        Box {
                                            IconButton(onClick = { showMenu = true }) {
                                                Icon(Icons.Default.MoreVert, "更多")
                                            }
                                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                                DropdownMenuItem(
                                                    text = { Text("重命名") },
                                                    onClick = {
                                                        showMenu = false
                                                        renameTarget = ledger
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("删除", color = MaterialTheme.colorScheme.error) },
                                                    onClick = {
                                                        showMenu = false
                                                        viewModel.deleteLedger(ledger.id)
                                                    }
                                                )
                                            }
                                        }
                                    }
                                },
                                modifier = Modifier.clickable { viewModel.switchLedger(ledger) }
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

    renameTarget?.let { ledger ->
        var newName by remember { mutableStateOf(ledger.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重命名账本") },
            text = {
                OutlinedTextField(value = newName, onValueChange = { newName = it }, label = { Text("账本名称") })
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.updateLedger(ledger.id, newName); renameTarget = null },
                    enabled = newName.isNotBlank()
                ) { Text("保存") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } }
        )
    }

    memberSheetTarget?.let { ledger ->
        MemberSheet(
            members = uiState.members,
            loading = uiState.membersLoading,
            onAddMember = { userId -> viewModel.addMember(ledger.id, userId) },
            onRemoveMember = { userId -> viewModel.removeMember(ledger.id, userId) },
            onDismiss = { memberSheetTarget = null }
        )
    }
}
