package com.bookkeeping.app.presentation.bills

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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

    init { loadBill() }

    fun loadBill() {
        viewModelScope.launch {
            _uiState.value = BillDetailUiState(isLoading = true)
            when (val result = billRepository.getBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = BillDetailUiState(bill = result.data, isLoading = false)
                is Result.Error -> _uiState.value = BillDetailUiState(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun deleteBill() {
        viewModelScope.launch {
            when (billRepository.deleteBill(ledgerId(), billId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(isDeleted = true)
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败")
                is Result.Loading -> {}
            }
        }
    }
}
