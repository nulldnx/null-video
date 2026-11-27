package com.nulldnx.video.ui

import android.content.Context
import android.content.Intent
import android.media.MediaPlayer
import android.media.PlaybackParams
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.SurfaceHolder
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.SeekBar
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.nulldnx.video.R
import com.nulldnx.video.databinding.ActivityPlayerBinding
import com.nulldnx.video.player.PlayerGestureCallback
import com.nulldnx.video.player.PlayerTouchHandler
import com.nulldnx.video.player.ResizeMode
import com.nulldnx.video.util.PlaybackSpeed
import com.nulldnx.video.util.TimeUtils
import kotlin.math.max
import kotlin.math.min

class PlayerActivity : AppCompatActivity(), SurfaceHolder.Callback, PlayerGestureCallback {

    private lateinit var binding: ActivityPlayerBinding
    private var mediaPlayer: MediaPlayer? = null
    private var videoUri: Uri? = null

    private val handler = Handler(Looper.getMainLooper())

    private var isPlaying = false
    private var isLocked = false
    private var isUserSeeking = false
    private var videoDuration = 0L
    private var currentSpeed = PlaybackSpeed.NORMAL_SPEED
    private var savedPositionMs = 0L
    private var shouldResumePlayback = true

    private var isSurfaceCreated = false

    private val autoHideRunnable = Runnable {
        hideControls()
    }

    private val autoHideUnlockRunnable = Runnable {
        binding.btnUnlock.visibility = View.GONE
    }

    private val progressUpdateRunnable = object : Runnable {
        override fun run() {
            updateProgress()
            handler.postDelayed(this, 100)
        }
    }

    private val hideHudRunnable = Runnable {
        binding.gestureHud.visibility = View.GONE
    }

    companion object {
        const val EXTRA_VIDEO_URI = "extra_video_uri"
        const val EXTRA_VIDEO_TITLE = "extra_video_title"
        private const val AUTO_HIDE_DELAY_MS = 3500L

        fun start(context: Context, uri: Uri, title: String? = null) {
            val intent = Intent(context, PlayerActivity::class.java).apply {
                putExtra(EXTRA_VIDEO_URI, uri.toString())
                if (title != null) {
                    putExtra(EXTRA_VIDEO_TITLE, title)
                }
            }
            context.startActivity(intent)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        binding = ActivityPlayerBinding.inflate(layoutInflater)
        setContentView(binding.root)

        if (savedInstanceState != null) {
            savedPositionMs = savedInstanceState.getLong("saved_position_ms", 0L)
            shouldResumePlayback = savedInstanceState.getBoolean("should_resume_playback", true)
        }

        extractVideoIntent()
        setupViews()
        setupListeners()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        savedPositionMs = 0L
        videoDuration = 0L
        shouldResumePlayback = true
        extractVideoIntent()
        if (isSurfaceCreated) {
            initMediaPlayer()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val pos = try {
            mediaPlayer?.currentPosition?.toLong() ?: savedPositionMs
        } catch (_: Exception) {
            savedPositionMs
        }
        outState.putLong("saved_position_ms", pos)
        outState.putBoolean("should_resume_playback", shouldResumePlayback)
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        if (mediaPlayer == null && isSurfaceCreated) {
            initMediaPlayer()
        } else if (mediaPlayer != null) {
            startProgressUpdates()
        }
    }

    override fun onPause() {
        super.onPause()
        mediaPlayer?.let { mp ->
            try {
                val pos = mp.currentPosition.toLong()
                if (pos > 0L) {
                    savedPositionMs = pos
                }
                shouldResumePlayback = isPlaying
            } catch (_: Exception) {}
        }
        pauseVideo()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseMediaPlayer()
    }

    private fun extractVideoIntent() {
        var uriString = intent.getStringExtra(EXTRA_VIDEO_URI)

        if (uriString == null && intent.data != null) {
            val dataUri = intent.data!!
            uriString = dataUri.toString()
        }

        if (uriString != null) {
            videoUri = Uri.parse(uriString)
        } else {
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun setupViews() {
        binding.surfaceView.setResizeMode(ResizeMode.FIT)
        binding.surfaceView.holder.addCallback(this)
        binding.playerRoot.setOnTouchListener(PlayerTouchHandler(this, this))
        updateSpeedButtonText()
        showControls()
    }

    private fun setupListeners() {
        binding.btnPlayPause.setOnClickListener {
            togglePlayPause()
        }

        binding.btnSpeedToggle.setOnClickListener {
            togglePlaybackSpeed()
        }

        binding.btnRewind10.setOnClickListener {
            seekDelta(-10_000)
            showControls()
        }

        binding.btnForward10.setOnClickListener {
            seekDelta(10_000)
            showControls()
        }

        binding.btnLock.setOnClickListener {
            lockControls()
        }

        binding.btnUnlock.setOnClickListener {
            unlockControls()
        }

        binding.seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) {
                    binding.tvCurrentTime.text = TimeUtils.formatMillis(progress.toLong())
                }
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
                isUserSeeking = true
                handler.removeCallbacks(autoHideRunnable)
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                seekBar?.let {
                    seekPlayerTo(it.progress.toLong())
                }
                isUserSeeking = false
                scheduleAutoHide()
            }
        })
    }

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            )
        }
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        isSurfaceCreated = true
        initMediaPlayer()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        isSurfaceCreated = false
        releaseMediaPlayer()
    }

    private fun initMediaPlayer() {
        val uri = videoUri ?: return
        releaseMediaPlayer()

        try {
            mediaPlayer = MediaPlayer().apply {
                setDisplay(binding.surfaceView.holder)
                setDataSource(this@PlayerActivity, uri)
                setOnPreparedListener { mp ->
                    videoDuration = mp.duration.toLong()
                    binding.tvTotalTime.text = TimeUtils.formatMillis(videoDuration)
                    binding.seekBar.max = mp.duration

                    binding.surfaceView.setVideoSize(mp.videoWidth, mp.videoHeight)
                    if (savedPositionMs > 0L && savedPositionMs < videoDuration) {
                        seekPlayerTo(savedPositionMs)
                        binding.seekBar.progress = savedPositionMs.toInt()
                        binding.tvCurrentTime.text = TimeUtils.formatMillis(savedPositionMs)
                    }
                    if (shouldResumePlayback) {
                        startVideo()
                    } else {
                        this@PlayerActivity.isPlaying = false
                        updatePlayPauseButton()
                        showControls()
                    }
                    if (currentSpeed != PlaybackSpeed.NORMAL_SPEED) {
                        applyPlaybackSpeed()
                    }
                    startProgressUpdates()
                }
                setOnSeekCompleteListener {
                    updateProgress()
                }
                setOnVideoSizeChangedListener { _, width, height ->
                    binding.surfaceView.setVideoSize(width, height)
                }
                setOnCompletionListener {
                    this@PlayerActivity.isPlaying = false
                    savedPositionMs = 0L
                    shouldResumePlayback = false
                    if (videoDuration > 0L) {
                        binding.seekBar.progress = videoDuration.toInt()
                        binding.tvCurrentTime.text = TimeUtils.formatMillis(videoDuration)
                    }
                    updatePlayPauseButton()
                    showControls()
                }
                setOnErrorListener { _, _, _ ->
                    Toast.makeText(this@PlayerActivity, R.string.playback_error, Toast.LENGTH_SHORT).show()
                    true
                }
                prepareAsync()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show()
        }
    }

    private fun releaseMediaPlayer() {
        handler.removeCallbacks(progressUpdateRunnable)
        mediaPlayer?.let { mp ->
            try {
                val pos = mp.currentPosition.toLong()
                if (pos > 0L) {
                    savedPositionMs = pos
                }
            } catch (_: Exception) {}
            try {
                mp.stop()
            } catch (_: Exception) {}
            try {
                mp.release()
            } catch (_: Exception) {}
        }
        mediaPlayer = null
        isPlaying = false
    }

    private fun startVideo() {
        mediaPlayer?.let {
            it.start()
            isPlaying = true
            updatePlayPauseButton()
            startProgressUpdates()
            scheduleAutoHide()
        }
    }

    private fun startProgressUpdates() {
        handler.removeCallbacks(progressUpdateRunnable)
        handler.post(progressUpdateRunnable)
    }

    private fun seekPlayerTo(positionMs: Long) {
        val mp = mediaPlayer ?: return
        val clamped = max(0L, if (videoDuration > 0L) min(videoDuration, positionMs) else positionMs)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mp.seekTo(clamped, MediaPlayer.SEEK_CLOSEST)
        } else {
            mp.seekTo(clamped.toInt())
        }
    }

    private fun pauseVideo() {
        mediaPlayer?.let {
            if (it.isPlaying) {
                it.pause()
            }
        }
        isPlaying = false
        updatePlayPauseButton()
        showControls()
    }

    private fun togglePlayPause() {
        if (isPlaying) {
            pauseVideo()
        } else {
            startVideo()
        }
    }

    private fun updatePlayPauseButton() {
        val iconRes = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play
        binding.btnPlayPause.setImageResource(iconRes)
    }

    private fun seekDelta(deltaMs: Long) {
        mediaPlayer?.let { mp ->
            val target = max(0L, min(videoDuration, mp.currentPosition + deltaMs))
            seekPlayerTo(target)
            binding.seekBar.progress = target.toInt()
            binding.tvCurrentTime.text = TimeUtils.formatMillis(target)
        }
    }

    private fun updateProgress() {
        val mp = mediaPlayer ?: return
        try {
            val duration = mp.duration
            if (duration > 0 && duration.toLong() != videoDuration) {
                videoDuration = duration.toLong()
                binding.seekBar.max = duration
                binding.tvTotalTime.text = TimeUtils.formatMillis(videoDuration)
            }
            val actualPlaying = mp.isPlaying
            if (actualPlaying != isPlaying) {
                isPlaying = actualPlaying
                updatePlayPauseButton()
            }
            if (!isUserSeeking) {
                val current = mp.currentPosition
                if (current >= 0) {
                    val maxProgress = binding.seekBar.max
                    binding.seekBar.progress = if (maxProgress > 0) min(current, maxProgress) else current
                    binding.tvCurrentTime.text = TimeUtils.formatMillis(current.toLong())
                }
            }
        } catch (_: Exception) {}
    }

    private fun showControls() {
        if (isLocked) return
        handler.removeCallbacks(autoHideRunnable)
        updateProgress()
        binding.controlsOverlay.visibility = View.VISIBLE
        hideSystemBars()
        if (isPlaying) {
            scheduleAutoHide()
        }
    }

    private fun hideControls() {
        if (isLocked) return
        binding.controlsOverlay.visibility = View.GONE
        hideSystemBars()
    }

    private fun toggleControls() {
        if (isLocked) return
        if (binding.controlsOverlay.visibility == View.VISIBLE) {
            hideControls()
        } else {
            showControls()
        }
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(autoHideRunnable)
        handler.postDelayed(autoHideRunnable, AUTO_HIDE_DELAY_MS)
    }

    private fun lockControls() {
        isLocked = true
        binding.controlsOverlay.visibility = View.GONE
        binding.btnUnlock.visibility = View.GONE
        showGestureHud(R.drawable.ic_lock_closed, getString(R.string.controls_locked), null)
        handler.postDelayed(hideHudRunnable, 1000L)
        hideSystemBars()
    }

    private fun unlockControls() {
        isLocked = false
        handler.removeCallbacks(autoHideUnlockRunnable)
        binding.btnUnlock.visibility = View.GONE
        showControls()
        showGestureHud(R.drawable.ic_lock_open, getString(R.string.controls_unlocked), null)
        handler.postDelayed(hideHudRunnable, 1000L)
    }

    // --- Gesture Callback Implementations ---

    override fun onSingleTap() {
        if (isLocked) {
            return
        }
        toggleControls()
    }

    override fun onDoubleTap() {
        if (isLocked) {
            unlockControls()
        } else {
            lockControls()
        }
    }

    private fun showGestureHud(iconRes: Int, text: String, progress: Int?) {
        handler.removeCallbacks(hideHudRunnable)
        binding.ivGestureIcon.setImageResource(iconRes)
        binding.tvGestureText.text = text

        if (progress != null) {
            binding.pbGestureProgress.visibility = View.VISIBLE
            binding.pbGestureProgress.progress = progress
        } else {
            binding.pbGestureProgress.visibility = View.GONE
        }

        binding.gestureHud.visibility = View.VISIBLE
    }

    private fun hideGestureHudNow() {
        handler.removeCallbacks(hideHudRunnable)
        binding.gestureHud.visibility = View.GONE
    }

    private fun togglePlaybackSpeed() {
        currentSpeed = PlaybackSpeed.toggle(currentSpeed)
        applyPlaybackSpeed()
        updateSpeedButtonText()
        showSpeedHud()
        scheduleAutoHide()
    }

    private fun applyPlaybackSpeed() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            mediaPlayer?.let { mp ->
                try {
                    val wasPlaying = try { mp.isPlaying } catch (_: Exception) { isPlaying }
                    val params = try {
                        mp.playbackParams
                    } catch (_: Exception) {
                        PlaybackParams()
                    }
                    params.speed = currentSpeed
                    mp.playbackParams = params
                    if (!wasPlaying) {
                        try { mp.pause() } catch (_: Exception) {}
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }

    private fun updateSpeedButtonText() {
        binding.btnSpeedToggle.text = PlaybackSpeed.formatSpeed(currentSpeed)
    }

    private fun showSpeedHud() {
        showGestureHud(R.drawable.ic_speed, PlaybackSpeed.formatSpeed(currentSpeed), null)
        handler.postDelayed(hideHudRunnable, 1000L)
    }
}
