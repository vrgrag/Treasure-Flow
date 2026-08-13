package com.treasureflow.treasureflowgame.drift.span

import android.os.Build
import com.treasureflow.treasureflowgame.drift.xor.DriftPacked
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Forged Chrome UA shared by OkHttp and the WebView. No appid/appname suffix. */
object DriftMask {

    val value: String by lazy(::compose)

    val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(11, TimeUnit.SECONDS)
            .readTimeout(16, TimeUnit.SECONDS)
            .callTimeout(22, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request: Request = chain.request()
                chain.proceed(
                    if (request.header("User-Agent") == null) {
                        request.newBuilder().header("User-Agent", value).build()
                    } else {
                        request
                    },
                )
            }
            .build()
    }

    private fun compose(): String {
        val chrome = DriftPacked.chromeVersion().ifEmpty { "149.0.7618.84" }
        val webkit = DriftPacked.webkitVersion().ifEmpty { "537.36" }
        val release = Build.VERSION.RELEASE ?: "14"
        val manufacturer = (Build.MANUFACTURER ?: "Google").replaceFirstChar { it.uppercaseChar() }
        val model = Build.MODEL ?: "Pixel 8"
        val buildTag = (Build.ID ?: "AP2A").take(20)
        return "Mozilla/5.0 (Linux; Android $release; $manufacturer $model Build/$buildTag) " +
            "AppleWebKit/$webkit (KHTML, like Gecko) " +
            "Chrome/$chrome Mobile Safari/$webkit"
    }
}
