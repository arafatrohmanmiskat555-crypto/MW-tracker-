package com.mw.liveactivitytracker.data.firebase

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

object FirebaseAvailability {

    fun isConfigured(context: Context? = null): Boolean {
        return runCatching {
            if (context != null) {
                FirebaseApp.getApps(context).isNotEmpty()
            } else {
                FirebaseApp.getApps(FirebaseApp.getInstance().applicationContext).isNotEmpty()
            }
        }.getOrDefault(false)
    }

    fun authOrNull(): FirebaseAuth? = runCatching {
        FirebaseApp.getInstance()
        FirebaseAuth.getInstance()
    }.getOrNull()

    fun databaseOrNull(): FirebaseDatabase? = runCatching {
        FirebaseApp.getInstance()
        FirebaseDatabase.getInstance()
    }.getOrNull()
}
