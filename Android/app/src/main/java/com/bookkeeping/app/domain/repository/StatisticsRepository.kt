package com.bookkeeping.app.domain.repository

import com.bookkeeping.app.domain.model.*

interface StatisticsRepository {
    suspend fun getSummary(ledgerId: Long, start: String?, end: String?, type: String?, currency: String?): Result<Summary>
    suspend fun getByCategory(ledgerId: Long, start: String?, end: String?, type: String?, currency: String?, level: Int?): Result<List<CategoryStat>>
    suspend fun getTrend(ledgerId: Long, start: String?, end: String?, granularity: String?): Result<List<TrendPoint>>
    suspend fun getCompare(ledgerId: Long, start: String?, end: String?): Result<List<ComparePoint>>
    suspend fun getTop(ledgerId: Long, start: String?, end: String?, type: String?, limit: Int?, level: Int?): Result<List<TopCategory>>
}
