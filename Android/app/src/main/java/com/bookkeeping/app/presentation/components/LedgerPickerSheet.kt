package com.bookkeeping.app.presentation.components

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.Ledger

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LedgerPickerSheet(
    ledgers: List<Ledger>,
    currentLedgerId: Long?,
    onSelect: (Ledger) -> Unit,
    onManage: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(modifier = Modifier.padding(16.dp).fillMaxWidth()) {
            Text("切换账本", style = MaterialTheme.typography.titleLarge)
            Spacer(modifier = Modifier.height(16.dp))
            LazyColumn {
                items(ledgers) { ledger ->
                    ListItem(
                        headlineContent = { Text(ledger.name) },
                        supportingContent = {
                            Text(if (ledger.type == "personal") "个人账本" else "共享账本")
                        },
                        trailingContent = {
                            if (ledger.id == currentLedgerId) {
                                Icon(Icons.Default.Check, "当前", tint = MaterialTheme.colorScheme.primary)
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                    HorizontalDivider()
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            TextButton(onClick = onManage, modifier = Modifier.fillMaxWidth()) {
                Text("管理账本")
            }
            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}
