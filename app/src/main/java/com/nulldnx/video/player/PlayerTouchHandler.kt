package com.nulldnx.video.player

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import kotlin.math.abs

interface PlayerGestureCallback {
    fun onSingleTap()
    fun onDoubleTapLeft()
    fun onDoubleTapRight()
    fun onDoubleTapCenter()
    fun onBrightnessChange(percentDelta: Float)
    fun onVolumeChange(percentDelta: Float)
    fun onSeekStart()
    fun onSeekChange(deltaMillis: Long)
    fun onSeekEnd()
    fun onGestureEnd()
}

class PlayerTouchHandler(
    private val context: Context,
    private val callback: PlayerGestureCallback
) : View.OnTouchListener {

    private enum class ScrollDirection {
        NONE,
        VERTICAL_LEFT,
        VERTICAL_RIGHT,
        HORIZONTAL
    }

    private var currentDirection = ScrollDirection.NONE
    private var totalSeekDeltaMs = 0L

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            callback.onSingleTap()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            val width = context.resources.displayMetrics.widthPixels
            val x = e.x
            when {
                x < width * 0.35f -> callback.onDoubleTapLeft()
                x > width * 0.65f -> callback.onDoubleTapRight()
                else -> callback.onDoubleTapCenter()
            }
            return true
        }

        override fun onDown(e: MotionEvent): Boolean {
            currentDirection = ScrollDirection.NONE
            totalSeekDeltaMs = 0L
            return true
        }

        override fun onScroll(
            e1: MotionEvent?,
            e2: MotionEvent,
            distanceX: Float,
            distanceY: Float
        ): Boolean {
            if (e1 == null) return false

            val screenWidth = context.resources.displayMetrics.widthPixels
            val screenHeight = context.resources.displayMetrics.heightPixels

            if (currentDirection == ScrollDirection.NONE) {
                if (abs(distanceX) > abs(distanceY)) {
                    currentDirection = ScrollDirection.HORIZONTAL
                    callback.onSeekStart()
                } else if (e1.x < screenWidth * 0.5f) {
                    currentDirection = ScrollDirection.VERTICAL_LEFT
                } else {
                    currentDirection = ScrollDirection.VERTICAL_RIGHT
                }
            }

            when (currentDirection) {
                ScrollDirection.HORIZONTAL -> {
                    // 1 full screen horizontal drag = approx 90 seconds seek
                    val deltaRatio = -distanceX / screenWidth.toFloat()
                    val deltaMs = (deltaRatio * 90_000L).toLong()
                    totalSeekDeltaMs += deltaMs
                    callback.onSeekChange(totalSeekDeltaMs)
                }
                ScrollDirection.VERTICAL_LEFT -> {
                    // Upward is positive
                    val deltaPercent = (distanceY / screenHeight.toFloat()) * 1.5f
                    callback.onBrightnessChange(deltaPercent)
                }
                ScrollDirection.VERTICAL_RIGHT -> {
                    val deltaPercent = (distanceY / screenHeight.toFloat()) * 1.5f
                    callback.onVolumeChange(deltaPercent)
                }
                ScrollDirection.NONE -> {}
            }

            return true
        }
    })

    override fun onTouch(v: View?, event: MotionEvent?): Boolean {
        if (event == null) return false

        val handled = gestureDetector.onTouchEvent(event)

        if (event.action == MotionEvent.ACTION_UP || event.action == MotionEvent.ACTION_CANCEL) {
            if (currentDirection == ScrollDirection.HORIZONTAL) {
                callback.onSeekEnd()
            }
            callback.onGestureEnd()
            currentDirection = ScrollDirection.NONE
            totalSeekDeltaMs = 0L
        }

        return handled
    }
}
