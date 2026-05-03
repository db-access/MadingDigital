package com.example.madingdigital.data
import com.google.gson.annotations.SerializedName

data class CheckResponse(
    val registered: Boolean,
    val message: String?,
    val device: DeviceInfo?
)

data class DeviceInfo(
    val id: String,
    @SerializedName("device_name") val deviceName: String,
    val location: String,
    val ponpes: String?,
    @SerializedName("serial_number") val serialNumber: String?,
    @SerializedName("default_playlist_id") val defaultPlaylistId: String?
)

data class SyncResponse(
    val version: String,
    val device: DeviceInfo,
    val schedules: List<Schedule>,
    val playlists: List<Playlist>,
    val assets: List<Asset>
)

data class HeartbeatRequest(
    val ip: String
)
data class Schedule(
    val id: String,
    @SerializedName("playlist_id") val playlistId: String,
    val priority: Int,
    @SerializedName("valid_from_date") val validFromDate: String,
    @SerializedName("valid_until_date") val validUntilDate: String,
    @SerializedName("time_start") val timeStart: String,
    @SerializedName("time_end") val timeEnd: String,
    @SerializedName("days_of_week") val daysOfWeek: List<String>
    // Catatan: di JSON Anda ada yg int (1) dan string ("1"), Gson otomatis mengubah ke String jika diset String.
)

data class Playlist(
    val id: String,
    val name: String,
    val items: List<PlaylistItem>
)

data class PlaylistItem(
    @SerializedName("asset_id") val assetId: String,
    val order: Int,
    @SerializedName("duration_sec") val durationSec: Int
)

data class Asset(
    val id: String,
    val name: String,
    val type: String, // "video" atau "image"
    @SerializedName("file_url") val fileUrl: String,
    @SerializedName("hash_md5") val hashMd5: String,
    @SerializedName("size_bytes") val sizeBytes: Long
)