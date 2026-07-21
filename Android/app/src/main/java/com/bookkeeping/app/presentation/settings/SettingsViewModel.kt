package com.bookkeeping.app.presentation.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.model.User
import com.bookkeeping.app.domain.repository.AuthRepository
import com.bookkeeping.app.util.TokenManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val user: User? = null,
    val serverUrl: String = "",
    val isLoading: Boolean = false,
    val message: String? = null,
    val isLoggedOut: Boolean = false
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val tokenManager: TokenManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState(serverUrl = tokenManager.serverUrl))
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init { loadUser() }

    private fun loadUser() {
        viewModelScope.launch {
            when (val result = authRepository.getCurrentUser()) {
                is Result.Success -> _uiState.value = _uiState.value.copy(user = result.data)
                is Result.Error -> {}
                is Result.Loading -> {}
            }
        }
    }

    fun changePassword(oldPassword: String, newPassword: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = authRepository.changePassword(oldPassword, newPassword)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(isLoading = false, message = "密码修改成功")
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, message = "密码修改失败")
                is Result.Loading -> {}
            }
        }
    }

    fun updateEmail(email: String) {
        viewModelScope.launch {
            when (authRepository.updateProfile(email, null)) {
                is Result.Success -> {
                    _uiState.value = _uiState.value.copy(message = "邮箱已更新")
                    loadUser()
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(message = "更新失败")
                is Result.Loading -> {}
            }
        }
    }

    fun updateServerUrl(url: String) {
        tokenManager.serverUrl = url
        _uiState.value = _uiState.value.copy(serverUrl = url, message = "服务器地址已更新，重启应用生效")
    }

    fun logout() {
        authRepository.logout()
        _uiState.value = _uiState.value.copy(isLoggedOut = true)
    }

    fun clearMessage() { _uiState.value = _uiState.value.copy(message = null) }
}
