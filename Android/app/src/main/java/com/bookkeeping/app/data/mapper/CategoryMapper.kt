package com.bookkeeping.app.data.mapper

import com.bookkeeping.app.data.local.entity.CategoryEntity
import com.bookkeeping.app.data.remote.dto.CategoryDto
import com.bookkeeping.app.domain.model.Category

fun CategoryDto.toEntity(ledgerId: Long): CategoryEntity = CategoryEntity(
    id = id, ledgerId = ledgerId, name = name, type = type,
    parentId = parent_id, icon = icon, sortOrder = sort_order
)

fun CategoryEntity.toDomain(children: List<Category> = emptyList()): Category = Category(
    id = id, name = name, type = type, parentId = parentId,
    icon = icon, sortOrder = sortOrder, children = children
)

fun CategoryDto.toDomain(): Category = Category(
    id = id, name = name, type = type, parentId = parent_id,
    icon = icon, sortOrder = sort_order,
    children = children?.map { it.toDomain() } ?: emptyList()
)

fun List<CategoryEntity>.toTree(): List<Category> {
    val entityMap = associateBy { it.id }
    val roots = filter { it.parentId == null || !entityMap.containsKey(it.parentId) }
    fun buildChildren(parentId: Long): List<Category> =
        filter { it.parentId == parentId }.map { it.toDomain(children = buildChildren(it.id)) }
    return roots.map { it.toDomain(children = buildChildren(it.id)) }
}
