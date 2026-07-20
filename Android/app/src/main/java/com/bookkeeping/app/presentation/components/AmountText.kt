package com.bookkeeping.app.presentation.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.bookkeeping.app.presentation.theme.ExpenseRed
import com.bookkeeping.app.presentation.theme.IncomeGreen
import com.bookkeeping.app.presentation.theme.TransferBlue
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

@Composable
fun AmountText(amount: Double, type: String, modifier: Modifier = Modifier, showSign: Boolean = true) {
    val color = when (type) { "income" -> IncomeGreen; "expense" -> ExpenseRed; else -> TransferBlue }
    val sign = when { !showSign -> ""; type == "income" -> "+"; type == "expense" -> "-"; else -> "" }
    val formatted = NumberFormat.getNumberInstance(Locale.getDefault()).apply { minimumFractionDigits = 2; maximumFractionDigits = 2 }.format(abs(amount))
    Text(text = "$sign$formatted", color = color, style = MaterialTheme.typography.titleMedium, modifier = modifier)
}
