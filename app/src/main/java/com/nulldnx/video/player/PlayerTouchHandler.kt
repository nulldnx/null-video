package com.nulldnx.video.player

import android.content.Context
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View

interface PlayerGestureCallback {
    fun onSingleTap()
    fun onDoubleTap()
}

class PlayerTouchHandler(
    context: Context,
    private val callback: PlayerGestureCallback
) : View.OnTouchListener {

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapConfirmed(e: MotionEvent): Boolean {
            callback.onSingleTap()
            return true
        }

        override fun onDoubleTap(e: MotionEvent): Boolean {
            callback.onDoubleTap()
            return true
        }
    })

    override fun onTouch(v: View?, event: MotionEvent?): Boolean {
        if (event == null) return false
        return gestureDetector.onTouchEvent(event)
    }
}
