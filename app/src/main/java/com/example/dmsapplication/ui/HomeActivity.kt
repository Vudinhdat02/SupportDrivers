// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import com.example.dmsapplication.R
import com.example.dmsapplication.databinding.ActivityHomeBinding
import com.example.dmsapplication.photos.PhotoCleanupWorker
import com.example.dmsapplication.ui.account.AccountFragment
import com.example.dmsapplication.ui.drive.DriveActivity
import com.example.dmsapplication.ui.drive.DriveLauncher
import com.example.dmsapplication.ui.overview.OverviewFragment
import com.example.dmsapplication.ui.stats.StatsFragment
import com.example.dmsapplication.ui.trips.TripsFragment
import com.example.dmsapplication.worker.SyncWorker

class HomeActivity : AppCompatActivity() {
    private lateinit var binding: ActivityHomeBinding

    private val tabs = listOf(
        Tab(R.id.nav_overview, "overview") { OverviewFragment() },
        Tab(R.id.nav_trips, "trips") { TripsFragment() },
        Tab(R.id.nav_stats, "stats") { StatsFragment() },
        Tab(R.id.nav_account, "account") { AccountFragment() }
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        keepContentAboveNavigation()

        val startTab = savedInstanceState?.getInt(STATE_TAB) ?: R.id.nav_overview
        showTab(startTab)
        binding.bottomNavigation.selectedItemId = startTab
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            showTab(item.itemId)
            true
        }
        binding.fabDrive.setOnClickListener { DriveLauncher.startOrOpen(this) }

        SyncWorker.scheduleImmediate(this)
        SyncWorker.schedulePeriodic(this)
        PhotoCleanupWorker.scheduleDaily(this)
        openDriveIfAsked(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openDriveIfAsked(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putInt(STATE_TAB, binding.bottomNavigation.selectedItemId)
        super.onSaveInstanceState(outState)
    }

    /** Called by screens that want to jump to another tab, e.g. "see all trips". */
    fun selectTab(itemId: Int) {
        binding.bottomNavigation.selectedItemId = itemId
    }

    // Tabs are hidden instead of replaced so each keeps its scroll position and data.
    private fun showTab(itemId: Int) {
        val target = tabs.firstOrNull { it.menuId == itemId } ?: return
        val manager = supportFragmentManager
        manager.popBackStackImmediate(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        val transaction = manager.beginTransaction()
        for (tab in tabs) {
            val fragment: Fragment? = manager.findFragmentByTag(tab.tag)
            when {
                tab == target && fragment == null -> transaction.add(R.id.fragment_container, tab.create(), tab.tag)
                tab == target -> transaction.show(fragment!!)
                fragment != null -> transaction.hide(fragment)
            }
        }
        transaction.commitNow()
    }

    private fun keepContentAboveNavigation() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.fragmentContainer) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            view.updatePadding(top = bars.top, bottom = binding.bottomNavigation.height.coerceAtLeast(bars.bottom))
            insets
        }
        binding.bottomNavigation.addOnLayoutChangeListener { _, _, top, _, bottom, _, oldTop, _, oldBottom ->
            if (bottom - top == oldBottom - oldTop) return@addOnLayoutChangeListener
            ViewCompat.requestApplyInsets(binding.fragmentContainer)
        }
    }

    private fun openDriveIfAsked(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_DRIVE, false) == true) {
            intent.removeExtra(EXTRA_OPEN_DRIVE)
            DriveActivity.open(this)
        }
    }

    private class Tab(val menuId: Int, val tag: String, val create: () -> Fragment)

    companion object {
        const val EXTRA_OPEN_DRIVE = "open_drive"
        private const val STATE_TAB = "selected_tab"
    }
}
