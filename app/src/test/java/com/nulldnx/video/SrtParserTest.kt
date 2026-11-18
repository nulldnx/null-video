package com.nulldnx.video

import com.nulldnx.video.util.SrtParser
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.StandardCharsets

class SrtParserTest {

    @Test
    fun testParseStandardSrt() {
        val srtContent = """
            1
            00:00:01,000 --> 00:00:04,500
            Hola mundo, este es un subtítulo.

            2
            00:00:05,000 --> 00:00:08,200
            Segunda línea con <i>cursiva</i> y <b>negrita</b>.
        """.trimIndent()

        val stream = ByteArrayInputStream(srtContent.toByteArray(StandardCharsets.UTF_8))
        val result = SrtParser.parse(stream)

        assertEquals(2, result.size)

        assertEquals(1000L, result[0].startTimeMs)
        assertEquals(4500L, result[0].endTimeMs)
        assertEquals("Hola mundo, este es un subtítulo.", result[0].text)

        assertEquals(5000L, result[1].startTimeMs)
        assertEquals(8200L, result[1].endTimeMs)
        assertEquals("Segunda línea con cursiva y negrita.", result[1].text)
    }

    @Test
    fun testParseMultiLineCue() {
        val srtContent = """
            1
            00:01:00,000 --> 00:01:05,000
            Primera línea
            Segunda línea de diálogo
        """.trimIndent()

        val stream = ByteArrayInputStream(srtContent.toByteArray(StandardCharsets.UTF_8))
        val result = SrtParser.parse(stream)

        assertEquals(1, result.size)
        assertEquals(60000L, result[0].startTimeMs)
        assertEquals(65000L, result[0].endTimeMs)
        assertEquals("Primera línea\nSegunda línea de diálogo", result[0].text)
    }

    @Test
    fun testParseWebVtt() {
        val vttContent = """
            WEBVTT

            00:01.000 --> 00:04.000 align:start
            Texto WebVTT simple
        """.trimIndent()

        val stream = ByteArrayInputStream(vttContent.toByteArray(StandardCharsets.UTF_8))
        val result = SrtParser.parse(stream)

        assertEquals(1, result.size)
        assertEquals(1000L, result[0].startTimeMs)
        assertEquals(4000L, result[0].endTimeMs)
        assertEquals("Texto WebVTT simple", result[0].text)
    }
}
