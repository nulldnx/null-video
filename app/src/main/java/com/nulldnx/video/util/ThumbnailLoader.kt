package com.nulldnx.video.util

import android.content.Context
import android.graphics.Bitmap
import android.media.ThumbnailUtils
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.widget.ImageView
import com.nulldnx.video.model.VideoItem
import java.util.concurrent.Executors

object ThumbnailLoader {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val executor = Executors.newFixedThreadPool(2)

    private val cache = object : LruCache<Long, Bitmap>(4 * 1024 * 1024) {
        override fun sizeOf(key: Long, value: Bitmap): Int {
            return value.byteCount
        }
    }

    fun load(context: Context, video: VideoItem, target: ImageView) {
        val cached = cache.get(video.id)
        if (cached != null) {
            target.setImageBitmap(cached)
            return
        }

        target.setImageDrawable(null)
        target.tag = video.id

        executor.execute {
            val bitmap = createThumbnail(context, video)
            if (bitmap != null) {
                cache.put(video.id, bitmap)
                mainHandler.post {
                    if (target.tag == video.id) {
                        target.setImageBitmap(bitmap)
                    }
                }
            }
        }
    }

    private fun createThumbnail(context: Context, video: VideoItem): Bitmap? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                context.contentResolver.loadThumbnail(video.uri, Size(180, 180), null)
            } else {
                @Suppress("DEPRECATION")
                val bm = MediaStore.Video.Thumbnails.getThumbnail(
                    context.contentResolver,
                    video.id,
                    MediaStore.Video.Thumbnails.MINI_KIND,
                    null
                )
                if (bm != null) bm else {
                    if (video.path.isNotEmpty()) {
                        @Suppress("DEPRECATION")
                        ThumbnailUtils.createVideoThumbnail(video.path, MediaStore.Images.Thumbnails.MINI_KIND)
                    } else null
                }
            }
        } catch (_: Exception) {
            null
        }
    }
}
