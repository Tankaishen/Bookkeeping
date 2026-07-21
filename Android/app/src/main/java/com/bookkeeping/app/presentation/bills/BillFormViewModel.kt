package com.bookkeeping.app.presentation.bills

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.*
import com.bookkeeping.app.domain.repository.BillRepository
import com.bookkeeping.app.domain.usecase.category.GetCategoriesUseCase
import com.bookkeeping.app.util.DateUtils
import com.bookkeeping.app.util.LedgerManager
import com.bookkeeping.app.util.TokenManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class BillFormUiState(
    val isEdit: Boolean = false,
    val type: String = "expense",
    val amount: String = "",
    val categoryId: Long? = null,
    val categoryName: String? = null,
    val date: String = DateUtils.today(),
    val note: String = "",
    val currency: String = "CNY",
    val fromAccount: String = "",
    val toAccount: String = "",
    val exchangeRate: String = "",
    val version: Int = 0,
    val categories: List<Category> = emptyList(),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val error: String? = null,
    val isSaved: Boolean = false,
    val conflictError: Boolean = false,
    val existingAttachments: List<BillAttachment> = emptyList(),
    val pendingFiles: List<File> = emptyList(),
    val removedAttachmentIds: List<Long> = emptyList()
)

@HiltViewModel
class BillFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val billRepository: BillRepository,
    private val getCategoriesUseCase: GetCategoriesUseCase,
    private val ledgerManager: LedgerManager,
    private val tokenManager: TokenManager
) : ViewModel() {

    private val billId: Long? = savedStateHandle.get<Long>("billId")?.takeIf { it > 0 }
    private fun ledgerId(): Long = ledgerManager.currentLedgerId.value ?: 0L
    private var loadedBill: Bill? = null

    val serverUrl: String get() = tokenManager.serverUrl

    private val _uiState = MutableStateFlow(BillFormUiState(isEdit = billId != null))
    val uiState: StateFlow<BillFormUiState> = _uiState.asStateFlow()

    init {
        loadCategories()
        if (billId != null) loadBill(billId)
    }

    private fun loadCategories() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = getCategoriesUseCase(ledgerId())) {
                is Result.Success -> _uiState.value = _uiState.value.copy(categories = result.data, isLoading = false)
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false)
                is Result.Loading -> {}
            }
        }
    }

    private fun loadBill(id: Long) {
        viewModelScope.launch {
            when (val result = billRepository.getBill(ledgerId(), id)) {
                is Result.Success -> {
                    val bill = result.data
                    loadedBill = bill
                    _uiState.value = _uiState.value.copy(
                        type = bill.type,
                        amount = bill.amount.toString(),
                        categoryId = bill.categoryId,
                        categoryName = bill.categoryName,
                        date = bill.date,
                        note = bill.note ?: "",
                        currency = bill.currency ?: "CNY",
                        version = bill.version,
                        fromAccount = bill.transfer?.fromAccount ?: "",
                        toAccount = bill.transfer?.toAccount ?: "",
                        exchangeRate = bill.transfer?.exchangeRate?.toString() ?: "",
                        existingAttachments = bill.attachments
                    )
                }
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "加载账单失败")
                is Result.Loading -> {}
            }
        }
    }

    fun onTypeChange(type: String) { _uiState.value = _uiState.value.copy(type = type, categoryId = null, categoryName = null) }
    fun onAmountChange(value: String) { _uiState.value = _uiState.value.copy(amount = value) }
    fun onCategorySelect(id: Long, name: String) { _uiState.value = _uiState.value.copy(categoryId = id, categoryName = name) }
    fun onDateChange(date: String) { _uiState.value = _uiState.value.copy(date = date) }
    fun onNoteChange(value: String) { _uiState.value = _uiState.value.copy(note = value) }
    fun onCurrencyChange(value: String) { _uiState.value = _uiState.value.copy(currency = value) }
    fun onFromAccountChange(value: String) { _uiState.value = _uiState.value.copy(fromAccount = value) }
    fun onToAccountChange(value: String) { _uiState.value = _uiState.value.copy(toAccount = value) }
    fun onExchangeRateChange(value: String) { _uiState.value = _uiState.value.copy(exchangeRate = value) }

    fun addPendingFile(file: File) {
        _uiState.value = _uiState.value.copy(pendingFiles = _uiState.value.pendingFiles + file)
    }

    fun removePendingFile(index: Int) {
        _uiState.value = _uiState.value.copy(pendingFiles = _uiState.value.pendingFiles.filterIndexed { i, _ -> i != index })
    }

    fun removeExistingAttachment(attachId: Long) {
        _uiState.value = _uiState.value.copy(removedAttachmentIds = _uiState.value.removedAttachmentIds + attachId)
    }

    fun save() {
        val state = _uiState.value
        val amount = state.amount.toDoubleOrNull()
        if (amount == null || amount <= 0) {
            _uiState.value = state.copy(error = "请输入有效金额")
            return
        }

        val bill = Bill(
            id = billId ?: 0,
            ledgerId = ledgerId(),
            type = state.type,
            amount = amount,
            currency = state.currency,
            categoryId = state.categoryId,
            categoryName = state.categoryName,
            date = state.date,
            note = state.note.ifBlank { null },
            version = state.version,
            source = "manual",
            createdAt = null,
            attachments = loadedBill?.attachments ?: emptyList(),
            transfer = if (state.type == "transfer") TransferInfo(
                fromAccount = state.fromAccount.ifBlank { null },
                toAccount = state.toAccount.ifBlank { null },
                exchangeRate = state.exchangeRate.toDoubleOrNull()
            ) else null
        )

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isSaving = true, error = null)
            val result = if (state.isEdit) {
                billRepository.updateBill(ledgerId(), billId!!, bill)
            } else {
                billRepository.createBill(ledgerId(), bill)
            }
            when (result) {
                is Result.Success -> {
                    val savedBill = result.data
                    // Upload new attachments
                    state.pendingFiles.forEach { file ->
                        billRepository.uploadAttachment(ledgerId(), savedBill.id, file)
                    }
                    // Delete removed attachments
                    state.removedAttachmentIds.forEach { attachId ->
                        billRepository.deleteAttachment(ledgerId(), savedBill.id, attachId)
                    }
                    _uiState.value = _uiState.value.copy(isSaving = false, isSaved = true)
                }
                is Result.Error -> {
                    val err = result.error
                    _uiState.value = _uiState.value.copy(
                        isSaving = false,
                        conflictError = err is AppError.ConflictError,
                        error = when (err) {
                            is AppError.ConflictError -> "该账单已被其他人修改，请刷新后重试"
                            is AppError.ApiError -> err.message
                            is AppError.NetworkError -> err.message
                            else -> "保存失败"
                        }
                    )
                    if (err is AppError.ConflictError) loadBill(billId!!)
                }
                is Result.Loading -> {}
            }
        }
    }

    fun clearError() { _uiState.value = _uiState.value.copy(error = null, conflictError = false) }
}
