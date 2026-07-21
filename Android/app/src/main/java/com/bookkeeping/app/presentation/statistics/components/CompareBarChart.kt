package com.bookkeeping.app.presentation.statistics.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.ComparePoint

@Composable
fun CompareBarChart(data: List<ComparePoint>, modifier: Modifier = Modifier) {
    if (data.isEmpty()) return
    val incomeColor = Color(0xFF4CAF50)
    val expenseColor = Color(0xFFF44336)
    val maxValue = data.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            val barGroupWidth = size.width / data.size
            val barWidth = barGroupWidth * 0.3f
            val gap = barGroupWidth * 0.1f

            data.forEachIndexed { index, point ->
                val x = index * barGroupWidth + gap
                val incomeHeight = (point.income / maxValue * size.height).toFloat()
                val expenseHeight = (point.expense / maxValue * size.height).toFloat()

                drawRect(color = incomeColor, topLeft = Offset(x, size.height - incomeHeight), size = Size(barWidth, incomeHeight))
                drawRect(color = expenseColor, topLeft = Offset(x + barWidth + gap, size.height - expenseHeight), size = Size(barWidth, expenseHeight))
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
            Text("收入", color = incomeColor, style = MaterialTheme.typography.labelSmall)
            Spacer(modifier = Modifier.width(16.dp))
            Text("支出", color = expenseColor, style = MaterialTheme.typography.labelSmall)
        }
    }
}
