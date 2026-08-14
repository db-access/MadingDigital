package com.example.madingdigital.api

import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.SecureRandom
import java.security.cert.X509Certificate
import javax.net.ssl.HostnameVerifier
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

object ApiClient {
    private var retrofit: Retrofit? = null

    val instance: ApiService
        get() {
            if (retrofit == null) {
                throw IllegalStateException("Base URL belum diatur! Pastikan updateBaseUrl() dipanggil.")
            }
            return retrofit!!.create(ApiService::class.java)
        }

    // Fungsi untuk membuat jalur koneksi yang "Bypass" SSL
    private fun getUnsafeOkHttpClient(): OkHttpClient {
        return try {
            val trustAllCerts = arrayOf<TrustManager>(
                object : X509TrustManager {
                    override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                    override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
                    override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
                }
            )

            val sslContext = SSLContext.getInstance("SSL")
            sslContext.init(null, trustAllCerts, SecureRandom())

            val sslSocketFactory = sslContext.socketFactory

            val builder = OkHttpClient.Builder()
            builder.sslSocketFactory(sslSocketFactory, trustAllCerts[0] as X509TrustManager)
            builder.hostnameVerifier(HostnameVerifier { _, _ -> true })

            builder.build()
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }

    fun updateBaseUrl(newUrl: String) {
        // Pasang Unsafe Client ke dalam Retrofit
        val client = getUnsafeOkHttpClient()

        retrofit = Retrofit.Builder()
            .baseUrl(newUrl)
            .client(client) // <-- Inject ke sini
            .addConverterFactory(GsonConverterFactory.create())
            .build()
    }
}