// SPDX-License-Identifier: Apache-2.0
// Copyright 2026 Vudinhdat02

package com.example.dmsapplication.photos

enum class PhotoStorage(val key: String) {
    PHONE_ONLY("phone"),
    SERVER_ONLY("server"),
    PHONE_AND_SERVER("both");

    val keepsLocalCopy: Boolean get() = this != SERVER_ONLY
    val uploads: Boolean get() = this != PHONE_ONLY

    companion object {
        fun fromKey(key: String?): PhotoStorage = entries.firstOrNull { it.key == key } ?: SERVER_ONLY
    }
}
