package com.bookkeeping.app.presentation.statistics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.*
import com.bookkeeping.app.domain.usecase.statistics.GetStatisticsUseCase
import com.bookkeeping.app.util.DateUtils
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class StatisticsUiState(
    val summary: Summary? = null,
    val categoryStats: List<CategoryStat> = emptyList(),
    val trend: List<TrendPoint> = emptyList(),
    val compare: List<ComparePoint> = emptyList(),
    val topCategories: List<TopCategory> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val startDate: String = DateUtils.startOfMonth(),
    val endDate: String = DateUtils.endOfMonth(),
    val type: String = "expense",
    val granularity: String = "day",
    val categoryLevel: Int = 1,
    val topLevel: Int = 1
)

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val getStatisticsUseCase: GetStatisticsUseCase,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(StatisticsUiState())
    val uiState: StateFlow<StatisticsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadAll()
                }
            }
        }
    }

    fun loadAll() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            val summaryResult = getStatisticsUseCase.getSummary(ledgerId, state.startDate, state.endDate, state.type)
            val categoryResult = getStatisticsUseCase.getByCategory(ledgerId, state.startDate, state.endDate, state.type, level = state.categoryLevel)
            val trendResult = getStatisticsUseCase.getTrend(ledgerId, state.startDate, state.endDate, state.granularity)
            val compareResult = getStatisticsUseCase.getCompare(ledgerId, state.startDate, state.endDate)
            val topResult = getStatisticsUseCase.getTop(ledgerId, state.startDate, state.endDate, state.type, level = state.topLevel)

            val allFailed = listOf(summaryResult, categoryResult, trendResult, compareResult, topResult)
                .all { it is Result.Error }

            _uiState.value = _uiState.value.copy(
                isLoading = false,
                error = if (allFailed) "加载统计数据失败" else null,
                summary = (summaryResult as? Result.Success)?.data,
                categoryStats = (categoryResult as? Result.Success)?.data ?: emptyList(),
                trend = (trendResult as? Result.Success)?.data ?: emptyList(),
                compare = (compareResult as? Result.Success)?.data ?: emptyList(),
                topCategories = (topResult as? Result.Success)?.data ?: emptyList()
            )
        }
    }

    fun setDateRange(start: String, end: String) {
        _uiState.value = _uiState.value.copy(startDate = start, endDate = end)
        loadAll()
    }

    fun setType(type: String) {
        _uiState.value = _uiState.value.copy(type = type)
        loadAll()
    }

    fun setGranularity(granularity: String) {
        _uiState.value = _uiState.value.copy(granularity = granularity)
        loadAll()
    }

    fun setCategoryLevel(level: Int) {
        _uiState.value = _uiState.value.copy(categoryLevel = level)
        loadAll()
    }

    fun setTopLevel(level: Int) {
        _uiState.value = _uiState.value.copy(topLevel = level)
        loadAll()
    }
}
