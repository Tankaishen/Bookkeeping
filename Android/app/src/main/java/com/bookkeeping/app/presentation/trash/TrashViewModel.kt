package com.bookkeeping.app.presentation.trash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Bill
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.BillRepository
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TrashUiState(
    val bills: List<Bill> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)

@HiltViewModel
class TrashViewModel @Inject constructor(
    private val billRepository: BillRepository,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(TrashUiState())
    val uiState: StateFlow<TrashUiState> = _uiState.asStateFlow()

    private var hasLoadedOnce = false

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadTrash()
                }
            }
        }
    }

    /** 页面重新可见时调用（从详情页删除账单后返回时刷新）。 */
    fun onResume() {
        if (hasLoadedOnce) {
            loadTrash()
        }
    }

    fun loadTrash() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = billRepository.getTrash(ledgerId, 1, 50)) {
                is Result.Success -> {
                    hasLoadedOnce = true
                    _uiState.value = TrashUiState(bills = result.data.list)
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun restore(billId: Long) {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            when (billRepository.restoreBill(ledgerId, billId)) {
                is Result.Success -> loadTrash()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "恢复失败")
                is Result.Loading -> {}
            }
        }
    }

    fun emptyTrash() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            when (billRepository.emptyTrash(ledgerId)) {
                is Result.Success -> _uiState.value = TrashUiState()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "清空失败")
                is Result.Loading -> {}
            }
        }
    }
}
