package com.prajwalch.torrentsearch.provider

import com.prajwalch.torrentsearch.domain.model.Category

data class SearchProviderCategories(
    private val mappings: List<CategoryMapping>,
) : Iterable<Category> {
    fun mapCategoryToFirstId(category: Category): String? {
        return mappings.find { it.category == category }?.id
    }

    fun mapCategoryToAllIds(category: Category): List<String> {
        return mappings.filter { it.category == category }.map { it.id }
    }

    fun mapIdToCategory(id: String): Category? {
        return mappings.find { it.id.equals(id, ignoreCase = true) }?.category
    }

    operator fun contains(category: Category): Boolean {
        return mappings.any { it.category == category }
    }

    override fun iterator(): Iterator<Category> = iterator {
        yieldAll(mappings.asSequence().map { it.category }.distinct())
    }
}