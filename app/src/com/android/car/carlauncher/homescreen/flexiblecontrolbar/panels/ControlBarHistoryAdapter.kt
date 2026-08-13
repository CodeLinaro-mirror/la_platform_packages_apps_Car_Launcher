/*
 * Copyright (C) 2026 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.car.carlauncher.homescreen.flexiblecontrolbar.panels

import android.app.ActivityOptions
import android.content.Context
import android.text.TextUtils
import android.util.Size
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.view.isVisible
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.android.car.apps.common.imaging.ImageViewBinder
import com.android.car.apps.common.util.CarPackageManagerUtils
import com.android.car.carlauncher.R
import com.android.car.media.common.MediaItemMetadata
import com.android.car.media.common.source.MediaModels
import com.android.car.media.common.source.MediaSource

/**
 * Responsive adapter for rendering playback history items in the Flexible Control Bar.
 * Observes each historical media session to display active metadata or fallback app launcher UI.
 */
class ControlBarHistoryAdapter(
    private val lifecycleOwner: LifecycleOwner
) : ListAdapter<MediaSource, ControlBarHistoryAdapter.ViewHolder>(MediaSourceDiffCallback) {

    class ViewHolder(
        itemView: View,
        private val lifecycleOwner: LifecycleOwner
    ) : RecyclerView.ViewHolder(itemView) {

        private val activeContainer: View? =
            itemView.findViewById(R.id.history_card_container_active)
        private val inactiveContainer: View? =
            itemView.findViewById(R.id.history_card_container_inactive)
        private val titleActive: TextView? =
            itemView.findViewById(R.id.history_card_title_active)
        private val subtitleActive: TextView? =
            itemView.findViewById(R.id.history_card_subtitle_active)
        private val appIconActive: ImageView? =
            itemView.findViewById(R.id.history_card_app_thumbnail)
        private val albumArtActive: ImageView? =
            itemView.findViewById(R.id.history_card_album_art)
        private val titleInactive: TextView? =
            itemView.findViewById(R.id.history_card_app_title_inactive)
        private val iconInactive: ImageView? =
            itemView.findViewById(R.id.history_item_app_icon_inactive)

        private val albumArtBinder: ImageViewBinder<MediaItemMetadata.ArtworkRef>? =
            albumArtActive?.let { imageView ->
                val max = itemView.resources.getInteger(
                    com.android.car.media.common.R.integer.media_items_bitmap_max_size_px
                )
                ImageViewBinder(Size(max, max), imageView)
            }

        private var mediaModels: MediaModels? = null
        private var metadataObserver: Observer<MediaItemMetadata?>? = null

        fun bind(mediaSource: MediaSource) {
            unbind()
            val context = itemView.context
            updateUi(context, mediaSource, null)

            val models = MediaModels(context, mediaSource)
            mediaModels = models
            val viewModel = models.playbackViewModel

            val observer = Observer<MediaItemMetadata?> { metadata ->
                updateUi(context, mediaSource, metadata)
            }
            metadataObserver = observer
            viewModel.metadata.observe(lifecycleOwner, observer)

            itemView.setOnClickListener {
                val controller = viewModel.playbackController.value
                val metadata = viewModel.metadata.value
                if (controller != null &&
                    !shouldExcludeMetadataFromHistoryList(context, mediaSource, metadata)
                ) {
                    controller.play()
                } else {
                    val options = ActivityOptions.makeBasic()
                    mediaSource.launchActivity(context, options)
                }
            }
        }

        fun unbind() {
            metadataObserver?.let { observer ->
                mediaModels?.playbackViewModel?.metadata?.removeObserver(observer)
            }
            metadataObserver = null
            mediaModels?.onCleared()
            mediaModels = null
            itemView.setOnClickListener(null)
        }

        private fun updateUi(
            context: Context,
            mediaSource: MediaSource,
            metadata: MediaItemMetadata?
        ) {
            if (shouldExcludeMetadataFromHistoryList(context, mediaSource, metadata)) {
                activeContainer?.isVisible = false
                inactiveContainer?.isVisible = true
                val displayName = mediaSource.getDisplayName(context)
                titleInactive?.text = if (!TextUtils.isEmpty(displayName)) {
                    context.getString(
                        com.android.car.media.common.R.string.open_action_for_app_title,
                        displayName
                    )
                } else {
                    ""
                }
                titleInactive?.isVisible = !TextUtils.isEmpty(displayName)
                iconInactive?.setImageDrawable(mediaSource.icon)
            } else {
                activeContainer?.isVisible = true
                inactiveContainer?.isVisible = false
                titleActive?.text = metadata?.title
                subtitleActive?.text = mediaSource.getDisplayName(context)
                appIconActive?.setImageDrawable(mediaSource.icon)
                mediaSource.loadImage(albumArtBinder, context, metadata?.artworkKey)
            }
        }

        private fun shouldExcludeMetadataFromHistoryList(
            context: Context,
            mediaSource: MediaSource,
            metadata: MediaItemMetadata?
        ): Boolean = when {
            metadata == null -> true
            metadata.shouldExcludeItemFromMixedAppList() -> true
            CarPackageManagerUtils.isPackageSuspended(
                context.packageManager,
                mediaSource.packageName
            ) -> true
            else -> false
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.action_panel_history_item, parent, false)

        val isLandscape =
            (parent as? RecyclerView)?.layoutManager?.canScrollHorizontally() == true
        val resources = parent.resources
        val width = if (isLandscape) {
            resources.getDimensionPixelSize(R.dimen.control_bar_history_item_width_landscape)
        } else {
            ViewGroup.LayoutParams.MATCH_PARENT
        }
        val height = if (isLandscape) {
            ViewGroup.LayoutParams.MATCH_PARENT
        } else {
            resources.getDimensionPixelSize(R.dimen.control_bar_history_item_height_portrait)
        }
        view.layoutParams.apply {
            this.width = width
            this.height = height
        }

        return ViewHolder(view, lifecycleOwner)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    override fun onViewRecycled(holder: ViewHolder) {
        super.onViewRecycled(holder)
        holder.unbind()
    }

    private object MediaSourceDiffCallback : DiffUtil.ItemCallback<MediaSource>() {
        override fun areItemsTheSame(oldItem: MediaSource, newItem: MediaSource): Boolean =
            oldItem.packageName == newItem.packageName

        override fun areContentsTheSame(oldItem: MediaSource, newItem: MediaSource): Boolean =
            oldItem == newItem
    }
}
