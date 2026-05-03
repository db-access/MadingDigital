package com.example.madingdigital.utils // Sesuaikan tulisan "com.example.madingdigital" dengan package Anda

import android.content.Context
import android.content.SharedPreferences

class PreferenceManager(context: Context) {
    private val prefs: SharedPreferences = context.getSharedPreferences("MadingPrefs", Context.MODE_PRIVATE)

    var hostUrl: String
        get() = prefs.getString("HOST_URL", "https://digisign.walibarokah.id/")!!
        set(value) = prefs.edit().putString("HOST_URL", value).apply()

    var serialNumber: String?
        get() = prefs.getString("SERIAL_NUMBER", null)
        set(value) = prefs.edit().putString("SERIAL_NUMBER", value).apply()

    var currentVersion: String
        get() = prefs.getString("CURRENT_VERSION", "")!!
        set(value) = prefs.edit().putString("CURRENT_VERSION", value).apply()
    var savedSyncData: String?
        get() = prefs.getString("SYNC_DATA", null)
        set(value) = prefs.edit().putString("SYNC_DATA", value).apply()

    fun generateAndSaveSN(): String {
        val allowedChars = ('A'..'Z') + ('0'..'9')
        val sn = (1..6)
            .map { allowedChars.random() }
            .joinToString("")
        serialNumber = sn
        return sn
    }
}