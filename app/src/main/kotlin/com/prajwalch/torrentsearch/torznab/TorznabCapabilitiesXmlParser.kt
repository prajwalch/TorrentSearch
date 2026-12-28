package com.prajwalch.torrentsearch.torznab

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.provider.SearchProviderCategories

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/**
 * Contains the capabilities of the search provider/indexer.
 */
data class TorznabCapabilities(val supportedCategories: Set<Category>)

/**
 * Torznab capabilities XML parser.
 *
 * See [API spec](https://torznab.github.io/spec-1.3-draft/torznab/Specification-v1.3.html#capabilities).
 */
class TorznabCapabilitiesXmlParser {
    private companion object {
        private const val CATEGORY = "caps > categories > category"
        private const val SUB_CATEGORY = "subcat"
    }

    private val categories = SearchProviderCategories(TorznabCategoryMappings)

    suspend fun parse(xml: String): TorznabCapabilities = withContext(Dispatchers.Default) {
        val supportedCategories = Jsoup.parse(xml, Parser.xmlParser())
            .select(CATEGORY)
            .map(::parseCategory)
            .reduce { acc, categories -> acc union categories }

        TorznabCapabilities(supportedCategories = supportedCategories)
    }

    private fun parseCategory(category: Element): Set<Category> {
        val parentCategoryId = category.attr("id")
        if (parentCategoryId.toInt() >= TorznabConstants.CUSTOM_CATEGORY_RANGE_START) {
            return emptySet()
        }

        val parentCategory = categories.mapIdToCategory(parentCategoryId)
        if (category.childrenSize() == 0) return setOfNotNull(parentCategory)

        val childCategories = category.select(SUB_CATEGORY)
            .mapNotNull {
                it.attr("id")
                    .takeIf { id -> id.toInt() < TorznabConstants.CUSTOM_CATEGORY_RANGE_START }
                    ?.let(categories::mapIdToCategory)
            }
            .toSet()

        return setOfNotNull(parentCategory) + childCategories
    }
}