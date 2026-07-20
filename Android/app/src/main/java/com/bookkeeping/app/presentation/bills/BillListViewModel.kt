package com.bookkeeping.app.presentation.bills

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.usecase.bill.DeleteBillUseCase
import com.bookkeeping.app.domain.usecase.bill.GetBillsUseCase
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
    val currentLedgerId: Long = 1
)

@HiltViewModel
class BillListViewModel @Inject constructor(
    private val getBillsUseCase: GetBillsUseCase,
    private val deleteBillUseCase: DeleteBillUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(BillListUiState())
    val uiState: StateFlow<BillListUiState> = _uiState.asStateFlow()

    init {
        loadBills(refresh = true)
    }

    fun loadBills(refresh: Boolean = false) {
        val state = _uiState.value
        val page = if (refresh) 1 else state.currentPage

        viewModelScope.launch {
            _uiState.value = state.copy(
                isLoading = !refresh && state.bills.isEmpty(),
                isRefreshing = refresh
            )
            when (val result = getBillsUseCase(
                ledgerId = state.currentLedgerId,
                page = page,
                pageSize = 20,
                type = state.filterType,
                keyword = state.keyword,
                startDate = state.startDate,
                endDate = state.endDate
            )) {
                is Result.Success -> {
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

    fun deleteBill(billId: Long) {
        viewModelScope.launch {
            val state = _uiState.value
            when (deleteBillUseCase(state.currentLedgerId, billId)) {
                is Result.Success -> {
                    _uiState.value = state.copy(bills = state.bills.filter { it.id != billId })
                }
                is Result.Error -> {
                    _uiState.value = state.copy(error = "删除失败")
                }
                is Result.Loading -> {}
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
