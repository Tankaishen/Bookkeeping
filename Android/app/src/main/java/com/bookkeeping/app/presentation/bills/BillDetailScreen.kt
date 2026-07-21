package com.bookkeeping.app.presentation.bills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import coil.compose.AsyncImage
import com.bookkeeping.app.presentation.components.AmountText
import com.bookkeeping.app.presentation.components.LoadingIndicator
import com.bookkeeping.app.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillDetailScreen(
    billId: Long,
    onEdit: () -> Unit,
    onBack: () -> Unit,
    viewModel: BillDetailViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDeleteDialog by remember { mutableStateOf(false) }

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

    LaunchedEffect(uiState.isDeleted) {
        if (uiState.isDeleted) onBack()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("账单详情") },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Default.ArrowBack, "返回") }
                },
                actions = {
                    IconButton(onClick = onEdit) { Icon(Icons.Default.Edit, "编辑") }
                    IconButton(onClick = { showDeleteDialog = true }) { Icon(Icons.Default.Delete, "删除") }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        when {
            uiState.isLoading -> LoadingIndicator(modifier = Modifier.padding(padding))
            uiState.bill != null -> {
                val bill = uiState.bill!!
                Column(
                    modifier = Modifier
                        .padding(padding)
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                ) {
                    AmountText(
                        amount = bill.amount,
                        type = bill.type,
                        showSign = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))

                    DetailRow("类型", when (bill.type) { "income" -> "收入"; "expense" -> "支出"; else -> "转账" })
                    DetailRow("分类", bill.categoryName ?: "-")
                    DetailRow("日期", DateUtils.toDisplayDate(bill.date))
                    DetailRow("币种", bill.currency ?: "CNY")
                    DetailRow("备注", bill.note ?: "-")

                    if (bill.transfer != null) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("转账信息", style = MaterialTheme.typography.titleMedium)
                        DetailRow("转出账户", bill.transfer.fromAccount ?: "-")
                        DetailRow("转入账户", bill.transfer.toAccount ?: "-")
                        DetailRow("汇率", bill.transfer.exchangeRate?.toString() ?: "-")
                    }

                    if (bill.attachments.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(16.dp))
                        Text("附件", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        var previewUrl by remember { mutableStateOf<String?>(null) }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(bill.attachments.size) { index ->
                                val attach = bill.attachments[index]
                                AsyncImage(
                                    model = viewModel.serverUrl + attach.fileUrl,
                                    contentDescription = attach.fileName,
                                    modifier = Modifier
                                        .size(100.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .clickable { previewUrl = viewModel.serverUrl + attach.fileUrl },
                                    contentScale = ContentScale.Crop
                                )
                            }
                        }
                        previewUrl?.let { url ->
                            AlertDialog(
                                onDismissRequest = { previewUrl = null },
                                text = {
                                    AsyncImage(
                                        model = url,
                                        contentDescription = null,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                },
                                confirmButton = {
                                    TextButton(onClick = { previewUrl = null }) { Text("关闭") }
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("确认删除") },
            text = { Text("删除后可在回收站恢复，确定要删除这笔账单吗？") },
            confirmButton = {
                TextButton(onClick = { showDeleteDialog = false; viewModel.deleteBill() }) {
                    Text("删除", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text = value, style = MaterialTheme.typography.bodyMedium)
    }
}
