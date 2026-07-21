package com.bookkeeping.app.presentation.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.usecase.auth.LoginUseCase
import com.bookkeeping.app.domain.usecase.ledger.GetLedgersUseCase
import com.bookkeeping.app.util.LedgerManager
import com.bookkeeping.app.util.TokenManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class LoginUiState(
    val username: String = "",
    val password: String = "",
    val isLoading: Boolean = false,
    val error: String? = null,
    val isSuccess: Boolean = false
)

@HiltViewModel
class LoginViewModel @Inject constructor(
    private val loginUseCase: LoginUseCase,
    private val getLedgersUseCase: GetLedgersUseCase,
    private val ledgerManager: LedgerManager,
    private val tokenManager: TokenManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LoginUiState())
    val uiState: StateFlow<LoginUiState> = _uiState.asStateFlow()

    fun onUsernameChange(value: String) {
        _uiState.value = _uiState.value.copy(username = value, error = null)
    }

    fun onPasswordChange(value: String) {
        _uiState.value = _uiState.value.copy(password = value, error = null)
    }

    fun login() {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.value = state.copy(isLoading = true, error = null)
            when (val result = loginUseCase(state.username, state.password)) {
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
                        is com.bookkeeping.app.domain.model.AppError.ApiError -> e.message
                        is com.bookkeeping.app.domain.model.AppError.NetworkError -> e.message
                        else -> "登录失败"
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

    fun openOAuth(provider: String, context: android.content.Context) {
        val serverUrl = tokenManager.serverUrl
        val url = "$serverUrl/api/v1/auth/oauth/$provider"
        val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url))
        context.startActivity(intent)
    }
}
