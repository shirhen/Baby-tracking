package com.shirhen.babytracker.ui

import com.shirhen.babytracker.data.EventType
import com.shirhen.babytracker.data.FeedKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.TimeZone

class QuickParserTest {
    companion object {
        private val zone = ZoneId.of("Asia/Jerusalem")
        private val now = LocalDateTime.of(2026, 12, 18, 21, 18).atZone(zone).toInstant().toEpochMilli()

        @BeforeClass @JvmStatic
        fun tz() = TimeZone.setDefault(TimeZone.getTimeZone(zone))
    }

    private fun at(d: Int, h: Int, m: Int) = LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test fun dateThenActionsWithTimesAfter() {
        val b = QuickParser.parseAll("17.12 הנקה 10:00 חיתול רטוב 13:00 הנקה 14:00", now)
        assertEquals(emptyList<String>(), b.unknown)
        assertEquals(3, b.events.size)
        assertEquals(EventType.FEED, b.events[0].type); assertEquals(at(17, 10, 0), b.events[0].time)
        assertEquals(EventType.DIAPER, b.events[1].type); assertEquals(at(17, 13, 0), b.events[1].time)
        assertTrue(b.events[1].wet)
        assertEquals(at(17, 14, 0), b.events[2].time)
    }

    @Test fun timesFirstNoDate() {
        val b = QuickParser.parseAll("10:00 הנקה 13:00 רטוב", now)
        assertEquals(listOf(at(18, 10, 0), at(18, 13, 0)), b.events.map { it.time })
    }

    @Test fun yesterdayWord() {
        val b = QuickParser.parseAll("אתמול 22:00 תמל 90 23:30 קקי", now)
        assertEquals(2, b.events.size)
        assertEquals(at(17, 22, 0), b.events[0].time)
        assertEquals(90, b.events[0].formulaMl)
        assertEquals(FeedKind.FORMULA, b.events[0].feedKind)
        assertTrue(b.events[1].dirty)
    }

    @Test fun linesWithDates() {
        val b = QuickParser.parseAll("17.12\n10:00 הנקה 20\n18.12 09:00 רטוב", now)
        assertEquals(listOf(at(17, 10, 0), at(18, 9, 0)), b.events.map { it.time })
        assertEquals(20, b.events[0].breastTotalMin)
    }

    @Test fun singleEntriesStillWork() {
        assertNotNull(QuickParser.parse("תמל 90", now))
        assertEquals(at(18, 14, 30), QuickParser.parse("14:30 מקלחת", now)!!.time)
        val side = QuickParser.parse("ימין 10 שמאל 5 14:30", now)!!
        assertEquals(10, side.rightMin); assertEquals(5, side.leftMin); assertEquals(at(18, 14, 30), side.time)
        // A time later than now, without a date, means yesterday.
        assertEquals(at(17, 23, 0), QuickParser.parse("23:00 רטוב", now)!!.time)
    }

    @Test fun missingTimeIsReported() {
        val b = QuickParser.parseAll("הנקה 10:00 רטוב", now)
        assertEquals(1, b.events.size)
        assertEquals(1, b.unknown.size)
    }
}
