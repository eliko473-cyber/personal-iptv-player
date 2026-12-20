package com.personaliptv.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class XmltvParserTest {
    @Test
    fun normalizesPlaylistIdsToXmltvIds() {
        assertEquals(
            "5live.il",
            XmltvParser.normalizeChannelId("5Live.il@SD"),
        )
        assertEquals(
            XmltvParser.normalizeChannelId("5LIVEHD.il"),
            XmltvParser.normalizeChannelId("5Live.il@SD"),
        )
    }

    @Test
    fun selectsCurrentAndNextProgramsForMatchingChannel() {
        val now = utcMillis(2026, Calendar.DECEMBER, 20, 19, 30)
        val current = XmltvProgram("Current show", now - 30 * 60_000, now + 30 * 60_000)
        val next = XmltvProgram("Next show", now + 30 * 60_000, now + 90 * 60_000)

        val guide = XmltvParser.findGuide(
            schedule = mapOf("5live.il" to listOf(current, next)),
            channelId = "5Live.il@SD",
            nowMillis = now,
        )

        assertEquals(current, guide.current)
        assertEquals(next, guide.next)
    }

    @Test
    fun parsesXmltvTimestampOffsets() {
        assertEquals(
            utcMillis(2026, Calendar.DECEMBER, 20, 19, 0),
            XmltvParser.parseTimestamp("20261220210000 +0200"),
        )
        assertNull(XmltvParser.parseTimestamp("not-a-timestamp"))
    }

    private fun utcMillis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(year, month, day, hour, minute, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
}
