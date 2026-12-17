package com.euthopiar.core.network

import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

internal object ClientPlatform {
    val TRAKT_CLIENT_ID get() = System.getenv("TRAKT_CLIENT_ID").orEmpty()
    const val TRAKT_CLIENT_SECRET = ""
    val SIMKL_CLIENT_ID get() = System.getenv("SIMKL_CLIENT_ID").orEmpty()
    val SUPABASE_URL get() = System.getenv("SUPABASE_URL").orEmpty()
    val SUPABASE_ANON_KEY get() = System.getenv("SUPABASE_ANON_KEY").orEmpty()

    private val client = OkHttpClient.Builder().callTimeout(30, TimeUnit.SECONDS).followSslRedirects(false).build()
    fun http() = client

    fun error(tag: String, message: String, exception: Throwable? = null) {
        val status = Regex("\\[(\\d{3})]").find(message)?.groupValues?.get(1)
        System.err.println("event=sync_error component=$tag status=$status cause=${exception?.javaClass?.simpleName}")
    }
}
