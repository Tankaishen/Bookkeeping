package com.bookkeeping.app.presentation.categories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.CategoryRepository
import com.bookkeeping.app.util.LedgerManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class CategoryUiState(
    val categories: List<Category> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val selectedType: String = "expense",
    val expandedIds: Set<Long> = emptySet()
)

@HiltViewModel
class CategoryViewModel @Inject constructor(
    private val categoryRepository: CategoryRepository,
    private val ledgerManager: LedgerManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(CategoryUiState())
    val uiState: StateFlow<CategoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            ledgerManager.currentLedgerId.collect { ledgerId ->
                if (ledgerId != null) {
                    loadCategories()
                }
            }
        }
    }

    fun loadCategories() {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true)
            when (val result = categoryRepository.getCategories(ledgerId, _uiState.value.selectedType)) {
                is Result.Success -> _uiState.value = _uiState.value.copy(categories = result.data, isLoading = false)
                is Result.Error -> _uiState.value = _uiState.value.copy(isLoading = false, error = "加载失败")
                is Result.Loading -> {}
            }
        }
    }

    fun setType(type: String) {
        _uiState.value = _uiState.value.copy(selectedType = type)
        loadCategories()
    }

    fun toggleExpand(id: Long) {
        val current = _uiState.value.expandedIds
        _uiState.value = _uiState.value.copy(
            expandedIds = if (current.contains(id)) current - id else current + id
        )
    }

    fun deleteCategory(id: Long) {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            when (categoryRepository.deleteCategory(ledgerId, id)) {
                is Result.Success -> loadCategories()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "删除失败，可能存在子分类或关联账单")
                is Result.Loading -> {}
            }
        }
    }

    fun createCategory(name: String, icon: String?, parentId: Long?, sortOrder: Int?) {
        val ledgerId = ledgerManager.currentLedgerId.value ?: return
        viewModelScope.launch {
            when (categoryRepository.createCategory(ledgerId, name, _uiState.value.selectedType, parentId, icon, sortOrder)) {
                is Result.Success -> loadCategories()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "创建失败")
                is Result.Loading -> {}
            }
        }
    }

    fun batchCreate(items: List<Pair<String, Long?>>) {
        viewModelScope.launch {
            val ledgerId = ledgerManager.currentLedgerId.value ?: return@launch
            val triples = items.map { (name, parentId) -> Triple(name, _uiState.value.selectedType, parentId) }
            when (categoryRepository.batchCreate(ledgerId, triples)) {
                is Result.Success -> loadCategories()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "批量创建失败")
                is Result.Loading -> {}
            }
        }
    }

    fun updateCategory(id: Long, name: String, icon: String?, sortOrder: Int?) {
        viewModelScope.launch {
            val ledgerId = ledgerManager.currentLedgerId.value ?: return@launch
            when (categoryRepository.updateCategory(ledgerId, id, name, icon, sortOrder)) {
                is Result.Success -> loadCategories()
                is Result.Error -> _uiState.value = _uiState.value.copy(error = "更新失败")
                is Result.Loading -> {}
            }
        }
    }
}
