package com.prajwalch.torrentsearch.util

import com.prajwalch.torrentsearch.domain.model.Category

data class CategoryMapping(
    val id: String,
    val category: Category,
    val defaultSearchParam: Boolean = false,
)

class CategoryMapper(private val mappings: List<CategoryMapping>) {
    fun mapCategoryToSearchParam(category: Category): String? {
        return mappings.find { it.defaultSearchParam && it.category == category }?.id
    }

    fun mapIdToCategory(id: String): Category? {
        return mappings.find { it.id.equals(id, ignoreCase = true) }?.category
    }
}