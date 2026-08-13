package com.treasureflow.treasureflowgame.drift.span

import android.app.Activity
import android.content.Context
import android.util.Log
import com.appsflyer.AppsFlyerConversionListener
import com.appsflyer.AppsFlyerLib
import com.appsflyer.deeplink.DeepLinkListener
import com.appsflyer.deeplink.DeepLinkResult
import com.treasureflow.treasureflowgame.BuildConfig
import com.treasureflow.treasureflowgame.drift.brand.DriftMark
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import java.util.concurrent.atomic.AtomicBoolean

/**
 * AppsFlyer split: [prime] in Application (no network), [ignite]
 * only after connectivity. No GCD v4.0 recheck.
 */
class DriftTrack(private val ctx: Context) {

    private val primed = AtomicBoolean(false)
    private val started = AtomicBoolean(false)

    @Volatile private var conversion = CompletableDeferred<Map<String, Any?>>()
    @Volatile private var settled: Map<String, Any?>? = null
    @Volatile private var retraced = false

    private val deepBag = linkedMapOf<String, Any?>()
    private val deepWait = CompletableDeferred<Unit>()

    fun prime() {
        if (!primed.compareAndSet(false, true)) return
        val key = DriftMark.attributionKey
        if (key.isEmpty()) {
            warn("no attribution key packed")
            resolveEmpty()
            return
        }
        val wired = runCatching {
            val af = AppsFlyerLib.getInstance()
            af.setDebugLog(BuildConfig.DEBUG)
            af.subscribeForDeepLink(deepListener)
            af.init(key, conversionListener, ctx.applicationContext)
        }
        if (wired.isFailure) {
            warn("SDK refused init: ${wired.exceptionOrNull()?.message}")
            resolveEmpty()
        }
    }

    fun ignite(host: Activity) {
        prime()
        if (DriftMark.attributionKey.isEmpty()) return
        if (!started.compareAndSet(false, true)) return
        val lit = runCatching { AppsFlyerLib.getInstance().start(host) }
        if (lit.isFailure) {
            warn("SDK refused start: ${lit.exceptionOrNull()?.message}")
            resolveEmpty()
        }
    }

    fun retrace(host: Activity) {
        if (!started.get()) {
            ignite(host)
            return
        }
        val last = settled ?: return
        if (last.isNotEmpty()) return
        settled = null
        retraced = true
        conversion = CompletableDeferred()
        runCatching { AppsFlyerLib.getInstance().start(host) }
        info("attribution re-asked")
    }

    suspend fun collectBody(firstLaunch: Boolean): JSONObject = coroutineScope {
        val budget = when {
            retraced -> DriftMark.ATTRIBUTION_TIMEOUT_MS_RETRACE
            firstLaunch -> DriftMark.ATTRIBUTION_TIMEOUT_MS
            else -> DriftMark.ATTRIBUTION_TIMEOUT_MS_RESUME
        }
        val linkWait = async {
            withTimeoutOrNull(DriftMark.DEEP_LINK_TIMEOUT_MS) { deepWait.await() }
        }
        val dataWait = async {
            withTimeoutOrNull(budget) { conversion.await() } ?: emptyMap()
        }
        linkWait.await()
        val install = dataWait.await()
        JSONObject().apply {
            install.forEach { (k, v) -> if (v != null) put(k, v.toString()) }
            deepBag.forEach { (k, v) -> if (v != null && !has(k)) put(k, v.toString()) }
        }
    }

    fun hasAttributionData(): Boolean = settled?.isNotEmpty() == true

    fun deviceId(): String? = runCatching {
        AppsFlyerLib.getInstance().getAppsFlyerUID(ctx)
    }.getOrNull()

    private val conversionListener = object : AppsFlyerConversionListener {
        override fun onConversionDataSuccess(data: MutableMap<String, Any>?) {
            val payload: Map<String, Any?> = data.orEmpty().toMap()
            info("conversion arrived, af_status=${payload["af_status"]}")
            settle(payload)
        }

        override fun onConversionDataFail(err: String?) {
            warn("conversion failed: $err")
            settle(emptyMap())
        }

        override fun onAppOpenAttribution(map: MutableMap<String, String>?) {
            map?.forEach { (k, v) -> deepBag[k] = v }
        }

        override fun onAttributionFailure(err: String?) {
            warn("open attribution failed: $err")
        }
    }

    private val deepListener = DeepLinkListener { result ->
        if (result.status != DeepLinkResult.Status.FOUND) {
            if (!deepWait.isCompleted) deepWait.complete(Unit)
            return@DeepLinkListener
        }
        runCatching {
            val click = result.deepLink.clickEvent
            click.keys().forEach { key -> deepBag[key] = click.opt(key) }
        }
        if (!deepWait.isCompleted) deepWait.complete(Unit)
    }

    private fun settle(data: Map<String, Any?>) {
        settled = data
        if (!conversion.isCompleted) conversion.complete(data)
    }

    private fun resolveEmpty() {
        settle(emptyMap())
        if (!deepWait.isCompleted) deepWait.complete(Unit)
    }

    private fun info(message: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, message)
    }

    private fun warn(message: String) {
        if (BuildConfig.DEBUG) Log.w(TAG, message)
    }

    private companion object {
        const val TAG = "DriftTrack"
    }
}
