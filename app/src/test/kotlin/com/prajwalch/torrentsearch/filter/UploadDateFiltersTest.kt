package com.prajwalch.torrentsearch.filter

import com.prajwalch.torrentsearch.domain.model.MagnetUri
import com.prajwalch.torrentsearch.domain.model.Torrent

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Test

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import java.util.TimeZone

class UploadDateFiltersTest {
    private val defaultLocale = Locale.getDefault()
    private val defaultTimeZone = TimeZone.getDefault()

    @Before
    fun setUp() {
        // Weeks start on Sunday.
        Locale.setDefault(Locale.US)
        TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
    }

    @After
    fun tearDown() {
        Locale.setDefault(defaultLocale)
        TimeZone.setDefault(defaultTimeZone)
    }

    @Test
    fun `yesterday is the previous day`() {
        val filter = TorrentFilters.uploadedYesterday(LocalDate.of(2026, 5, 15))

        assertEquals(listOf("2026-05-14"), filter.keep("2026-05-13", "2026-05-14", "2026-05-15"))
    }

    @Test
    fun `yesterday crosses month and year boundaries`() {
        val firstOfMonth = TorrentFilters.uploadedYesterday(LocalDate.of(2026, 5, 1))
        val firstOfYear = TorrentFilters.uploadedYesterday(LocalDate.of(2026, 1, 1))

        assertEquals(listOf("2026-04-30"), firstOfMonth.keep("2026-04-30", "2026-05-01"))
        assertEquals(listOf("2025-12-31"), firstOfYear.keep("2025-12-31", "2026-01-01"))
    }

    @Test
    fun `last week is the previous Sunday to Saturday`() {
        // A Friday.
        val filter = TorrentFilters.uploadedLastWeek(LocalDate.of(2026, 5, 15))

        assertEquals(
            listOf("2026-05-03", "2026-05-09"),
            filter.keep("2026-05-02", "2026-05-03", "2026-05-09", "2026-05-10"),
        )
    }

    @Test
    fun `last week crosses month boundaries`() {
        // A Tuesday.
        val filter = TorrentFilters.uploadedLastWeek(LocalDate.of(2026, 5, 5))

        assertEquals(
            listOf("2026-04-26", "2026-04-30", "2026-05-02"),
            filter.keep("2026-04-25", "2026-04-26", "2026-04-30", "2026-05-02", "2026-05-03"),
        )
    }

    @Test
    fun `last month crosses year boundaries`() {
        val filter = TorrentFilters.uploadedLastMonth(LocalDate.of(2026, 1, 10))

        assertEquals(
            listOf("2025-12-01", "2025-12-31"),
            filter.keep("2025-11-30", "2025-12-01", "2025-12-31", "2026-01-01"),
        )
    }

    @Test
    fun `custom range keeps every day between two dates in different months`() {
        val filter = uploadedBetween("2026-04-25", "2026-05-05")

        assertEquals(
            listOf("2026-04-25", "2026-04-30", "2026-05-01", "2026-05-05"),
            filter.keep("2026-04-24", "2026-04-25", "2026-04-30", "2026-05-01", "2026-05-05", "2026-05-06"),
        )
    }

    @Test
    fun `custom range uses the picked dates in every time zone`() {
        for (zone in listOf("America/New_York", "UTC", "Asia/Tokyo")) {
            TimeZone.setDefault(TimeZone.getTimeZone(zone))
            val filter = uploadedBetween("2026-05-10", "2026-05-12")

            assertEquals(
                zone,
                listOf("2026-05-10", "2026-05-12"),
                filter.keep("2026-05-09", "2026-05-10", "2026-05-12", "2026-05-13"),
            )
        }
    }

    @Test
    fun `torrents without an upload date are left out`() {
        val today = LocalDate.of(2026, 5, 15)
        val torrent = torrent("unknown", uploadDate = null)

        assertFalse(TorrentFilters.uploadedYesterday(today)(torrent))
        assertFalse(TorrentFilters.uploadedLastWeek(today)(torrent))
        assertFalse(TorrentFilters.uploadedLastMonth(today)(torrent))
        assertFalse(uploadedBetween("2026-05-10", "2026-05-12")(torrent))
    }

    /** The date picker returns the selected dates as midnight in UTC. */
    private fun uploadedBetween(start: String, end: String) = TorrentFilters.uploadedBetween(
        startDateMillis = LocalDate.parse(start).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
        endDateMillis = LocalDate.parse(end).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
    )

    /** Returns the dates that the filter keeps, each tried at noon local time. */
    private fun TorrentFilterPredicate.keep(vararg dates: String): List<String> =
        dates.filter { this(torrent(it, LocalDate.parse(it))) }

    private fun torrent(name: String, uploadDate: LocalDate?) = Torrent(
        id = name,
        name = name,
        providerName = "Test",
        uploadDate = uploadDate?.atTime(12, 0)?.atZone(ZoneId.systemDefault())?.toInstant(),
        magnetUri = MagnetUri.Available("magnet:?xt=urn:btih:test"),
    )
}
