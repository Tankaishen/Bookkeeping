package com.bookkeeping.app.presentation.ledgers

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.LedgerMember
import com.bookkeeping.app.presentation.components.LoadingIndicator

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MemberSheet(
    members: List<LedgerMember>,
    loading: Boolean,
    onAddMember: (Long) -> Unit,
    onRemoveMember: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var userIdInput by remember { mutableStateOf("") }
    var removeTarget by remember { mutableStateOf<LedgerMember?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Text("成员管理", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = userIdInput,
                    onValueChange = { userIdInput = it },
                    label = { Text("用户 ID") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        userIdInput.toLongOrNull()?.let { id ->
                            onAddMember(id)
                            userIdInput = ""
                        }
                    },
                    enabled = userIdInput.toLongOrNull() != null
                ) {
                    Text("添加")
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            when {
                loading -> {
                    LoadingIndicator(modifier = Modifier.height(160.dp))
                }
                members.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(160.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("暂无成员", style = MaterialTheme.typography.bodyMedium)
                    }
                }
                else -> {
                    LazyColumn(modifier = Modifier.fillMaxWidth()) {
                        items(members, key = { it.id }) { member ->
                            ListItem(
                                headlineContent = { Text(member.username) },
                                supportingContent = { Text("ID: ${member.userId}") },
                                trailingContent = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        RoleBadge(role = member.role)
                                        if (member.role != "admin" && member.role != "owner") {
                                            IconButton(onClick = { removeTarget = member }) {
                                                Icon(
                                                    Icons.Default.Delete,
                                                    "移除",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            )
                            HorizontalDivider()
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(32.dp))
        }
    }

    removeTarget?.let { member ->
        AlertDialog(
            onDismissRequest = { removeTarget = null },
            title = { Text("移除成员") },
            text = { Text("确定要将 ${member.username} 从该账本中移除吗？") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onRemoveMember(member.userId)
                        removeTarget = null
                    }
                ) { Text("移除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { removeTarget = null }) { Text("取消") } }
        )
    }
}

@Composable
private fun RoleBadge(role: String) {
    val (label, containerColor, contentColor) = when (role) {
        "admin", "owner" -> Triple(
            "管理员",
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        else -> Triple(
            "成员",
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer
        )
    }
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = MaterialTheme.shapes.small
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
