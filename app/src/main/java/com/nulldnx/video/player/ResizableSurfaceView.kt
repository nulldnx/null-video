package com.nulldnx.video.player

import android.content.Context
import android.util.AttributeSet
import android.view.SurfaceView

enum class ResizeMode {
    FIT,
    CROP,
    ORIGINAL
}

class ResizableSurfaceView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : SurfaceView(context, attrs, defStyleAttr) {

    private var videoWidth = 0
    private var videoHeight = 0
    private var resizeMode = ResizeMode.FIT

    fun setVideoSize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            videoWidth = width
            videoHeight = height
            requestLayout()
        }
    }

    fun setResizeMode(mode: ResizeMode) {
        if (resizeMode != mode) {
            resizeMode = mode
            requestLayout()
        }
    }

    fun getResizeMode(): ResizeMode = resizeMode

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val parentWidth = MeasureSpec.getSize(widthMeasureSpec)
        val parentHeight = MeasureSpec.getSize(heightMeasureSpec)

        if (videoWidth == 0 || videoHeight == 0) {
            setMeasuredDimension(parentWidth, parentHeight)
            return
        }

        when (resizeMode) {
            ResizeMode.FIT -> {
                val widthRatio = parentWidth.toFloat() / videoWidth
                val heightRatio = parentHeight.toFloat() / videoHeight
                if (widthRatio > heightRatio) {
                    val calculatedWidth = (videoHeight * heightRatio * (videoWidth.toFloat() / videoHeight)).toInt()
                    setMeasuredDimension(calculatedWidth, parentHeight)
                } else {
                    val calculatedHeight = (videoWidth * widthRatio * (videoHeight.toFloat() / videoWidth)).toInt()
                    setMeasuredDimension(parentWidth, calculatedHeight)
                }
            }
            ResizeMode.CROP -> {
                val widthRatio = parentWidth.toFloat() / videoWidth
                val heightRatio = parentHeight.toFloat() / videoHeight
                if (widthRatio > heightRatio) {
                    val calculatedHeight = (videoHeight * widthRatio).toInt()
                    setMeasuredDimension(parentWidth, calculatedHeight)
                } else {
                    val calculatedWidth = (videoWidth * heightRatio).toInt()
                    setMeasuredDimension(calculatedWidth, parentHeight)
                }
            }
            ResizeMode.ORIGINAL -> {
                val w = minOf(videoWidth, parentWidth)
                val h = minOf(videoHeight, parentHeight)
                setMeasuredDimension(w, h)
            }
        }
    }
}
