package com.metrolist.shared.network

import okhttp3.Interceptor
import okhttp3.OkHttpClient

object AndroidNetworkInspector {
    @Volatile
    private var interceptor: Interceptor? = null

    fun install(interceptor: Interceptor) {
        this.interceptor = interceptor
    }

    fun configure(builder: OkHttpClient.Builder) {
        interceptor?.let(builder::addInterceptor)
    }
}
