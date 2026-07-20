package com.bookkeeping.app.presentation.statistics.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.Summary
import com.bookkeeping.app.presentation.theme.ExpenseRed
import com.bookkeeping.app.presentation.theme.IncomeGreen
import java.text.NumberFormat
import java.util.Locale

@Composable
fun SummaryCards(summary: Summary, modifier: Modifier = Modifier) {
    val fmt = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        minimumFractionDigits = 2; maximumFractionDigits = 2
    }
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        SummaryCard("收入", fmt.format(summary.totalIncome), IncomeGreen, Modifier.weight(1f))
        SummaryCard("支出", fmt.format(summary.totalExpense), ExpenseRed, Modifier.weight(1f))
        SummaryCard("结余", fmt.format(summary.balance), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
    }
}

@Composable
private fun SummaryCard(label: String, value: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    ElevatedCard(modifier = modifier) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(modifier = Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.titleMedium, color = color)
        }
    }
}
