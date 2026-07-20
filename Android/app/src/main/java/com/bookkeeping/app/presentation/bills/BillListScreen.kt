package com.bookkeeping.app.presentation.bills

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.presentation.components.AmountText
import com.bookkeeping.app.presentation.components.LoadingIndicator
import com.bookkeeping.app.util.DateUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BillListScreen(
    onBillClick: (Long) -> Unit,
    onCreateBill: () -> Unit,
    viewModel: BillListViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(uiState.error) {
        uiState.error?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = onCreateBill) {
                Icon(Icons.Default.Add, contentDescription = "记一笔")
            }
        }
    ) { padding ->
        Column(modifier = Modifier.padding(padding)) {
            // Filter chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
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
                                BillListItem(bill = bill, onClick = { onBillClick(bill.id) })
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
        }
    }
}

@Composable
fun BillListItem(bill: Bill, onClick: () -> Unit) {
    ListItem(
        headlineContent = {
            Text(text = bill.categoryName ?: bill.type)
        },
        supportingContent = {
            bill.note?.let { Text(text = it, maxLines = 1) }
        },
        trailingContent = {
            AmountText(amount = bill.amount, type = bill.type)
        },
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        colors = ListItemDefaults.colors()
    )
}
