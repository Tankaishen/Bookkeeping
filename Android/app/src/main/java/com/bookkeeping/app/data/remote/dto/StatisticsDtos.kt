package com.bookkeeping.app.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class SummaryDto(val total_income: Double, val total_expense: Double, val balance: Double)

@JsonClass(generateAdapter = true)
data class CategoryStatDto(val category_id: Long?, val category_name: String, val amount: Double, val percentage: Double)

@JsonClass(generateAdapter = true)
data class TrendPointDto(val period: String, val income: Double, val expense: Double)

@JsonClass(generateAdapter = true)
data class CompareDto(val month: String, val income: Double, val expense: Double)

@JsonClass(generateAdapter = true)
data class TopCategoryDto(val category_id: Long?, val category_name: String, val amount: Double)
