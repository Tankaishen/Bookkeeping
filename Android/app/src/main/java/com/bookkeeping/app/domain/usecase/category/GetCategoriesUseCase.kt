package com.bookkeeping.app.domain.usecase.category

import com.bookkeeping.app.domain.model.Category
import com.bookkeeping.app.domain.model.Result
import com.bookkeeping.app.domain.repository.CategoryRepository
import javax.inject.Inject

class GetCategoriesUseCase @Inject constructor(private val categoryRepository: CategoryRepository) {
    suspend operator fun invoke(ledgerId: Long, type: String? = null): Result<List<Category>> = categoryRepository.getCategories(ledgerId, type)
}
