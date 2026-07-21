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

        if (uiState.isLoading) {
            LoadingIndicator()
        } else {
            // Summary cards
            uiState.summary?.let { SummaryCards(summary = it) }

            Spacer(modifier = Modifier.height(24.dp))

            // Pie chart
            if (uiState.categoryStats.isNotEmpty()) {
                Text("分类占比", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
                        FilterChip(selected = uiState.categoryLevel == level, onClick = { viewModel.setCategoryLevel(level) }, label = { Text(label) })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                PieChart(data = uiState.categoryStats)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Trend
            if (uiState.trend.isNotEmpty()) {
                Text("收支趋势", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("day" to "日", "week" to "周", "month" to "月").forEach { (value, label) ->
                        FilterChip(selected = uiState.granularity == value, onClick = { viewModel.setGranularity(value) }, label = { Text(label) })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TrendLineChart(data = uiState.trend)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Monthly compare
            if (uiState.compare.isNotEmpty()) {
                Text("月度对比", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                CompareBarChart(data = uiState.compare)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Top categories
            if (uiState.topCategories.isNotEmpty()) {
                Text("Top 分类", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1 to "一级", 2 to "二级", 3 to "三级").forEach { (level, label) ->
                        FilterChip(selected = uiState.topLevel == level, onClick = { viewModel.setTopLevel(level) }, label = { Text(label) })
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                TopRankChart(data = uiState.topCategories)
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
