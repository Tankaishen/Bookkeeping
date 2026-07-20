package com.bookkeeping.app.data.repository

import com.bookkeeping.app.data.remote.api.StatisticsApi
import com.bookkeeping.app.data.remote.dto.ApiException
import com.bookkeeping.app.domain.model.*
import com.bookkeeping.app.domain.repository.StatisticsRepository
import javax.inject.Inject

class StatisticsRepositoryImpl @Inject constructor(private val statisticsApi: StatisticsApi) : StatisticsRepository {

    override suspend fun getSummary(ledgerId: Long, start: String?, end: String?, type: String?, currency: String?): Result<Summary> = safeApiCall {
        val r = statisticsApi.getSummary(ledgerId, start, end, type, currency)
        if (r.code == 0 && r.data != null) Summary(r.data.total_income, r.data.total_expense, r.data.balance)
        else throw ApiException(r.code, r.message)
    }

    override suspend fun getByCategory(ledgerId: Long, start: String?, end: String?, type: String?, currency: String?, level: Int?): Result<List<CategoryStat>> = safeApiCall {
        val r = statisticsApi.getByCategory(ledgerId, start, end, type, currency, level)
        if (r.code == 0 && r.data != null) r.data.map { CategoryStat(it.category_id, it.category_name, it.amount, it.percentage) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun getTrend(ledgerId: Long, start: String?, end: String?, granularity: String?): Result<List<TrendPoint>> = safeApiCall {
        val r = statisticsApi.getTrend(ledgerId, start, end, granularity)
        if (r.code == 0 && r.data != null) r.data.map { TrendPoint(it.period, it.income, it.expense) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun getCompare(ledgerId: Long, start: String?, end: String?): Result<List<ComparePoint>> = safeApiCall {
        val r = statisticsApi.getCompare(ledgerId, start, end)
        if (r.code == 0 && r.data != null) r.data.map { ComparePoint(it.month, it.income, it.expense) }
        else throw ApiException(r.code, r.message)
    }

    override suspend fun getTop(ledgerId: Long, start: String?, end: String?, type: String?, limit: Int?, level: Int?): Result<List<TopCategory>> = safeApiCall {
        val r = statisticsApi.getTop(ledgerId, start, end, type, limit, level)
        if (r.code == 0 && r.data != null) r.data.map { TopCategory(it.category_id, it.category_name, it.amount) }
        else throw ApiException(r.code, r.message)
    }
}
