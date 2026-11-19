package com.nulldnx.video.util

import java.util.Locale

object PlaybackSpeed {
    const val NORMAL_SPEED = 1.0f
    const val FAST_SPEED = 1.5f

    /**
     * Toggles between 1.0x and 1.5x speed.
     * If current speed is 1.0f, toggles to 1.5f.
     * Otherwise toggles to 1.0f.
     */
    fun toggle(current: Float): Float {
        return if (current == NORMAL_SPEED) FAST_SPEED else NORMAL_SPEED
    }

    /**
     * Formats the playback speed as a string (e.g. "1.0x", "1.5x").
     */
    fun formatSpeed(speed: Float): String {
        return String.format(Locale.US, "%.1fx", speed)
    }
}
