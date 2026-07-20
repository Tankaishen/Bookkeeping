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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.bookkeeping.app.domain.model.CategoryStat

private val chartColors = listOf(
    Color(0xFF1976D2), Color(0xFF4CAF50), Color(0xFFFF9800), Color(0xFFE91E63),
    Color(0xFF9C27B0), Color(0xFF00BCD4), Color(0xFFFF5722), Color(0xFF607D8B)
)

@Composable
fun PieChart(data: List<CategoryStat>, modifier: Modifier = Modifier) {
    val total = data.sumOf { it.amount }.coerceAtLeast(1.0)

    Column(modifier = modifier.fillMaxWidth()) {
        Canvas(modifier = Modifier.fillMaxWidth().height(200.dp)) {
            val diameter = size.minDimension * 0.8f
            val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            var startAngle = -90f

            data.forEachIndexed { index, stat ->
                val sweep = (stat.amount / total * 360).toFloat()
                drawArc(
                    color = chartColors[index % chartColors.size],
                    startAngle = startAngle,
                    sweepAngle = sweep,
                    useCenter = true,
                    topLeft = topLeft,
                    size = Size(diameter, diameter)
                )
                startAngle += sweep
            }
        }

        // Legend
        data.take(6).forEachIndexed { index, stat ->
            Row(modifier = Modifier.padding(vertical = 2.dp)) {
                Canvas(modifier = Modifier.size(12.dp)) {
                    drawCircle(color = chartColors[index % chartColors.size])
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${stat.categoryName}  ${String.format("%.1f%%", stat.percentage * 100)}",
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }
    }
}
