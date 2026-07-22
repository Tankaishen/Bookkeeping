package com.bookkeeping.app.presentation.bills

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import com.bookkeeping.app.util.LedgerManager
import com.bookkeeping.app.util.TokenManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BillDetailUiState(
    val bill: Bill? = null,
    val isLoading: Boolean = true,
    val error: String? = null,
    val isDeleted: Boolean = false
)

@HiltViewModel
class BillDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val billRepository: BillRepository,
    private val ledgerManager: LedgerManager,
    private val tokenManager: TokenManager
) : ViewModel() {

    val serverUrl: String get() = tokenManager.serverUrl

    private val billId: Long = savedStateHandle.get<Long>("billId") ?: 0L
    private fun ledgerId(): Long = ledgerManager.currentLedgerId.value ?: 0L

    private val _uiState = MutableStateFlow(BillDetailUiState())
    val uiState: StateFlow<BillDetailUiState> = _uiState.asStateFlow()

    fun loadBill() {
        viewModelScope.launch {
            // 已有旧数据时继续展示旧数据，加载完成后原地更新（避免从编辑页返回时整屏闪烁）
            if (_uiState.value.bill == null) {
                _uiState.value = _uiState.value.copy(isLoading = true)
            }
            when (val result = billRepository.getBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(bill = result.data, isLoading = false, error = null)
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun deleteBill() {
        viewModelScope.launch {
            when (val result = billRepository.deleteBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(isDeleted = true)
                is Result.Error -> {
                    val msg = when (val err = result.error) {
                        is AppError.NetworkError -> err.message
                        is AppError.ApiError -> err.message
                        is AppError.ConflictError -> err.message
                        is AppError.AuthError -> "登录已过期，请重新登录"
                    }
                    _uiState.value = _uiState.value.copy(error = "删除失败: $msg")
                }
                is Result.Loading -> {}
            }
        }
    }

    fun clearError() {
        _uiState.value = _uiState.value.copy(error = null)
    }
}
