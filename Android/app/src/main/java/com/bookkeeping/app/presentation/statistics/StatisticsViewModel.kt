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
    val summaryLoading: Boolean = false,
    val categoryLoading: Boolean = false,
    val trendLoading: Boolean = false,
    val compareLoading: Boolean = false,
    val topLoading: Boolean = false,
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

    // 请求序号：快速切换时丢弃过期响应，避免旧数据闪现
    private var summarySeq = 0
    private var categorySeq = 0
    private var trendSeq = 0
    private var compareSeq = 0
    private var topSeq = 0

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadAll()
                }
            }
        }
    }

    /** 全量加载：首次进入、切换账本、修改日期范围。仅在完全无数据时显示整屏 loading。 */
    fun loadAll() {
        if (_uiState.value.summary == null && _uiState.value.trend.isEmpty()) {
            _uiState.value = _uiState.value.copy(isLoading = true)
        }
        loadSummary()
        loadCategory()
        loadTrend()
        loadCompare()
        loadTop()
    }

    fun setDateRange(start: String, end: String) {
        _uiState.value = _uiState.value.copy(startDate = start, endDate = end)
        loadAll()
    }

    fun setType(type: String) {
        _uiState.value = _uiState.value.copy(type = type)
        loadSummary()
        loadCategory()
        loadTop()
    }

    fun setGranularity(granularity: String) {
        _uiState.value = _uiState.value.copy(granularity = granularity)
        loadTrend()
    }

    fun setCategoryLevel(level: Int) {
        _uiState.value = _uiState.value.copy(categoryLevel = level)
        loadCategory()
    }

    fun setTopLevel(level: Int) {
        _uiState.value = _uiState.value.copy(topLevel = level)
        loadTop()
    }

    private fun loadSummary() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++summarySeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(summaryLoading = true)
            when (val r = getStatisticsUseCase.getSummary(ledgerId, state.startDate, state.endDate, state.type)) {
                is Result.Success -> if (seq == summarySeq) {
                    _uiState.value = _uiState.value.copy(summary = r.data, summaryLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == summarySeq) {
                    _uiState.value = _uiState.value.copy(summaryLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadCategory() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++categorySeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(categoryLoading = true)
            when (val r = getStatisticsUseCase.getByCategory(ledgerId, state.startDate, state.endDate, state.type, level = state.categoryLevel)) {
                is Result.Success -> if (seq == categorySeq) {
                    _uiState.value = _uiState.value.copy(categoryStats = r.data, categoryLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == categorySeq) {
                    _uiState.value = _uiState.value.copy(categoryLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadTrend() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++trendSeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(trendLoading = true)
            when (val r = getStatisticsUseCase.getTrend(ledgerId, state.startDate, state.endDate, state.granularity)) {
                is Result.Success -> if (seq == trendSeq) {
                    _uiState.value = _uiState.value.copy(trend = r.data, trendLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == trendSeq) {
                    _uiState.value = _uiState.value.copy(trendLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadCompare() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++compareSeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(compareLoading = true)
            when (val r = getStatisticsUseCase.getCompare(ledgerId, state.startDate, state.endDate)) {
                is Result.Success -> if (seq == compareSeq) {
                    _uiState.value = _uiState.value.copy(compare = r.data, compareLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == compareSeq) {
                    _uiState.value = _uiState.value.copy(compareLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    private fun loadTop() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        val state = _uiState.value
        val seq = ++topSeq
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(topLoading = true)
            when (val r = getStatisticsUseCase.getTop(ledgerId, state.startDate, state.endDate, state.type, level = state.topLevel)) {
                is Result.Success -> if (seq == topSeq) {
                    _uiState.value = _uiState.value.copy(topCategories = r.data, topLoading = false, isLoading = false, error = null)
                }
                is Result.Error -> if (seq == topSeq) {
                    _uiState.value = _uiState.value.copy(topLoading = false, isLoading = false, error = "加载统计数据失败")
                }
                is Result.Loading -> {}
            }
        }
    }
}
