package com.nulldnx.video.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.nulldnx.video.R
import com.nulldnx.video.data.VideoScanner
import com.nulldnx.video.databinding.ActivityMainBinding
import com.nulldnx.video.model.VideoItem
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var videoAdapter: VideoAdapter
    private val executor = Executors.newSingleThreadExecutor()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            loadVideos()
        } else {
            binding.layoutEmpty.visibility = View.VISIBLE
            binding.tvEmptyMessage.text = getString(R.string.permission_required)
            binding.btnPermission.visibility = View.VISIBLE
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // If launched with an ACTION_VIEW intent (e.g. from null-explorer), forward directly to PlayerActivity
        if (intent?.action == Intent.ACTION_VIEW && intent.data != null) {
            val playerIntent = Intent(this, PlayerActivity::class.java).apply {
                data = intent.data
                action = Intent.ACTION_VIEW
                flags = Intent.FLAG_ACTIVITY_FORWARD_RESULT
            }
            startActivity(playerIntent)
            finish()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        checkPermissionsAndLoad()

        binding.btnPermission.setOnClickListener {
            requestStoragePermission()
        }
    }

    private fun setupRecyclerView() {
        videoAdapter = VideoAdapter { video: VideoItem ->
            PlayerActivity.start(this, video.uri, video.title)
        }
        binding.rvVideos.apply {
            layoutManager = LinearLayoutManager(this@MainActivity)
            adapter = videoAdapter
        }
    }

    private fun checkPermissionsAndLoad() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

        if (ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED) {
            loadVideos()
        } else {
            requestStoragePermission()
        }
    }

    private fun requestStoragePermission() {
        val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_VIDEO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }
        permissionLauncher.launch(permission)
    }

    private fun loadVideos() {
        binding.progressBar.visibility = View.VISIBLE
        binding.layoutEmpty.visibility = View.GONE
        binding.btnPermission.visibility = View.GONE

        executor.execute {
            val videos = VideoScanner.scanVideos(this)
            runOnUiThread {
                binding.progressBar.visibility = View.GONE
                if (videos.isEmpty()) {
                    binding.layoutEmpty.visibility = View.VISIBLE
                    binding.tvEmptyMessage.text = getString(R.string.no_videos_found)
                } else {
                    binding.layoutEmpty.visibility = View.GONE
                    videoAdapter.submitList(videos)
                }
            }
        }
    }
}
