package com.nulldnx.video

import com.nulldnx.video.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class TimeUtilsTest {

    @Test
    fun testFormatMillisSeconds() {
        assertEquals("0:00", TimeUtils.formatMillis(0))
        assertEquals("0:08", TimeUtils.formatMillis(8_000))
        assertEquals("0:29", TimeUtils.formatMillis(29_000))
        assertEquals("0:59", TimeUtils.formatMillis(59_000))
    }

    @Test
    fun testFormatMillisMinutes() {
        assertEquals("1:00", TimeUtils.formatMillis(60_000))
        assertEquals("1:23", TimeUtils.formatMillis(83_000))
        assertEquals("12:34", TimeUtils.formatMillis(754_000))
        assertEquals("59:59", TimeUtils.formatMillis(3_599_000))
    }

    @Test
    fun testFormatMillisHours() {
        assertEquals("1:00:00", TimeUtils.formatMillis(3_600_000))
        assertEquals("1:01:01", TimeUtils.formatMillis(3_661_000))
        assertEquals("2:15:30", TimeUtils.formatMillis(8_130_000))
    }

    @Test
    fun testParseTimestampSrt() {
        val parsed = TimeUtils.parseTimestamp("00:01:23,456")
        assertEquals(83456L, parsed)

        val parsedZero = TimeUtils.parseTimestamp("00:00:00,000")
        assertEquals(0L, parsedZero)

        val parsedHour = TimeUtils.parseTimestamp("01:30:15,500")
        assertEquals((3600 + 1800 + 15) * 1000L + 500L, parsedHour)
    }

    @Test
    fun testParseTimestampVtt() {
        val parsed = TimeUtils.parseTimestamp("01:23.456")
        assertEquals(83456L, parsed)

        val parsedFull = TimeUtils.parseTimestamp("00:01:23.456")
        assertEquals(83456L, parsedFull)
    }
}
