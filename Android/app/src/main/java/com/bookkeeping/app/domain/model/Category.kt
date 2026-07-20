package com.bookkeeping.app.domain.model

data class Category(
    val id: Long, val name: String, val type: String, val parentId: Long?,
    val icon: String?, val sortOrder: Int?, val children: List<Category> = emptyList()
)
