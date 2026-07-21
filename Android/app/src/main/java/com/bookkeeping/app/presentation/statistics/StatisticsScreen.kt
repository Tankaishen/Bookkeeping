package com.bookkeeping.app.presentation.statistics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.presentation.components.ErrorBanner
import com.bookkeeping.app.presentation.components.LoadingIndicator
import com.bookkeeping.app.presentation.statistics.components.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    var showDateRangePicker by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        // Date range selector
        OutlinedCard(
            onClick = { showDateRangePicker = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("${uiState.startDate} ~ ${uiState.endDate}")
                Icon(Icons.Default.DateRange, contentDescription = "选择日期")
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Type filter
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = uiState.type == "expense", onClick = { viewModel.setType("expense") }, label = { Text("支出") })
            FilterChip(selected = uiState.type == "income", onClick = { viewModel.setType("income") }, label = { Text("收入") })
        }

        Spacer(modifier = Modifier.height(16.dp))

        uiState.error?.let { ErrorBanner(message = it) }

        if (uiState.isLoading) {
            LoadingIndicator()
        } else {
            // Summary cards
            uiState.summary?.let { SummaryCards(summary = it) }

            Spacer(modifier = Modifier.height(24.dp))

            // 分类占比：层级切换始终可见；空数据显示占位，区块不再消失
            Text("分类占比", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
                    FilterChip(selected = uiState.categoryLevel == level, onClick = { viewModel.setCategoryLevel(level) }, label = { Text(label) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.categoryLoading -> SectionLoading()
                uiState.categoryStats.isEmpty() -> EmptyPlaceholder()
                else -> PieChart(data = uiState.categoryStats)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 收支趋势
            Text("收支趋势", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("day" to "日", "week" to "周", "month" to "月").forEach { (value, label) ->
                    FilterChip(selected = uiState.granularity == value, onClick = { viewModel.setGranularity(value) }, label = { Text(label) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.trendLoading -> SectionLoading()
                uiState.trend.isEmpty() -> EmptyPlaceholder()
                else -> TrendLineChart(data = uiState.trend)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 月度对比
            Text("月度对比", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.compareLoading -> SectionLoading()
                uiState.compare.isEmpty() -> EmptyPlaceholder()
                else -> CompareBarChart(data = uiState.compare)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Top 分类：层级切换始终可见
            Text("Top 分类", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
                    FilterChip(selected = uiState.topLevel == level, onClick = { viewModel.setTopLevel(level) }, label = { Text(label) })
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            when {
                uiState.topLoading -> SectionLoading()
                uiState.topCategories.isEmpty() -> EmptyPlaceholder()
                else -> TopRankChart(data = uiState.topCategories)
            }
        }
    }

    // Date range picker dialog
    if (showDateRangePicker) {
        var startText by remember { mutableStateOf(uiState.startDate) }
        var endText by remember { mutableStateOf(uiState.endDate) }

        AlertDialog(
            onDismissRequest = { showDateRangePicker = false },
            title = { Text("选择日期范围") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = startText,
                        onValueChange = { startText = it },
                        label = { Text("开始日期 (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = endText,
                        onValueChange = { endText = it },
                        label = { Text("结束日期 (yyyy-MM-dd)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.setDateRange(startText, endText)
                    showDateRangePicker = false
                }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangePicker = false }) {
                    Text("取消")
                }
            }
        )
    }
}

@Composable
private fun SectionLoading() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(24.dp))
    }
}

@Composable
private fun EmptyPlaceholder() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Text("暂无数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
