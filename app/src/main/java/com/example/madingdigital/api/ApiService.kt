package com.example.madingdigital.api

import com.example.madingdigital.data.CheckResponse
import com.example.madingdigital.data.SyncResponse
import com.example.madingdigital.data.HeartbeatRequest
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Body
import retrofit2.http.Path
import retrofit2.http.Query

interface ApiService {
    @GET("api/devices/{serial_number}/check")
    suspend fun checkDevice(
        @Path("serial_number") serialNumber: String
    ): Response<CheckResponse>

    @POST("api/devices/{serial_number}/heartbeat")
    suspend fun sendHeartbeat(
        @Path("serial_number") serialNumber: String,
        @Body body: HeartbeatRequest
    ): Response<Void>


    @GET("api/devices/{serial_number}/sync")
    suspend fun syncDevice(
        @Path("serial_number") serialNumber: String,
        @Query("current_version") currentVersion: String? // <-- Ini otomatis jadi ?current_version=
    ): Response<SyncResponse>
}