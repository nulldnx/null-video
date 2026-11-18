package com.nulldnx.video.util

import com.nulldnx.video.model.SubtitleItem
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.StandardCharsets
import java.util.regex.Pattern

object SrtParser {

    private val TIME_ARROW_PATTERN = Pattern.compile("(.+?)\\s*-->\\s*(.+)")
    private val HTML_TAG_PATTERN = Pattern.compile("<[^>]+>")

    fun parse(inputStream: InputStream): List<SubtitleItem> {
        val reader = BufferedReader(InputStreamReader(inputStream, StandardCharsets.UTF_8))
        val subtitles = mutableListOf<SubtitleItem>()

        var line: String?
        var startTimeMs = -1L
        var endTimeMs = -1L
        val textBuilder = StringBuilder()

        while (reader.readLine().also { line = it } != null) {
            val trimmed = line!!.trim()

            if (trimmed.isEmpty()) {
                if (startTimeMs >= 0 && endTimeMs >= 0 && textBuilder.isNotEmpty()) {
                    subtitles.add(
                        SubtitleItem(
                            startTimeMs = startTimeMs,
                            endTimeMs = endTimeMs,
                            text = cleanText(textBuilder.toString())
                        )
                    )
                }
                startTimeMs = -1L
                endTimeMs = -1L
                textBuilder.setLength(0)
                continue
            }

            // Check if line contains timestamp arrow "-->"
            val matcher = TIME_ARROW_PATTERN.matcher(trimmed)
            if (matcher.find()) {
                val startStr = matcher.group(1)?.trim() ?: ""
                // Sometimes VTT cues have extra settings after end timestamp, e.g. "00:04.000 align:start"
                val endRaw = matcher.group(2)?.trim() ?: ""
                val endStr = endRaw.split("\\s+".toRegex())[0]

                startTimeMs = TimeUtils.parseTimestamp(startStr)
                endTimeMs = TimeUtils.parseTimestamp(endStr)
                textBuilder.setLength(0)
            } else if (startTimeMs >= 0) {
                // Ignore subtitle sequence numbers like "1", "2" if before timestamps
                if (textBuilder.isNotEmpty()) {
                    textBuilder.append("\n")
                }
                textBuilder.append(trimmed)
            }
        }

        // Flush last item if file didn't end with a blank line
        if (startTimeMs >= 0 && endTimeMs >= 0 && textBuilder.isNotEmpty()) {
            subtitles.add(
                SubtitleItem(
                    startTimeMs = startTimeMs,
                    endTimeMs = endTimeMs,
                    text = cleanText(textBuilder.toString())
                )
            )
        }

        return subtitles.sortedBy { it.startTimeMs }
    }

    private fun cleanText(rawText: String): String {
        return HTML_TAG_PATTERN.matcher(rawText).replaceAll("").trim()
    }
}
