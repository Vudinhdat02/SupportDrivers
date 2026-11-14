// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.historyView

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.DriverStats
import com.google.firebase.auth.FirebaseAuth
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HistoryAdapter : ListAdapter<DriverStats, HistoryAdapter.ViewHolder>(DiffCallback()) {
    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val imgSnapshot: ImageView = view.findViewById(R.id.imgSnapshot)
        val tvDateTime: TextView = view.findViewById(R.id.tvDateTime)
        val layoutDrowsy: View = view.findViewById(R.id.layoutDrowsy)
        val layoutHead: View = view.findViewById(R.id.layoutHead)
        val tvSpeed: TextView = view.findViewById(R.id.tvSpeed)
        val tvSynced: TextView = view.findViewById(R.id.tvSyncStatus)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_history, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        Glide.with(holder.imgSnapshot).clear(holder.imgSnapshot)
        holder.imgSnapshot.setImageResource(R.drawable.ic_person)

        when {
            item.cloudImageUrl.contains("/api/images/") -> loadProtectedImage(holder, item)
            item.cloudImageUrl.isNotEmpty() -> loadImage(holder, item.cloudImageUrl)
            item.localImagePath.isNotEmpty() -> loadImage(holder, File(item.localImagePath))
        }

        val dateFormat = SimpleDateFormat("dd/MM/yyyy HH:mm:ss", Locale.getDefault())
        holder.tvDateTime.text = dateFormat.format(Date(item.timestamp))
        holder.layoutDrowsy.visibility = if (item.drowsyCount > 0) View.VISIBLE else View.GONE
        holder.layoutHead.visibility = if (item.headDistractedCount > 0) View.VISIBLE else View.GONE
        holder.tvSpeed.text = holder.itemView.context.getString(R.string.history_speed_at_event, item.speed)
        holder.tvSynced.setText(if (item.isSynced) R.string.history_synced else R.string.history_not_synced)
        holder.tvSynced.setTextColor(
            ContextCompat.getColor(
                holder.itemView.context,
                if (item.isSynced) R.color.success else R.color.warning
            )
        )
    }

    private fun loadProtectedImage(holder: ViewHolder, item: DriverStats) {
        val expectedId = item.id
        val user = FirebaseAuth.getInstance().currentUser ?: return
        user.getIdToken(false).addOnSuccessListener { result ->
            val currentPosition = holder.bindingAdapterPosition
            if (currentPosition == RecyclerView.NO_POSITION || getItem(currentPosition).id != expectedId) {
                return@addOnSuccessListener
            }
            val token = result.token ?: return@addOnSuccessListener
            val glideUrl = GlideUrl(
                item.cloudImageUrl,
                LazyHeaders.Builder()
                    .addHeader("Authorization", "Bearer $token")
                    .build()
            )
            loadImage(holder, glideUrl)
        }
    }

    private fun loadImage(holder: ViewHolder, source: Any) {
        Glide.with(holder.imgSnapshot)
            .load(source)
            .centerCrop()
            .placeholder(R.drawable.ic_person)
            .error(R.drawable.ic_person)
            .into(holder.imgSnapshot)
    }

    class DiffCallback : DiffUtil.ItemCallback<DriverStats>() {
        override fun areItemsTheSame(a: DriverStats, b: DriverStats) = a.id == b.id
        override fun areContentsTheSame(a: DriverStats, b: DriverStats) = a == b
    }
}
