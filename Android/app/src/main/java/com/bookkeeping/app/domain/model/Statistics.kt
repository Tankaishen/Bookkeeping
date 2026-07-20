package com.bookkeeping.app.domain.model

data class Summary(val totalIncome: Double, val totalExpense: Double, val balance: Double)

data class CategoryStat(val categoryId: Long?, val categoryName: String, val amount: Double, val percentage: Double)

data class TrendPoint(val period: String, val income: Double, val expense: Double)

data class ComparePoint(val month: String, val income: Double, val expense: Double)

data class TopCategory(val categoryId: Long?, val categoryName: String, val amount: Double)
