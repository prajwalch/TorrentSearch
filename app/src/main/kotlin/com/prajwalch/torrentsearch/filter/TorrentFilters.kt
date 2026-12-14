package com.prajwalch.torrentsearch.filter

import com.prajwalch.torrentsearch.domain.model.Category
import com.prajwalch.torrentsearch.filter.TorrentFilters.episodeNotationRegex
import com.prajwalch.torrentsearch.filter.TorrentFilters.normalizeForMatching

import java.text.Normalizer
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale

object TorrentFilters {
    private val WHITESPACE = Regex("\\s+")
    private val DIACRITICS = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val APOSTROPHES = Regex("['’]")
    private val WORD_SEPARATORS = Regex("[._-]")
    private val SEASON_EPISODE_WORD = Regex("s([0-9]+)e([0-9]+)")
    private val SEASON_X_EPISODE_WORD = Regex("([0-9]+)x([0-9]+)")

    fun isSfw(): TorrentFilterPredicate = { torrent -> !torrent.isNSFW }

    fun isAlive(): TorrentFilterPredicate = { torrent -> !torrent.isDead }

    fun notExcludedProvider(excludedProviders: Set<String>): TorrentFilterPredicate =
        { torrent -> torrent.providerName !in excludedProviders }

    fun notViewed(viewedTorrentIds: Set<String>): TorrentFilterPredicate =
        { torrent -> torrent.id !in viewedTorrentIds }

    fun uploadedToday(): TorrentFilterPredicate {
        val todayDate = LocalDate.now()

        return { it.uploadDate?.toLocalDate() == todayDate }
    }

    fun uploadedYesterday(): TorrentFilterPredicate {
        val todayDate = LocalDate.now()

        return blk@{
            if (it.uploadDate == null) return@blk false

            val uploadDate = it.uploadDate.toLocalDate()
            (uploadDate.year == todayDate.year) &&
                    (uploadDate.month == todayDate.month) &&
                    (uploadDate.dayOfMonth == (todayDate.dayOfMonth - 2))
        }
    }

    fun uploadedLastWeek(): TorrentFilterPredicate {
        val todayDate = LocalDate.now()
        val weekField = WeekFields.of(Locale.getDefault()).dayOfWeek()
        val lastWeekSaturday = todayDate.dayOfMonth - todayDate.get(weekField)
        val lastWeekSunday = lastWeekSaturday - 6

        return blk@{
            if (it.uploadDate == null) return@blk true

            val uploadDate = it.uploadDate.toLocalDate()
            (uploadDate.year == todayDate.year) &&
                    (uploadDate.month == todayDate.month) &&
                    (uploadDate.dayOfMonth in lastWeekSunday..lastWeekSaturday)
        }
    }

    fun uploadedLastMonth(): TorrentFilterPredicate {
        val todayDate = LocalDate.now()

        return blk@{
            if (it.uploadDate == null) return@blk false

            val uploadDate = it.uploadDate.toLocalDate()
            (uploadDate.year == todayDate.year) && (uploadDate.month == (todayDate.month - 1))
        }
    }

    fun uploadedLastYear(): TorrentFilterPredicate {
        val todayDate = LocalDate.now()

        return { it.uploadDate?.toLocalDate()?.year == (todayDate.year - 1) }
    }

    fun uploadedBetween(startDateMillis: Long, endDateMillis: Long): TorrentFilterPredicate {
        val startDate = LocalDate.ofInstant(
            Instant.ofEpochMilli(startDateMillis),
            ZoneId.systemDefault()
        )
        val endDate = LocalDate.ofInstant(
            Instant.ofEpochMilli(endDateMillis),
            ZoneId.systemDefault()
        )

        return blk@{
            if (it.uploadDate == null) return@blk false

            val uploadDate = it.uploadDate.toLocalDate()
            (uploadDate.year in startDate.year..endDate.year) &&
                    (uploadDate.month in startDate.month..endDate.month) &&
                    (uploadDate.dayOfMonth in startDate.dayOfMonth..endDate.dayOfMonth)
        }
    }

    private fun Instant.toLocalDate(): LocalDate = atZone(ZoneId.systemDefault()).toLocalDate()

    fun matchesCategory(category: Category): TorrentFilterPredicate =
        { torrent -> category == torrent.category }

    fun matchesQuery(query: String): TorrentFilterPredicate {
        val words = query.split(' ', ignoreCase = true).filter { it.isNotBlank() }

        return { torrent ->
            words.any { word -> torrent.name.contains(word, ignoreCase = true) }
        }
    }

    /**
     * Keeps torrents whose name contains every word of the given query.
     *
     * The query is split on whitespace first, then each word and the name
     * are normalized the same way (see [normalizeForMatching]). Because of
     * that order, a word like `F.B.I` must appear as the phrase `f b i`.
     * A query without any usable word keeps every torrent.
     *
     * An episode word such as `S02E01` or `2x01` also matches other
     * notations of the same episode (see [episodeNotationRegex]).
     */
    fun matchesAllWords(query: String): TorrentFilterPredicate {
        val wordMatchers = query
            .split(WHITESPACE)
            .map(::normalizeForMatching)
            .filter { it.isNotEmpty() }
            .map(::wordMatcher)

        return { torrent ->
            val name = normalizeForMatching(torrent.name)
            wordMatchers.all { matcher -> matcher(name) }
        }
    }

    /**
     * Returns a check that a normalized name contains the given normalized
     * word or, for an episode word, an equivalent episode notation.
     */
    private fun wordMatcher(word: String): (String) -> Boolean {
        val episodeNotation = episodeNotationRegex(word)
            ?: return { name -> name.contains(word) }

        return { name -> name.contains(word) || episodeNotation.containsMatchIn(name) }
    }

    /**
     * If the given normalized word is an episode word (`s02e01`, `2x01`),
     * returns a regex that finds the same season and episode in a normalized
     * name written as `s2e1`, `s02 e01`, `2x01` or `s2 01`, with any zero
     * padding. Otherwise, returns `null`.
     *
     * Numbers are compared as digit strings without leading zeros, so very
     * long numbers cannot overflow. The match must not start right after a
     * letter or digit, nor end right before a digit, so `s02e01` does not
     * find `s12e01` or `s02e10`.
     */
    private fun episodeNotationRegex(word: String): Regex? {
        val match = SEASON_EPISODE_WORD.matchEntire(word)
            ?: SEASON_X_EPISODE_WORD.matchEntire(word)
            ?: return null

        val (season, episode) = match.destructured
        val seasonPattern = zeroPaddedPattern(season)
        val episodePattern = zeroPaddedPattern(episode)

        return Regex(
            "(?<![\\p{L}\\p{N}])" +
                    "(?:s$seasonPattern(?: ?e| )|${seasonPattern}x)" +
                    "$episodePattern(?!\\p{N})"
        )
    }

    /** Matches the given ASCII digits as the same number with any zero padding. */
    private fun zeroPaddedPattern(digits: String): String =
        "0*" + digits.trimStart('0').ifEmpty { "0" }

    /**
     * Lowercases the given text, strips accents and apostrophes, treats
     * `.`, `_` and `-` as spaces, and collapses runs of whitespace.
     */
    private fun normalizeForMatching(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(DIACRITICS, "")
            .replace(APOSTROPHES, "")
            .replace(WORD_SEPARATORS, " ")
            .replace(WHITESPACE, " ")
            .trim()
}