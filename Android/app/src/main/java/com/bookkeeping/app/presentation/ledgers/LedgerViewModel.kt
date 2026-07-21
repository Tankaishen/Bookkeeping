package com.bookkeeping.app.presentation.ledgers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Ledger
import com.bookkeeping.app.domain.model.LedgerMember
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.LedgerRepository
import com.bookkeeping.app.util.LedgerManager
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
    val currentLedgerId: Long? = null,
    val switched: Boolean = false,
    val members: List<LedgerMember> = emptyList(),
    val membersLoading: Boolean = false
)

@HiltViewModel
class LedgerViewModel @Inject constructor(
    private val ledgerRepository: LedgerRepository,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LedgerUiState())
    val uiState: StateFlow<LedgerUiState> = _uiState.asStateFlow()

    init {
        _uiState.value = _uiState.value.copy(currentLedgerId = ledgerManager.currentLedgerId.value)
        loadLedgers()
    }

    fun loadLedgers() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = ledgerRepository.getLedgers()) {
                is Result.Success -> {
                    ledgerManager.updateLedgerCache(result.data)
                    _uiState.value = _uiState.value.copy(ledgers = result.data, isLoading = false)
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun switchLedger(ledger: Ledger) {
        viewModelScope.launch {
            ledgerManager.setCurrentLedger(ledger.id, ledger.name)
            _uiState.value = _uiState.value.copy(currentLedgerId = ledger.id, switched = true)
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

    fun updateLedger(id: Long, name: String) {
        viewModelScope.launch {
            when (val result = ledgerRepository.updateLedger(id, name)) {
                is Result.Success -> {
                    loadLedgers()
                    if (_uiState.value.currentLedgerId == id) {
                        ledgerManager.setCurrentLedger(id, name)
                    }
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "重命名失败")
                is Result.Loading -> {}
            }
        }
    }

    fun deleteLedger(id: Long) {
        viewModelScope.launch {
            when (ledgerRepository.deleteLedger(id)) {
                is Result.Success -> {
                    loadLedgers()
                    if (_uiState.value.currentLedgerId == id) {
                        val remaining = _uiState.value.ledgers.filter { it.id != id }
                        remaining.firstOrNull()?.let { ledgerManager.setCurrentLedger(it.id, it.name) }
                    }
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败")
                is Result.Loading -> {}
            }
        }
    }

    fun loadMembers(ledgerId: Long) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(membersLoading = true)
            when (val result = ledgerRepository.getMembers(ledgerId)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(members = result.data, membersLoading = false)
                is Result.Error -> _uiState.value = _uiState.value.copy(membersLoading = false, error = "加载成员失败")
                is Result.Loading -> {}
            }
        }
    }

    fun addMember(ledgerId: Long, userId: Long) {
        viewModelScope.launch {
            when (ledgerRepository.addMember(ledgerId, userId, "member")) {
                is Result.Success -> loadMembers(ledgerId)
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "添加失败")
                is Result.Loading -> {}
            }
        }
    }

    fun removeMember(ledgerId: Long, userId: Long) {
        viewModelScope.launch {
            when (ledgerRepository.removeMember(ledgerId, userId)) {
                is Result.Success -> loadMembers(ledgerId)
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "移除失败")
                is Result.Loading -> {}
            }
        }
    }

    fun clearSwitched() { _uiState.value = _uiState.value.copy(switched = false) }
}
