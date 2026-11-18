package com.nulldnx.video.util

import java.util.Locale
import java.util.concurrent.TimeUnit

object TimeUtils {

    /**
     * Formats milliseconds into a clean time string:
     * - "0:08"
     * - "12:34"
     * - "1:23:45"
     */
    fun formatMillis(millis: Long): String {
        if (millis <= 0) return "0:00"

        val hours = TimeUnit.MILLISECONDS.toHours(millis)
        val minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60
        val seconds = TimeUnit.MILLISECONDS.toSeconds(millis) % 60

        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    /**
     * Parses SRT or WebVTT timestamp format:
     * - "00:01:23,456" -> 83456 ms
     * - "00:01:23.456" -> 83456 ms
     * - "01:23.456" -> 83456 ms
     */
    fun parseTimestamp(timestamp: String): Long {
        val clean = timestamp.trim().replace(',', '.')
        val parts = clean.split(':')
        return try {
            when (parts.size) {
                3 -> {
                    val hours = parts[0].toLong()
                    val minutes = parts[1].toLong()
                    val secParts = parts[2].split('.')
                    val seconds = secParts[0].toLong()
                    val millis = if (secParts.size > 1) {
                        secParts[1].padEnd(3, '0').take(3).toLong()
                    } else 0L
                    (hours * 3600 + minutes * 60 + seconds) * 1000 + millis
                }
                2 -> {
                    val minutes = parts[0].toLong()
                    val secParts = parts[1].split('.')
                    val seconds = secParts[0].toLong()
                    val millis = if (secParts.size > 1) {
                        secParts[1].padEnd(3, '0').take(3).toLong()
                    } else 0L
                    (minutes * 60 + seconds) * 1000 + millis
                }
                else -> 0L
            }
        } catch (_: Exception) {
            0L
        }
    }
}
