package com.nulldnx.video.ui

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.view.SurfaceHolder
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.SeekBar
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.nulldnx.video.R
import com.nulldnx.video.databinding.ActivityPlayerBinding
import com.nulldnx.video.model.SubtitleItem
import com.nulldnx.video.player.PlayerGestureCallback
import com.nulldnx.video.player.PlayerTouchHandler
import com.nulldnx.video.player.ResizeMode
import com.nulldnx.video.util.SrtParser
import com.nulldnx.video.util.TimeUtils
import java.io.InputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

class PlayerActivity : AppCompatActivity(), SurfaceHolder.Callback, PlayerGestureCallback {

    private lateinit var binding: ActivityPlayerBinding
    private var mediaPlayer: MediaPlayer? = null
    private var videoUri: Uri? = null

    private lateinit var audioManager: AudioManager
    private val handler = Handler(Looper.getMainLooper())

    private var isPlaying = false
    private var isLocked = false
    private var isUserSeeking = false
    private var videoDuration = 0L

    private var currentBrightness = 0.5f
    private var currentVolume = 0
    private var maxVolume = 1

    private var externalSubtitles: List<SubtitleItem>? = null
    private var isSurfaceCreated = false

    private val autoHideRunnable = Runnable {
        hideControls()
    }

    private val progressUpdateRunnable = object : Runnable {
        override fun run() {
            updateProgress()
            updateSubtitles()
            handler.postDelayed(this, 250)
        }
    }

    private val hideHudRunnable = Runnable {
        binding.gestureHud.visibility = View.GONE
    }

    private val selectSubtitleLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            loadExternalSubtitle(uri)
        }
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

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)

        // Read system brightness or default to 0.5f
        currentBrightness = window.attributes.screenBrightness.let {
            if (it < 0f) 0.5f else it
        }

        extractVideoIntent()
        setupViews()
        setupListeners()
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        if (mediaPlayer == null && isSurfaceCreated) {
            initMediaPlayer()
        }
    }

    override fun onPause() {
        super.onPause()
        pauseVideo()
        handler.removeCallbacksAndMessages(null)
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseMediaPlayer()
    }

    private fun extractVideoIntent() {
        var uriString = intent.getStringExtra(EXTRA_VIDEO_URI)
        var title = intent.getStringExtra(EXTRA_VIDEO_TITLE)

        if (uriString == null && intent.data != null) {
            val dataUri = intent.data!!
            uriString = dataUri.toString()
            title = resolveTitleFromUri(dataUri)
        }

        if (uriString != null) {
            videoUri = Uri.parse(uriString)
            binding.tvVideoTitle.text = title ?: videoUri?.lastPathSegment ?: "Video"
        } else {
            Toast.makeText(this, R.string.playback_error, Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun resolveTitleFromUri(uri: Uri): String {
        var name = uri.lastPathSegment ?: "Video"
        try {
            contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    name = cursor.getString(nameIndex) ?: name
                }
            }
        } catch (_: Exception) {}
        return name
    }

    private fun setupViews() {
        binding.surfaceView.holder.addCallback(this)
        binding.playerRoot.setOnTouchListener(PlayerTouchHandler(this, this))
        showControls()
    }

    private fun setupListeners() {
        binding.btnPlayPause.setOnClickListener {
            togglePlayPause()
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

        binding.btnAspectRatio.setOnClickListener {
            cycleAspectRatio()
            showControls()
        }

        binding.btnSubtitles.setOnClickListener {
            showSubtitlesMenu()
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
                    mediaPlayer?.seekTo(it.progress)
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
                    startVideo()
                    handler.post(progressUpdateRunnable)
                }
                setOnVideoSizeChangedListener { _, width, height ->
                    binding.surfaceView.setVideoSize(width, height)
                }
                setOnCompletionListener {
                    this@PlayerActivity.isPlaying = false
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
        try {
            mediaPlayer?.stop()
        } catch (_: Exception) {}
        try {
            mediaPlayer?.release()
        } catch (_: Exception) {}
        mediaPlayer = null
        isPlaying = false
    }

    private fun startVideo() {
        mediaPlayer?.let {
            it.start()
            isPlaying = true
            updatePlayPauseButton()
            scheduleAutoHide()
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
            mp.seekTo(target.toInt())
            binding.seekBar.progress = target.toInt()
            binding.tvCurrentTime.text = TimeUtils.formatMillis(target)
        }
    }

    private fun updateProgress() {
        val mp = mediaPlayer ?: return
        if (!isUserSeeking && isPlaying) {
            val current = mp.currentPosition
            binding.seekBar.progress = current
            binding.tvCurrentTime.text = TimeUtils.formatMillis(current.toLong())
        }
    }

    private fun updateSubtitles() {
        val subs = externalSubtitles ?: return
        val mp = mediaPlayer ?: return
        val currentMs = mp.currentPosition.toLong()

        val matchingCue = subs.firstOrNull { cue ->
            currentMs in cue.startTimeMs..cue.endTimeMs
        }

        if (matchingCue != null && matchingCue.text.isNotEmpty()) {
            binding.tvSubtitles.text = matchingCue.text
            binding.tvSubtitles.visibility = View.VISIBLE
        } else {
            binding.tvSubtitles.visibility = View.GONE
        }
    }

    private fun showControls() {
        if (isLocked) return
        handler.removeCallbacks(autoHideRunnable)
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
        if (isLocked) {
            // If locked, single tap shows/hides the unlock padlock button
            binding.btnUnlock.visibility = if (binding.btnUnlock.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        } else {
            if (binding.controlsOverlay.visibility == View.VISIBLE) {
                hideControls()
            } else {
                showControls()
            }
        }
    }

    private fun scheduleAutoHide() {
        handler.removeCallbacks(autoHideRunnable)
        handler.postDelayed(autoHideRunnable, AUTO_HIDE_DELAY_MS)
    }

    private fun lockControls() {
        isLocked = true
        binding.controlsOverlay.visibility = View.GONE
        binding.btnUnlock.visibility = View.VISIBLE
        Toast.makeText(this, R.string.controls_locked, Toast.LENGTH_SHORT).show()
        hideSystemBars()
    }

    private fun unlockControls() {
        isLocked = false
        binding.btnUnlock.visibility = View.GONE
        showControls()
        Toast.makeText(this, R.string.controls_unlocked, Toast.LENGTH_SHORT).show()
    }

    private fun cycleAspectRatio() {
        val current = binding.surfaceView.getResizeMode()
        val (next, msgRes) = when (current) {
            ResizeMode.FIT -> ResizeMode.CROP to R.string.aspect_crop
            ResizeMode.CROP -> ResizeMode.ORIGINAL to R.string.aspect_original
            ResizeMode.ORIGINAL -> ResizeMode.FIT to R.string.aspect_fit
        }
        binding.surfaceView.setResizeMode(next)
        showGestureHud(R.drawable.ic_aspect_ratio, getString(msgRes), null)
    }

    private fun showSubtitlesMenu() {
        val options = mutableListOf<String>()
        options.add(getString(R.string.subtitles_none))
        options.add(getString(R.string.subtitles_load_external))

        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.menu_subtitles)
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        externalSubtitles = null
                        binding.tvSubtitles.visibility = View.GONE
                        Toast.makeText(this, R.string.subtitles_none, Toast.LENGTH_SHORT).show()
                    }
                    1 -> {
                        selectSubtitleLauncher.launch("*/*")
                    }
                }
            }
            .create()

        dialog.show()
    }

    private fun loadExternalSubtitle(uri: Uri) {
        try {
            contentResolver.openInputStream(uri)?.use { stream: InputStream ->
                val items = SrtParser.parse(stream)
                externalSubtitles = items
                Toast.makeText(
                    this,
                    "${getString(R.string.subtitles_loaded)} (${items.size} líneas)",
                    Toast.LENGTH_SHORT
                ).show()
            }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(this, R.string.subtitles_load_error, Toast.LENGTH_SHORT).show()
        }
    }

    // --- Gesture Callback Implementations ---

    override fun onSingleTap() {
        toggleControls()
    }

    override fun onDoubleTapLeft() {
        if (isLocked) return
        seekDelta(-10_000)
        showGestureHud(R.drawable.ic_replay_10, "-10s", null)
    }

    override fun onDoubleTapRight() {
        if (isLocked) return
        seekDelta(10_000)
        showGestureHud(R.drawable.ic_forward_10, "+10s", null)
    }

    override fun onDoubleTapCenter() {
        if (isLocked) return
        togglePlayPause()
    }

    override fun onBrightnessChange(percentDelta: Float) {
        if (isLocked) return
        currentBrightness = max(0.01f, min(1.0f, currentBrightness + percentDelta))
        val layoutParams = window.attributes
        layoutParams.screenBrightness = currentBrightness
        window.attributes = layoutParams

        val percent = (currentBrightness * 100).toInt()
        showGestureHud(R.drawable.ic_brightness, "$percent%", percent)
    }

    override fun onVolumeChange(percentDelta: Float) {
        if (isLocked) return
        val stepDelta = (percentDelta * maxVolume).toInt()
        if (stepDelta != 0) {
            currentVolume = max(0, min(maxVolume, currentVolume + stepDelta))
            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, currentVolume, 0)
        }
        val percent = ((currentVolume.toFloat() / maxVolume) * 100).toInt()
        showGestureHud(R.drawable.ic_volume, "$percent%", percent)
    }

    private var seekBasePosition = 0L

    override fun onSeekStart() {
        if (isLocked) return
        seekBasePosition = mediaPlayer?.currentPosition?.toLong() ?: 0L
    }

    override fun onSeekChange(deltaMillis: Long) {
        if (isLocked) return
        val target = max(0L, min(videoDuration, seekBasePosition + deltaMillis))
        val deltaSec = (deltaMillis / 1000).toInt()
        val sign = if (deltaSec >= 0) "+$deltaSec" else "$deltaSec"
        val text = "$sign s (${TimeUtils.formatMillis(target)})"

        showGestureHud(R.drawable.ic_forward_10, text, null)
    }

    override fun onSeekEnd() {
        if (isLocked) return
        // Keep seek
    }

    override fun onGestureEnd() {
        handler.postDelayed(hideHudRunnable, 800)
        currentVolume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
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
}
