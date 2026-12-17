package com.euthopiar.core.network

import com.euthopiar.core.BuildConfig

internal object ClientPlatform {
    val TRAKT_CLIENT_ID get() = BuildConfig.TRAKT_CLIENT_ID
    val TRAKT_CLIENT_SECRET get() = BuildConfig.TRAKT_CLIENT_SECRET
    val SIMKL_CLIENT_ID get() = BuildConfig.SIMKL_CLIENT_ID
    val SUPABASE_URL get() = BuildConfig.SUPABASE_URL
    val SUPABASE_ANON_KEY get() = BuildConfig.SUPABASE_ANON_KEY

    fun http() = DohDns.createOkHttpClient()
    fun error(tag: String, message: String, exception: Throwable? = null) {
        android.util.Log.e(tag, message, exception)
    }
}
