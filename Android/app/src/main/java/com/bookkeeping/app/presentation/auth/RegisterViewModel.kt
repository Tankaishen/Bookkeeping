package com.bookkeeping.app.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.AppError
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.usecase.auth.RegisterUseCase
import com.bookkeeping.app.domain.usecase.ledger.GetLedgersUseCase
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class RegisterUiState(
    val username: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

@HiltViewModel
class RegisterViewModel @Inject constructor(
    private val registerUseCase: RegisterUseCase,
    private val getLedgersUseCase: GetLedgersUseCase,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(RegisterUiState())
    val uiState: StateFlow<RegisterUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) { _uiState.value = _uiState.value.copy(username = value, error = null) }
    fun onEmailChange(value: String) { _uiState.value = _uiState.value.copy(email = value, error = null) }
    fun onPasswordChange(value: String) { _uiState.value = _uiState.value.copy(password = value, error = null) }
    fun onConfirmPasswordChange(value: String) { _uiState.value = _uiState.value.copy(confirmPassword = value, error = null) }

    fun register() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            when (val result = registerUseCase(state.username, state.email, state.password, state.confirmPassword)) {
                is Result.Success -> {
                    val ledgersReady = initLedger()
                    _uiState.value = _uiState.value.copy(isLoading = false, isSuccess = ledgersReady)
                    if (!ledgersReady) {
                        _uiState.value = _uiState.value.copy(error = "获取账本失败，请重试")
                    }
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    error = when (val e = result.error) {
                        is AppError.ApiError -> e.message
                        is AppError.NetworkError -> e.message
                        else -> "注册失败"
                    }
                )
                is Result.Loading -> {}
            }
        }
    }

    private suspend fun initLedger(): Boolean {
        return when (val result = getLedgersUseCase()) {
            is Result.Success -> {
                val ledgers = result.data
                ledgerManager.updateLedgerCache(ledgers)
                val remembered = ledgerManager.currentLedgerId.value
                val target = ledgers.find { it.id == remembered } ?: ledgers.firstOrNull()
                if (target != null) {
                    ledgerManager.setCurrentLedger(target.id, target.name)
                    true
                } else false
            }
            else -> false
        }
    }
}
