package com.example.madingdigital.api

import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

object ApiClient {
    private var retrofit: Retrofit? = null

    // Fungsi untuk mendapatkan instance yang URL-nya bisa berubah
    val instance: ApiService
        get() {
            if (retrofit == null) {
                // Jika retrofit belum disuntik URL, cegah aplikasi berjalan
                // agar kita tahu jika ada urutan kode yang salah di MainActivity
                throw IllegalStateException("Base URL belum diatur! Pastikan updateBaseUrl() dipanggil di onCreate.")
            }
            return retrofit!!.create(ApiService::class.java)
        }

    fun updateBaseUrl(newUrl: String) {
        retrofit = Retrofit.Builder()
            .baseUrl(newUrl)
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}