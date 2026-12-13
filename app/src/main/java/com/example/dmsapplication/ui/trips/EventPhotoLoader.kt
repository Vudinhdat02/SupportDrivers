// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.ui.trips

import android.widget.ImageView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.load.model.LazyHeaders
import com.example.dmsapplication.R
import com.example.dmsapplication.data.model.DriverStats
import com.google.firebase.auth.FirebaseAuth
import java.io.File

/** Shows the phone copy of an event photo if there is one, otherwise the server copy. */
object EventPhotoLoader {
    fun load(view: ImageView, event: DriverStats) {
        Glide.with(view).clear(view)
        view.setImageResource(R.drawable.ic_photo)
        when {
            event.localImagePath.isNotEmpty() && File(event.localImagePath).exists() -> show(view, File(event.localImagePath))
            event.cloudImageUrl.contains("/api/images/") -> loadFromServer(view, event)
            event.cloudImageUrl.isNotEmpty() -> show(view, event.cloudImageUrl)
        }
    }

    // Server photos are private, so the request carries the signed-in user's token.
    private fun loadFromServer(view: ImageView, event: DriverStats) {
        val user = FirebaseAuth.getInstance().currentUser ?: return
        view.tag = event.timestamp
        user.getIdToken(false).addOnSuccessListener { result ->
            val token = result.token ?: return@addOnSuccessListener
            if (view.tag != event.timestamp) return@addOnSuccessListener
            val url = GlideUrl(event.cloudImageUrl, LazyHeaders.Builder().addHeader("Authorization", "Bearer $token").build())
            show(view, url)
        }
    }

    private fun show(view: ImageView, source: Any) {
        Glide.with(view).load(source).centerCrop()
            .placeholder(R.drawable.ic_photo)
            .error(R.drawable.ic_photo)
            .into(view)
    }
}
