package com.nulldnx.video.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.nulldnx.video.databinding.ItemVideoBinding
import com.nulldnx.video.model.VideoItem
import com.nulldnx.video.util.ThumbnailLoader
import com.nulldnx.video.util.TimeUtils
import java.util.Locale

class VideoAdapter(
    private val onVideoClick: (VideoItem) -> Unit
) : RecyclerView.Adapter<VideoAdapter.VideoViewHolder>() {

    private val videos = mutableListOf<VideoItem>()

    fun submitList(newVideos: List<VideoItem>) {
        videos.clear()
        videos.addAll(newVideos)
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VideoViewHolder {
        val binding = ItemVideoBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return VideoViewHolder(binding)
    }

    override fun onBindViewHolder(holder: VideoViewHolder, position: Int) {
        holder.bind(videos[position])
    }

    override fun getItemCount(): Int = videos.size

    inner class VideoViewHolder(
        private val binding: ItemVideoBinding
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(video: VideoItem) {
            binding.tvTitle.text = video.title
            binding.tvDurationBadge.text = TimeUtils.formatMillis(video.durationMs)

            val sizeMb = video.sizeBytes.toFloat() / (1024 * 1024)
            binding.tvInfo.text = String.format(Locale.US, "%.1f MB", sizeMb)

            ThumbnailLoader.load(binding.root.context, video, binding.ivThumbnail)

            binding.root.setOnClickListener {
                onVideoClick(video)
            }
        }
    }
}
