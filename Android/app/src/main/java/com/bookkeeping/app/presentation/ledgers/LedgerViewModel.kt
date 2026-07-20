package com.bookkeeping.app.presentation.ledgers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.LedgerRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LedgerUiState(
    val ledgers: List<Ledger> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val currentLedgerId: Long = 1
)

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(LedgerUiState())
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()

    init { loadLedgers() }

    fun loadLedgers() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = ledgerRepository.getLedgers()) {
                is Result.Success -> _uiState.value = _uiState.value.copy(ledgers = result.data, isLoading = false)
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun createLedger(name: String, type: String) {
        viewModelScope.launch {
            when (ledgerRepository.createLedger(name, type)) {
                is Result.Success -> loadLedgers()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "创建失败")
                is Result.Loading -> {}
            }
        }
    }

    fun deleteLedger(id: Long) {
        viewModelScope.launch {
            when (ledgerRepository.deleteLedger(id)) {
                is Result.Success -> loadLedgers()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败")
                is Result.Loading -> {}
            }
        }
    }

    fun switchLedger(id: Long) {
        _uiState.value = _uiState.value.copy(currentLedgerId = id)
    }
}
