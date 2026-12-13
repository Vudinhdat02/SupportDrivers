// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.trips

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.DriverStats
import com.example.dmsapplication.databinding.ItemTripBinding
import com.example.dmsapplication.databinding.ItemTripDayBinding
import com.example.dmsapplication.databinding.ItemTripEventBinding

class TripAdapter : ListAdapter<TripListItem, RecyclerView.ViewHolder>(Diff) {
    private val openTrips = mutableSetOf<Long>()

    override fun getItemViewType(position: Int) = when (getItem(position)) {
        is TripListItem.Day -> TYPE_DAY
        is TripListItem.TripCard -> TYPE_TRIP
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_DAY) {
            DayHolder(ItemTripDayBinding.inflate(inflater, parent, false))
        } else {
            TripHolder(ItemTripBinding.inflate(inflater, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = getItem(position)) {
            is TripListItem.Day -> (holder as DayHolder).bind(item)
            is TripListItem.TripCard -> (holder as TripHolder).bind(item)
        }
    }

    private class DayHolder(private val binding: ItemTripDayBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TripListItem.Day) {
            binding.tvDay.text = TripTexts.day(item.dayStart)
        }
    }

    private inner class TripHolder(private val binding: ItemTripBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: TripListItem.TripCard) {
            val context = binding.root.context
            val trip = item.trip
            binding.tvTripTitle.text = TripTexts.title(context, trip)
            binding.tvTripSummary.text = TripTexts.summary(context, trip)
            binding.tvTripScore.text = trip.score.toString()
            binding.tvTripScore.setTextColor(ContextCompat.getColor(context, TripTexts.scoreColor(trip.score)))
            binding.tvTripCounts.text = TripTexts.counts(context, trip)

            val isOpen = trip.id in openTrips
            binding.tvToggleEvents.visibility = if (item.events.isEmpty()) View.GONE else View.VISIBLE
            binding.tvToggleEvents.text = context.getString(
                if (isOpen) R.string.trip_hide_events else R.string.trip_show_events,
                item.events.size
            )
            binding.tvToggleEvents.setOnClickListener {
                if (!openTrips.remove(trip.id)) openTrips.add(trip.id)
                notifyItemChanged(bindingAdapterPosition)
            }
            showEvents(if (isOpen) item.events else emptyList())
        }

        private fun showEvents(events: List<DriverStats>) {
            binding.eventList.removeAllViews()
            binding.eventList.visibility = if (events.isEmpty()) View.GONE else View.VISIBLE
            val inflater = LayoutInflater.from(binding.root.context)
            for (event in events) {
                val row = ItemTripEventBinding.inflate(inflater, binding.eventList, true)
                val context = row.root.context
                row.tvEventType.text = TripTexts.eventName(context, event)
                row.tvEventDetail.text = TripTexts.eventDetail(context, event)
                row.tvEventLevel.setText(if (event.isLevelTwo) R.string.trip_level_two else R.string.trip_level_one)
                row.tvEventLevel.backgroundTintList = ContextCompat.getColorStateList(
                    context,
                    if (event.isLevelTwo) R.color.danger else R.color.warning
                )
                EventPhotoLoader.load(row.imgEvent, event)
            }
        }
    }

    private object Diff : DiffUtil.ItemCallback<TripListItem>() {
        override fun areItemsTheSame(old: TripListItem, new: TripListItem) = when {
            old is TripListItem.Day && new is TripListItem.Day -> old.dayStart == new.dayStart
            old is TripListItem.TripCard && new is TripListItem.TripCard -> old.trip.id == new.trip.id
            else -> false
        }

        override fun areContentsTheSame(old: TripListItem, new: TripListItem) = old == new
    }

    private companion object {
        const val TYPE_DAY = 0
        const val TYPE_TRIP = 1
    }
}
