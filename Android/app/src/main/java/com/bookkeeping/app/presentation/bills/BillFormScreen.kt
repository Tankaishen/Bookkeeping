package com.bookkeeping.app.presentation.bills

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.util.ImageCompressor

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillFormScreen(
    billId: Long?,
    onSaved: () -> Unit,
    onCancel: () -> Unit,
    viewModel: BillFormViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showCategoryPicker by remember { mutableStateOf(false) }
    val context = LocalContext.current

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(5)
    ) { uris ->
        uris.forEach { uri ->
            ImageCompressor.compress(context, uri)?.let { file ->
                viewModel.addPendingFile(file)
            }
        }
    }

    LaunchedEffect(uiState.isSaved) {
        if (uiState.isSaved) onSaved()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Type selector
        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
            SegmentedButton(
                selected = uiState.type == "expense",
                onClick = { viewModel.onTypeChange("expense") },
                shape = SegmentedButtonDefaults.itemShape(index = 0, count = 3)
            ) { Text("支出") }
            SegmentedButton(
                selected = uiState.type == "income",
                onClick = { viewModel.onTypeChange("income") },
                shape = SegmentedButtonDefaults.itemShape(index = 1, count = 3)
            ) { Text("收入") }
            SegmentedButton(
                selected = uiState.type == "transfer",
                onClick = { viewModel.onTypeChange("transfer") },
                shape = SegmentedButtonDefaults.itemShape(index = 2, count = 3)
            ) { Text("转账") }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Amount
        OutlinedTextField(
            value = uiState.amount,
            onValueChange = viewModel::onAmountChange,
            label = { Text("金额") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Category (not for transfer)
        if (uiState.type != "transfer") {
            OutlinedTextField(
                value = uiState.categoryName ?: "",
                onValueChange = {},
                label = { Text("分类") },
                readOnly = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    TextButton(onClick = { showCategoryPicker = true }) { Text("选择") }
                }
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        // Date
        OutlinedTextField(
            value = uiState.date,
            onValueChange = viewModel::onDateChange,
            label = { Text("日期 (yyyy-MM-dd)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Note
        OutlinedTextField(
            value = uiState.note,
            onValueChange = viewModel::onNoteChange,
            label = { Text("备注") },
            modifier = Modifier.fillMaxWidth(),
            maxLines = 3
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Currency
        OutlinedTextField(
            value = uiState.currency,
            onValueChange = viewModel::onCurrencyChange,
            label = { Text("币种") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        // Attachments section
        Spacer(modifier = Modifier.height(16.dp))
        Text("附件", style = MaterialTheme.typography.titleSmall)
        Spacer(modifier = Modifier.height(8.dp))

        val existingAttachments = uiState.existingAttachments.filter {
            it.id !in uiState.removedAttachmentIds
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(existingAttachments.size) { index ->
                val attach = existingAttachments[index]
                Box {
                    AsyncImage(
                        model = viewModel.serverUrl + attach.fileUrl,
                        contentDescription = attach.fileName,
                        modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    IconButton(
                        onClick = { viewModel.removeExistingAttachment(attach.id) },
                        modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, "移除", modifier = Modifier.size(16.dp))
                    }
                }
            }
            items(uiState.pendingFiles.size) { index ->
                val file = uiState.pendingFiles[index]
                Box {
                    AsyncImage(
                        model = file,
                        contentDescription = null,
                        modifier = Modifier.size(80.dp).clip(RoundedCornerShape(8.dp)),
                        contentScale = ContentScale.Crop
                    )
                    IconButton(
                        onClick = { viewModel.removePendingFile(index) },
                        modifier = Modifier.align(Alignment.TopEnd).size(24.dp)
                    ) {
                        Icon(Icons.Default.Close, "移除", modifier = Modifier.size(16.dp))
                    }
                }
            }
            item {
                OutlinedCard(modifier = Modifier.size(80.dp), onClick = {
                    imagePickerLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                        Icon(Icons.Default.Add, "添加附件")
                    }
                }
            }
        }

        // Transfer fields
        if (uiState.type == "transfer") {
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.fromAccount,
                onValueChange = viewModel::onFromAccountChange,
                label = { Text("转出账户") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.toAccount,
                onValueChange = viewModel::onToAccountChange,
                label = { Text("转入账户") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = uiState.exchangeRate,
                onValueChange = viewModel::onExchangeRateChange,
                label = { Text("汇率（可选）") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (uiState.error != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Text(text = uiState.error!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }

        Spacer(modifier = Modifier.height(32.dp))

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            OutlinedButton(
                onClick = onCancel,
                modifier = Modifier.weight(1f).height(48.dp)
            ) { Text("取消") }
            Button(
                onClick = viewModel::save,
                enabled = !uiState.isSaving,
                modifier = Modifier.weight(1f).height(48.dp)
            ) {
                if (uiState.isSaving) CircularProgressIndicator(modifier = Modifier.size(24.dp))
                else Text(if (uiState.isEdit) "保存修改" else "记一笔")
            }
        }
    }

    // Category picker bottom sheet
    if (showCategoryPicker) {
        CategoryPickerSheet(
            categories = uiState.categories.filter {
                it.type == if (uiState.type == "income") "income" else "expense"
            },
            onSelect = { id, name ->
                viewModel.onCategorySelect(id, name)
                showCategoryPicker = false
            },
            onDismiss = { showCategoryPicker = false }
        )
    }
}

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
