package com.example.madingdigital // JANGAN LUPA: Ganti sesuai nama package Anda jika berbeda

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.madingdigital.api.ApiClient // Sesuaikan package
import com.example.madingdigital.utils.PreferenceManager // Sesuaikan package
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import android.net.Uri
import android.widget.ImageView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.bumptech.glide.Glide
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.Job
import java.net.NetworkInterface
import java.util.Collections
import androidx.appcompat.app.AlertDialog
import android.widget.EditText
import android.widget.LinearLayout
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.SecureRandom
import java.security.cert.X509Certificate

@SuppressLint("SetTextI18n") // Baris ini berfungsi untuk membungkam peringatan tentang teks/string
class MainActivity : AppCompatActivity() {

    private lateinit var prefManager: PreferenceManager
    private lateinit var tvStatus: TextView
    private lateinit var tvSerialNumber: TextView
    private lateinit var layoutStatus: View
    private lateinit var btnConfig: View

    // --- VARIABEL PEMUTAR MEDIA ---
    private var exoPlayer: ExoPlayer? = null
    private var playerView: PlayerView? = null
    private var imageView: ImageView? = null

    private lateinit var assetsDirectory: File
    private var currentPlaylistItems: List<com.example.madingdigital.data.PlaylistItem> = emptyList()
    private var currentItemIndex = 0
    private var playbackJob: Job? = null
    private var isBackgroundSyncRunning = false // TAMBAHKAN INI

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // --- CARA BARU UNTUK FULL SCREEN (Menggantikan cara yang deprecated) ---
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
        // ------------------------------------------------------------------------

        setContentView(R.layout.activity_main)
        // 1. Baca XML (SharedPreferences) saat aplikasi baru hidup
        prefManager = PreferenceManager(this)

        // 2. LANGSUNG SUNTIKKAN URL KE MESIN API
        // Ini memastikan setiap kali aplikasi baru jalan/boot,
        // mesin API selalu menggunakan domain terakhir yang disimpan.
        com.example.madingdigital.api.ApiClient.updateBaseUrl(prefManager.hostUrl)
        tvStatus = findViewById(R.id.tvStatus)
        tvSerialNumber = findViewById(R.id.tvSerialNumber)
        layoutStatus = findViewById(R.id.layoutStatus) // TAMBAHKAN INI
        btnConfig = findViewById(R.id.btnConfig)

        // --- SETUP PLAYER & DIREKTORI ---
        playerView = findViewById(R.id.playerView)
        imageView = findViewById(R.id.imageView)
        exoPlayer = ExoPlayer.Builder(this).build()
        playerView?.player = exoPlayer

        assetsDirectory = File(filesDir, "mading_assets")
        // --------------------------------
        btnConfig.setOnClickListener {
            showConfigDialog() // Sekarang ini akan terbaca
        }

        var sn = prefManager.serialNumber
        if (sn == null) {
            sn = prefManager.generateAndSaveSN()
        }
        tvSerialNumber.text = "SN: $sn"

        startCheckingDevice(sn)
    }


    private fun showConfigDialog() {
        val context = this
        val builder = AlertDialog.Builder(context, android.R.style.Theme_DeviceDefault_Light_Dialog_Alert) // Tema terang yang lebih bersih
        builder.setTitle("⚙️ Konfigurasi Host")

        val input = EditText(context)
        input.hint = "https://domain.id/"
        input.setText(prefManager.hostUrl)
        input.setSingleLine()
        // --- MENGUBAH WARNA TEKS MENJADI HITAM ---
        input.setTextColor(android.graphics.Color.BLACK)
        // Mengubah warna hint (petunjuk teks) menjadi abu-abu gelap
        input.setHintTextColor(android.graphics.Color.DKGRAY)
        input.backgroundTintList = android.content.res.ColorStateList.valueOf(android.graphics.Color.GRAY)

        // Membuat container agar input text punya jarak/margin yang bagus
        val container = LinearLayout(context)
        val params = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        params.setMargins(60, 20, 60, 0)
        input.layoutParams = params
        container.addView(input)

        builder.setView(container)

        builder.setPositiveButton("Simpan") { dialog, _ ->
            val newHost = input.text.toString().trim()
            if (newHost.isNotEmpty()) {
                prefManager.hostUrl = if (newHost.endsWith("/")) newHost else "$newHost/"
                com.example.madingdigital.api.ApiClient.updateBaseUrl(prefManager.hostUrl)
                Toast.makeText(context, "Host diperbarui! Me-restart...", Toast.LENGTH_SHORT).show()
                recreate()
            }
            dialog.dismiss()
        }

        builder.setNegativeButton("Batal") { dialog, _ -> dialog.cancel() }
        builder.show()
    }
    private fun startCheckingDevice(serialNumber: String) {
        lifecycleScope.launch {
            var isRegistered = false

            while (!isRegistered) {
                try {
//                    tvStatus.text = "Memeriksa Serial Number:\n$serialNumber\n\nMenunggu Koneksi Server..."
                    tvStatus.text = "Menunggu Koneksi Server..."
                    val response = ApiClient.instance.checkDevice(serialNumber)
                    // --- UBAH BARIS LOG INI ---
                    Log.d("MadingAPI", "Mencoba nembak URL: ${response.raw().request().url()}")
                    Log.d("MadingAPI", "Hasil Response Code: ${response.code()}")

                    if (response.isSuccessful && response.body() != null) {
                        val checkData = response.body()!!

                        if (checkData.registered) {
                            isRegistered = true
                            tvStatus.text = "Berhasil Terdaftar!\nLokasi: ${checkData.device?.ponpes ?: "Tidak diketahui"}"

                            delay(2000)
                            startSyncProcess(serialNumber)
                        } else {
                            tvStatus.text = "Status: ${checkData.message}"
                        }
                    } else {
                        tvStatus.text = "Perangkat Belum Terdaftar"
                    }
                } catch (e: Exception) {
                    Log.e("MadingAPI", "Error: ${e.message}")
                    tvStatus.text = "Koneksi Terputus. Mencoba Lagi..."
                }

                if (!isRegistered) {
                    delay(5000) // Tunggu 5 detik sebelum cek lagi
                }
            }
        }
    }

    private fun startSyncProcess(serialNumber: String) {
        lifecycleScope.launch {
            try {
                tvStatus.text = "Memulai Sinkronisasi Data..."

                // Ambil versi terakhir yang tersimpan di HP (Kosong jika baru pertama kali)
                val currentVersion = prefManager.currentVersion

                // Panggil API Sync
                val response = ApiClient.instance.syncDevice(serialNumber, currentVersion)

                if (response.code() == 304) {
                    // HTTP 304: Tidak ada perubahan data di server
                    tvStatus.text = "Data Jadwal Sudah Versi Terbaru.\nMempersiapkan Aset..."
                    delay(1500)

                    // Lanjut ke proses cek/download file
                    processDownloadedJson()

                } else if (response.isSuccessful && response.body() != null) {
                    // HTTP 200: Ada data JSON baru dari server
                    val syncData = response.body()!!

                    // Simpan versi terbaru
                    prefManager.currentVersion = syncData.version

                    // Ubah object data kembali menjadi String JSON utuh untuk disimpan di HP
                    val gson = com.google.gson.Gson()
                    val jsonString = gson.toJson(syncData)
                    prefManager.savedSyncData = jsonString

                    tvStatus.text = "Berhasil Update Jadwal Baru!\nVersi: ${syncData.version}"
                    delay(1500)

                    // Lanjut ke proses cek/download file
                    processDownloadedJson()

                } else {
                    // Response error selain 200 dan 304
                    tvStatus.text = "Gagal Sinkronisasi (Error: ${response.code()}).\nMencoba lagi..."
                    delay(5000)
                    startSyncProcess(serialNumber) // Ulangi proses
                }

            } catch (e: Exception) {
                Log.e("MadingAPI", "Sync Error: ${e.message}")

                // Jika tidak ada internet, tapi kita sudah punya data lokal, langsung jalankan yang lokal
                if (prefManager.savedSyncData != null) {
                    tvStatus.text = "Koneksi Terputus.\nMenggunakan Jadwal Offline..."
                    delay(2000)
                    processDownloadedJson()
                } else {
                    tvStatus.text = "Koneksi Terputus Saat Sinkronisasi.\nMencoba Lagi..."
                    delay(5000)
                    startSyncProcess(serialNumber) // Ulangi proses
                }
            }
        }
    }

    private fun getDeviceIPAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            for (intf in Collections.list(interfaces)) {
                val addrs = Collections.list(intf.inetAddresses)
                for (addr in addrs) {
                    if (!addr.isLoopbackAddress) {
                        val sAddr = addr.hostAddress
                        val isIPv4 = sAddr.indexOf(':') < 0
                        if (isIPv4) return sAddr
                    }
                }
            }
        } catch (e: Exception) {
            Log.e("MadingAPI", "Gagal mengambil IP: ${e.message}")
        }
        return "0.0.0.0"
    }
    // --- 5. BACKGROUND SYNC & HEARTBEAT ---
    private fun startBackgroundSync(serialNumber: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            while (true) {
                // Tunggu 60.000 milidetik (60 detik / 1 menit)
                delay(10000)

                try {

                    val currentIp = getDeviceIPAddress()
                    Log.d("MadingAPI", "Mengirim Heartbeat (POST) dengan IP: $currentIp")

                    // Buat objek request body
                    val heartbeatBody = com.example.madingdigital.data.HeartbeatRequest(ip = currentIp)

                    // Kirim ke server


                    Log.d("MadingAPI", "Mengirim Heartbeat (POST) ke Server...")                    // 1. Kirim /check ke server agar di web admin terlihat "Online"
                    val heartbeatResponse = ApiClient.instance.sendHeartbeat(serialNumber, heartbeatBody)

                    Log.d("MadingAPI", "Status Heartbeat: ${heartbeatResponse.code()}")
                    // 2. Cek /sync ke server
                    val currentVersion = prefManager.currentVersion
                    val response = ApiClient.instance.syncDevice(serialNumber, currentVersion)

                    // Jika server membalas 200 OK (Ada JSON jadwal/aset baru)
                    if (response.isSuccessful && response.body() != null && response.code() != 304) {
                        val syncData = response.body()!!
                        Log.d("MadingAPI", "Background Task: Ada Jadwal Baru! Versi: ${syncData.version}")

                        // 1. Simpan data baru
                        prefManager.currentVersion = syncData.version
                        prefManager.savedSyncData = com.google.gson.Gson().toJson(syncData)

                        // 2. Jalankan proses download & cleanup di background
                        // Kita panggil kembali processDownloadedJson() agar dia mendownload aset baru
                        // dan otomatis memanggil cleanupOldAssets()
                        withContext(Dispatchers.Main) {
                            processDownloadedJson()
                        }
                    } else if (response.code() == 304) {
                        Log.d("MadingAPI", "Background Task: Jadwal masih sama (304).")
                    }

                } catch (e: Exception) {
                    Log.e("MadingAPI", "Background Task Error: Koneksi terputus sesaat.")
                }
            }
        }
    }

    private fun processDownloadedJson() {
        val savedJson = prefManager.savedSyncData
        if (savedJson != null) {
            val gson = com.google.gson.Gson()
            val syncData = gson.fromJson(savedJson, com.example.madingdigital.data.SyncResponse::class.java)

            // Pindah ke background thread (Dispatchers.IO) karena kita akan melakukan download & baca tulis file
            lifecycleScope.launch(Dispatchers.IO) {

                // Buat folder khusus di dalam HP untuk menyimpan aset mading
                val assetsDir = File(filesDir, "mading_assets")
                if (!assetsDir.exists()) {
                    assetsDir.mkdirs()
                }
                // Panggil pembersihan file lama
                cleanupOldAssets(syncData)
                var allDownloadsSuccessful = true

                // Looping semua aset yang ada di JSON
                for ((index, asset) in syncData.assets.withIndex()) {

                    // Update teks di layar (harus kembali ke Main thread)
                    withContext(Dispatchers.Main) {
                        tvStatus.text = "Mengecek Aset ${index + 1} dari ${syncData.assets.size}...\n${asset.name}"
                    }

                    // Ambil nama file dari URL (misal: 01KQCSW87TQT40ZGVG394WDMWS.mov)
                    val fileName = asset.fileUrl.substringAfterLast("/")
                    val localFile = File(assetsDir, fileName)

                    // Cek MD5 file lokal jika sudah ada
                    val localMd5 = if (localFile.exists()) calculateMD5(localFile) else ""

                    // Bandingkan MD5 (abaikan huruf besar/kecil)
                    if (!localMd5.equals(asset.hashMd5, ignoreCase = true)) {

                        withContext(Dispatchers.Main) {
                            tvStatus.text = "Mendownload ${index + 1}/${syncData.assets.size}...\n${asset.name}"
                        }

                        // Proses Download
                        val isSuccess = downloadFile(asset.fileUrl, localFile)
                        if (!isSuccess) {
                            allDownloadsSuccessful = false
                        }
                    }
                }

                // Cek hasil akhir
                withContext(Dispatchers.Main) {
                    if (allDownloadsSuccessful) {
                        tvStatus.text = "Semua Aset Siap!\nMemulai Mading..."
                        delay(1000)

                        // Sembunyikan teks, kita siap putar media!
                        layoutStatus.visibility = View.GONE
                        startMadingPlayer(syncData)

                    } else {
                        tvStatus.text = "Beberapa Aset Gagal didownload.\nMencoba Ulang..."
                        delay(5000)
                        processDownloadedJson() // Coba lagi
                    }
                }
            }
        } else {
            tvStatus.text = "Data Lokal Kosong, Tidak Bisa Memulai Mading."
        }
    }

    // --- FUNGSI PEMBANTU: Menghitung MD5 File ---
    private fun calculateMD5(file: File): String {
        try {
            val digest = MessageDigest.getInstance("MD5")
            file.inputStream().use { fis ->
                val buffer = ByteArray(8192)
                var read: Int
                while (fis.read(buffer).also { read = it } > 0) {
                    digest.update(buffer, 0, read)
                }
            }
            // Ubah byte array jadi string hex (format a-f, 0-9)
            return digest.digest().joinToString("") { "%02x".format(it) }
        } catch (e: Exception) {
            Log.e("MadingAPI", "Error MD5: ${e.message}")
            return ""
        }
    }

    // --- FUNGSI PEMBANTU: Download File Sederhana ---
    private fun downloadFile(fileUrl: String, destination: File): Boolean {
        return try {
            // --- 1. TAMBAHKAN BLOK INI UNTUK BYPASS SSL SAAT DOWNLOAD ---
            val trustAllCerts = arrayOf<TrustManager>(object : X509TrustManager {
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
            })
            val sslContext = SSLContext.getInstance("SSL")
            sslContext.init(null, trustAllCerts, SecureRandom())

            // Paksa semua koneksi bawaan Android untuk menerima SSL ini
            HttpsURLConnection.setDefaultSSLSocketFactory(sslContext.socketFactory)
            HttpsURLConnection.setDefaultHostnameVerifier { _, _ -> true }
            // -------------------------------------------------------------

            // 2. Lanjut proses download seperti biasa
            val url = URL(fileUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connect()

            if (connection.responseCode == HttpURLConnection.HTTP_OK) {
                connection.inputStream.use { input ->
                    FileOutputStream(destination).use { output ->
                        input.copyTo(output)
                    }
                }
                true // Berhasil
            } else {
                Log.e("MadingAPI", "Download gagal, response: ${connection.responseCode}")
                false
            }
        } catch (e: Exception) {
            Log.e("MadingAPI", "Error Download: ${e.message}")
            if (destination.exists()) destination.delete()
            false
        }
    }
    private fun cleanupOldAssets(syncData: com.example.madingdigital.data.SyncResponse) {
        val assetsDir = File(filesDir, "mading_assets")
        if (!assetsDir.exists()) return

        // Ambil daftar nama file yang ada di JSON terbaru
        val currentAssetFiles = syncData.assets.map { it.fileUrl.substringAfterLast("/") }

        // Cek semua file yang ada di folder mading_assets
        val localFiles = assetsDir.listFiles()
        localFiles?.forEach { file ->
            if (file.name !in currentAssetFiles) {
                if (file.delete()) {
                    Log.d("MadingAPI", "Pembersihan: Berhasil menghapus file lama ${file.name}")
                }
            }
        }
    }

    // --- FUNGSI UTAMA: Menjalankan Mading ---
    // --- 1. MENJALANKAN MADING ---
    private fun startMadingPlayer(syncData: com.example.madingdigital.data.SyncResponse) {
        val sn = prefManager.serialNumber
        // Hanya jalankan background sync jika belum pernah dijalankan
        if (sn != null && !isBackgroundSyncRunning) {
            isBackgroundSyncRunning = true
            startBackgroundSync(sn)
        }
        val activePlaylistId = getActivePlaylistId(syncData)
        val playlist = syncData.playlists.find { it.id == activePlaylistId }

        if (playlist != null && playlist.items.isNotEmpty()) {
            // Urutkan item berdasarkan "order" dari kecil ke besar
            currentPlaylistItems = playlist.items.sortedBy { it.order }
            currentItemIndex = 0

            // Sembunyikan teks loading
            layoutStatus.animate()
                .alpha(0f)
                .setDuration(500)
                .withEndAction {
                    layoutStatus.visibility = View.GONE
                    layoutStatus.alpha = 1f // Kembalikan alpha untuk penggunaan berikutnya
                }
                .start()

            // Mulai putar item pertama
            playCurrentItem(syncData)
        } else {
            layoutStatus.visibility = View.VISIBLE
            tvStatus.text = "Tidak Ada Playlist Yang Aktif Saat Ini."
        }
    }

    // --- 2. MEMUTAR MEDIA SAAT INI ---
    private fun playCurrentItem(syncData: com.example.madingdigital.data.SyncResponse) {
        if (currentPlaylistItems.isEmpty()) return

        val item = currentPlaylistItems[currentItemIndex]
        val asset = syncData.assets.find { it.id == item.assetId }

        // Jika asset tidak ada di JSON atau file tidak ada di HP, lewati ke file berikutnya
        if (asset == null) {
            playNext(syncData)
            return
        }
        val file = File(assetsDirectory, asset.fileUrl.substringAfterLast("/"))
        if (!file.exists()) {
            playNext(syncData)
            return
        }

        // Hentikan pemutaran media sebelumnya
        exoPlayer?.stop()
        playbackJob?.cancel()

        // MAIN VIDEO
        if (asset.type == "video") {
            imageView?.visibility = View.GONE
            playerView?.visibility = View.VISIBLE

            val mediaItem = MediaItem.fromUri(Uri.fromFile(file))
            exoPlayer?.setMediaItem(mediaItem)
            exoPlayer?.prepare()
            exoPlayer?.play()

            // Pasang pendengar: Jika video selesai, lanjut ke berikutnya
            exoPlayer?.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (playbackState == Player.STATE_ENDED) {
                        exoPlayer?.removeListener(this)
                        playNext(syncData)
                    }
                }
            })
        }
        // MAIN GAMBAR
        else if (asset.type == "image") {
            playerView?.visibility = View.GONE
            imageView?.visibility = View.VISIBLE

            // Tampilkan gambar dengan Glide
            Glide.with(this).load(file).into(imageView!!)

            // Hitung mundur durasi menggunakan Coroutine
            playbackJob = lifecycleScope.launch {
                delay(item.durationSec * 1000L) // Ubah detik ke millisecond
                playNext(syncData)
            }
        }
    }

    // --- 3. LANJUT KE MEDIA BERIKUTNYA ---
    private fun playNext(syncData: com.example.madingdigital.data.SyncResponse) {
        currentItemIndex++

        // Jika sudah mencapai akhir daftar playlist
        if (currentItemIndex >= currentPlaylistItems.size) {
            currentItemIndex = 0 // Kembali ke awal

            // CEK ULANG JADWAL! Siapa tahu saat video selesai, jam sudah berubah
            val newPlaylistId = getActivePlaylistId(syncData)
            val newPlaylist = syncData.playlists.find { it.id == newPlaylistId }
            if (newPlaylist != null) {
                currentPlaylistItems = newPlaylist.items.sortedBy { it.order }
            }
        }

        // Putar lagi
        playCurrentItem(syncData)
    }

    // --- 4. LOGIKA PENCARIAN JADWAL (CERDAS) ---
    private fun getActivePlaylistId(syncData: com.example.madingdigital.data.SyncResponse): String? {
        val now = Calendar.getInstance()
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        val currentDateStr = dateFormat.format(now.time)
        val currentTimeStr = timeFormat.format(now.time)

        // Konversi Hari Java ke Format JSON (Asumsi JSON 1=Senin ... 7=Minggu)
        var currentDayOfWeek = now.get(Calendar.DAY_OF_WEEK) - 1
        if (currentDayOfWeek == 0) currentDayOfWeek = 7

        // Saring jadwal yang valid sesuai Waktu Sekarang
        val validSchedules = syncData.schedules.filter { schedule ->

            val isDateValid = currentDateStr >= schedule.validFromDate && currentDateStr <= schedule.validUntilDate

            // `daysOfWeek` di JSON Anda ada yang angka (1) ada yang teks ("1"), jadi kita ubah semua ke String untuk dicocokkan
            val isDayValid = schedule.daysOfWeek.any { it.toString() == currentDayOfWeek.toString() }

            // Menangani kasus waktu lewati tengah malam (contoh: 23:00 ke 06:00)
            val isTimeValid = if (schedule.timeStart <= schedule.timeEnd) {
                currentTimeStr >= schedule.timeStart && currentTimeStr <= schedule.timeEnd
            } else {
                currentTimeStr >= schedule.timeStart || currentTimeStr <= schedule.timeEnd
            }

            isDateValid && isDayValid && isTimeValid
        }

        // Jika ada banyak jadwal bertabrakan, ambil yang "priority"-nya paling besar
        val highestSchedule = validSchedules.maxByOrNull { it.priority }

        // Jika ketemu jadwal, pakai playlist_id-nya. Kalau tidak ada, pakai default_playlist_id
        return highestSchedule?.playlistId ?: syncData.device.defaultPlaylistId
    }

    // --- BERSIHKAN MEMORI SAAT APLIKASI DITUTUP ---
    override fun onDestroy() {
        super.onDestroy()
        exoPlayer?.release()
    }
}