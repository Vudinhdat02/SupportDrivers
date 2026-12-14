// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.trips

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.FragmentTripsBinding
import kotlinx.coroutines.launch

class TripsFragment : Fragment() {
    private var _binding: FragmentTripsBinding? = null
    private val binding get() = _binding!!
    private val viewModel: TripsViewModel by viewModels()
    private val adapter = TripAdapter()

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentTripsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.recyclerTrips.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerTrips.adapter = adapter
        binding.tileTrips.tvTileLabel.setText(R.string.trips_tile_count)
        binding.tileDistance.tvTileLabel.setText(R.string.trips_tile_km)
        binding.tileAlerts.tvTileLabel.setText(R.string.trips_tile_alerts)

        binding.chipFilter.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.setFilter(
                when (checkedId) {
                    R.id.chipAlerts -> TripFilter.WITH_ALERTS
                    R.id.chipToday -> TripFilter.TODAY
                    else -> TripFilter.ALL
                }
            )
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.items.collect { items ->
                        adapter.submitList(items)
                        binding.tvEmpty.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
                    }
                }
                launch {
                    viewModel.totals.collect { totals ->
                        binding.tileTrips.tvTileValue.text = totals.trips.toString()
                        binding.tileDistance.tvTileValue.text = getString(R.string.trips_km_value, totals.kilometers)
                        binding.tileAlerts.tvTileValue.text = totals.alerts.toString()
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        binding.recyclerTrips.adapter = null
        _binding = null
        super.onDestroyView()
    }
}
