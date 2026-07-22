package com.bookkeeping.app.presentation.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.usecase.bill.BatchDeleteBillsUseCase
import com.bookkeeping.app.domain.usecase.bill.DeleteBillUseCase
import com.bookkeeping.app.domain.usecase.bill.GetBillsUseCase
import com.bookkeeping.app.domain.usecase.category.GetCategoriesUseCase
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BillListUiState(
    val bills: List<Bill> = emptyList(),
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val error: String? = null,
    val currentPage: Int = 1,
    val totalItems: Long = 0,
    val hasMore: Boolean = true,
    val filterType: String? = null,
    val keyword: String? = null,
    val startDate: String? = null,
    val endDate: String? = null,
    val categoryId: Long? = null,
    val categories: List<Category> = emptyList(),
    val selectionMode: Boolean = false,
    val selectedIds: Set<Long> = emptySet(),
    val isBatchDeleting: Boolean = false
)

@HiltViewModel
class BillListViewModel @Inject constructor(
    private val getBillsUseCase: GetBillsUseCase,
    private val deleteBillUseCase: DeleteBillUseCase,
    private val batchDeleteBillsUseCase: BatchDeleteBillsUseCase,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillListUiState())
    val uiState: StateFlow<BillListUiState> = _uiState.asStateFlow()

    // 首次进入由 init 中的账本监听负责加载；首次加载完成后，其后每次 ON_RESUME 都刷新
    private var hasLoadedOnce = false

    /** 页面（重新）可见时调用。首次进入跳过（避免与 init 加载重复请求），其后返回时刷新最新数据。 */
    fun onResume() {
        if (hasLoadedOnce) {
            refresh()
        }
    }

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadBills(refresh = true)
                    loadCategories()
                }
            }
        }
    }

    private fun currentLedgerId(): Long = ledgerManager.currentLedgerId.value ?: 0L

    private fun loadCategories() {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        viewModelScope.launch {
            when (val result = getCategoriesUseCase(ledgerId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(categories = result.data)
                is Result.Error -> {}
                is Result.Loading -> {}
            }
        }
    }

    fun loadBills(refresh: Boolean = false) {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        val state = _uiState.value
        val page = if (refresh) 1 else state.currentPage

        viewModelScope.launch {
            _uiState.value = state.copy(
                isLoading = !refresh && state.bills.isEmpty(),
                isRefreshing = refresh
            )
            when (val result = getBillsUseCase(
                ledgerId = ledgerId,
                page = page,
                pageSize = 20,
                type = state.filterType,
                keyword = state.keyword,
                categoryId = state.categoryId,
                startDate = state.startDate,
                endDate = state.endDate
            )) {
                is Result.Success -> {
                    hasLoadedOnce = true
                    val pageData = result.data
                    val newBills = if (refresh) pageData.list else state.bills + pageData.list
                    _uiState.value = _uiState.value.copy(
                        bills = newBills,
                        isLoading = false,
                        isRefreshing = false,
                        currentPage = page + 1,
                        totalItems = pageData.total,
                        hasMore = newBills.size < pageData.total,
                        error = null
                    )
                }
                is Result.Error -> {
                    hasLoadedOnce = true
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        isRefreshing = false,
                        error = when (val e = result.error) {
                            is com.bookkeeping.app.domain.model.AppError.NetworkError -> e.message
                            is com.bookkeeping.app.domain.model.AppError.ApiError -> e.message
                            else -> "加载失败"
                        }
                    )
                }
                is Result.Loading -> {}
            }
        }
    }

    fun refresh() = loadBills(refresh = true)

    fun loadMore() {
        if (_uiState.value.hasMore && !_uiState.value.isLoading) {
            _uiState.value = _uiState.value.copy(isLoading = true)
            loadBills(refresh = false)
        }
    }

    fun setFilter(type: String?) {
        _uiState.value = _uiState.value.copy(filterType = type)
        loadBills(refresh = true)
    }

    fun setKeyword(keyword: String?) {
        _uiState.value = _uiState.value.copy(keyword = keyword)
        loadBills(refresh = true)
    }

    fun setDateRange(start: String?, end: String?) {
        _uiState.value = _uiState.value.copy(startDate = start, endDate = end)
        loadBills(refresh = true)
    }

    fun setCategoryId(categoryId: Long?) {
        _uiState.value = _uiState.value.copy(categoryId = categoryId)
        loadBills(refresh = true)
    }

    fun deleteBill(billId: Long) {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        viewModelScope.launch {
            val state = _uiState.value
            when (val result = deleteBillUseCase(ledgerId, billId)) {
                is Result.Success -> {
                    _uiState.value = state.copy(bills = state.bills.filter { it.id != billId })
                }
                is Result.Error -> {
                    val msg = when (val err = result.error) {
                        is com.bookkeeping.app.domain.model.AppError.NetworkError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ApiError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ConflictError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.AuthError -> "登录已过期，请重新登录"
                    }
                    _uiState.value = state.copy(error = "删除失败: $msg")
                }
                is Result.Loading -> {}
            }
        }
    }

    fun enterSelectionMode(firstId: Long) {
        _uiState.value = _uiState.value.copy(selectionMode = true, selectedIds = setOf(firstId))
    }

    fun exitSelectionMode() {
        _uiState.value = _uiState.value.copy(selectionMode = false, selectedIds = emptySet())
    }

    fun toggleSelect(id: Long) {
        val current = _uiState.value.selectedIds
        _uiState.value = _uiState.value.copy(
            selectedIds = if (current.contains(id)) current - id else current + id
        )
    }

    fun toggleSelectAll() {
        val state = _uiState.value
        val allIds = state.bills.map { it.id }.toSet()
        _uiState.value = state.copy(
            selectedIds = if (state.selectedIds == allIds) emptySet() else allIds
        )
    }

    fun batchDeleteSelected() {
        val ledgerId = currentLedgerId()
        if (ledgerId == 0L) return
        val ids = _uiState.value.selectedIds.toList()
        if (ids.isEmpty()) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isBatchDeleting = true)
            when (val result = batchDeleteBillsUseCase(ledgerId, ids)) {
                is Result.Success -> {
                    val state = _uiState.value
                    _uiState.value = state.copy(
                        bills = state.bills.filter { it.id !in state.selectedIds },
                        selectionMode = false,
                        selectedIds = emptySet(),
                        isBatchDeleting = false
                    )
                }
                is Result.Error -> {
                    // 失败时保留多选状态以便重试
                    val msg = when (val err = result.error) {
                        is com.bookkeeping.app.domain.model.AppError.NetworkError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ApiError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.ConflictError -> err.message
                        is com.bookkeeping.app.domain.model.AppError.AuthError -> "登录已过期，请重新登录"
                    }
                    _uiState.value = _uiState.value.copy(isBatchDeleting = false, error = "批量删除失败: $msg")
                }
                is Result.Loading -> {}
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
