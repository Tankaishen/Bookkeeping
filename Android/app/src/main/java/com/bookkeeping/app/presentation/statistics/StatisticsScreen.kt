package com.bookkeeping.app.presentation.statistics

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import com.bookkeeping.app.presentation.components.LoadingIndicator
import com.bookkeeping.app.presentation.statistics.components.*

@Composable
fun StatisticsScreen(
    viewModel: StatisticsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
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
                PieChart(data = uiState.categoryStats)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Trend
            if (uiState.trend.isNotEmpty()) {
                Text("收支趋势", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                TrendLineChart(data = uiState.trend)
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Top categories
            if (uiState.topCategories.isNotEmpty()) {
                Text("Top 分类", style = MaterialTheme.typography.titleMedium)
                Spacer(modifier = Modifier.height(8.dp))
                TopRankChart(data = uiState.topCategories)
            }
        }
    }
}
