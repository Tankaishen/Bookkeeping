package com.bookkeeping.app.domain.usecase.statistics

import com.bookkeeping.app.domain.model.*
import com.bookkeeping.app.domain.repository.StatisticsRepository
import javax.inject.Inject

class GetStatisticsUseCase @Inject constructor(private val statisticsRepository: StatisticsRepository) {
    suspend fun getSummary(ledgerId: Long, start: String?, end: String?, type: String? = null, currency: String? = null): Result<Summary> = statisticsRepository.getSummary(ledgerId, start, end, type, currency)
    suspend fun getByCategory(ledgerId: Long, start: String?, end: String?, type: String? = null, currency: String? = null, level: Int? = null): Result<List<CategoryStat>> = statisticsRepository.getByCategory(ledgerId, start, end, type, currency, level)
    suspend fun getTrend(ledgerId: Long, start: String?, end: String?, granularity: String? = null): Result<List<TrendPoint>> = statisticsRepository.getTrend(ledgerId, start, end, granularity)
    suspend fun getCompare(ledgerId: Long, start: String?, end: String?): Result<List<ComparePoint>> = statisticsRepository.getCompare(ledgerId, start, end)
    suspend fun getTop(ledgerId: Long, start: String?, end: String?, type: String? = null, limit: Int? = 10, level: Int? = null): Result<List<TopCategory>> = statisticsRepository.getTop(ledgerId, start, end, type, limit, level)
}
