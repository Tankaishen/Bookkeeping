package com.bookkeeping.app.presentation.statistics.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.TrendPoint

@Composable
fun TrendLineChart(data: List<TrendPoint>, modifier: Modifier = Modifier) {
    if (data.isEmpty()) return

    val maxVal = data.maxOf { maxOf(it.income, it.expense) }.coerceAtLeast(1.0)

    Canvas(modifier = modifier.fillMaxWidth().height(200.dp)) {
        val padding = 16.dp.toPx()
        val chartWidth = size.width - padding * 2
        val chartHeight = size.height - padding * 2
        val stepX = if (data.size > 1) chartWidth / (data.size - 1) else chartWidth

        // Income line
        val incomePath = Path()
        data.forEachIndexed { i, point ->
            val x = padding + i * stepX
            val y = padding + chartHeight - (point.income / maxVal * chartHeight).toFloat()
            if (i == 0) incomePath.moveTo(x, y) else incomePath.lineTo(x, y)
        }
        drawPath(incomePath, Color(0xFF4CAF50), style = Stroke(width = 3f))

        // Expense line
        val expensePath = Path()
        data.forEachIndexed { i, point ->
            val x = padding + i * stepX
            val y = padding + chartHeight - (point.expense / maxVal * chartHeight).toFloat()
            if (i == 0) expensePath.moveTo(x, y) else expensePath.lineTo(x, y)
        }
        drawPath(expensePath, Color(0xFFF44336), style = Stroke(width = 3f))
    }
}
