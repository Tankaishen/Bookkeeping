package com.bookkeeping.app.data.remote.dto

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class CategoryDto(val id: Long, val name: String, val type: String, val parent_id: Long?, val icon: String?, val sort_order: Int?, val children: List<CategoryDto>?)

@JsonClass(generateAdapter = true)
data class CreateCategoryRequest(val name: String, val type: String, val parent_id: Long?, val icon: String?, val sort_order: Int?)

@JsonClass(generateAdapter = true)
data class UpdateCategoryRequest(val name: String?, val icon: String?, val sort_order: Int?)

@JsonClass(generateAdapter = true)
data class BatchCreateCategoryRequest(val categories: List<CreateCategoryRequest>)
