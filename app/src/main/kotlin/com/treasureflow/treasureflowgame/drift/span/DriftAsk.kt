package com.treasureflow.treasureflowgame.drift.span

import android.content.Context
import android.util.Log
import com.treasureflow.treasureflowgame.BuildConfig
import com.treasureflow.treasureflowgame.drift.brand.DriftMark
import com.treasureflow.treasureflowgame.drift.form.DriftNote
import com.treasureflow.treasureflowgame.drift.sieve.DriftHref
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLDecoder
import java.util.Locale

/** Single config POST. Device fields live in [decorate], not the router. */
class DriftAsk {

    suspend fun query(body: JSONObject): DriftNote = withContext(Dispatchers.IO) {
        val endpoint = DriftMark.configEndpoint
        if (endpoint.isEmpty()) return@withContext DriftNote.silence("no endpoint packed")
        val serialized = body.toString()
        debug { "request (${body.length()} fields): $serialized" }

        val request = Request.Builder()
            .url(endpoint)
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .post(serialized.toRequestBody(JSON))
            .build()

        val outcome = withTimeoutOrNull(DriftMark.GATE_TIMEOUT_MS) {
            runCatching {
                DriftMask.http.newCall(request).execute().use { resp ->
                    val payload = resp.body?.string().orEmpty()
                    debug { "response ${resp.code}: $payload" }
                    interpret(resp.code, payload).also {
                        debug { "verdict: allowed=${it.allowed} note=${it.note}" }
                    }
                }
            }.getOrElse { DriftNote.silence("io: ${it.message}") }
        }
        outcome ?: DriftNote.silence("timeout")
    }

    suspend fun decorate(
        body: JSONObject,
        ctx: Context,
        tracker: DriftTrack,
        forcedToken: String? = null,
    ) {
        body.put("af_id", tracker.deviceId().orEmpty())
        body.put("bundle_id", DriftMark.PACKAGE_ID)
        body.put("os", "Android")
        body.put("store_id", DriftMark.PACKAGE_ID)
        body.put("locale", localeTag())

        val vault = DriftKeep(ctx)
        val token = forcedToken?.takeIf { it.isNotEmpty() }
            ?: vault.readPushToken()
            ?: withTimeoutOrNull(DriftMark.TOKEN_WAIT_MS) { DriftBell.fetchToken() }
                ?.also(vault::writePushToken)
        val project = DriftMark.messagingProject
        if (!token.isNullOrEmpty() && project.isNotEmpty()) {
            body.put("push_token", token)
            body.put("firebase_project_id", project)
        }
        applyQa(body)
    }

    private fun interpret(code: Int, payload: String): DriftNote {
        if (code !in 200..299) return DriftNote.verdict("http $code")
        if (payload.isBlank()) return DriftNote.verdict("empty body")
        val parsed = DriftNote.parse(payload)
        if (!parsed.allowed || !parsed.hasLink) {
            return DriftNote.verdict(parsed.note ?: "ok=false")
        }
        if (!DriftHref.accepts(parsed.link)) {
            debug { "non-web destination dropped" }
            return DriftNote.verdict("destination rejected")
        }
        return parsed
    }

    private fun applyQa(body: JSONObject) {
        if (!BuildConfig.DEBUG) return
        val status = BuildConfig.FORCE_AF_STATUS
        if (status.isNotEmpty()) body.put("af_status", status)
        var injected = 0
        for (pair in BuildConfig.FORCE_PARAMS.split('&')) {
            val cut = pair.indexOf('=')
            if (cut <= 0) continue
            val key = pair.substring(0, cut).trim()
            if (key.isEmpty()) continue
            val value = runCatching {
                URLDecoder.decode(pair.substring(cut + 1), "UTF-8")
            }.getOrNull() ?: continue
            body.put(key, value)
            injected++
        }
        if (status.isNotEmpty() || injected > 0) {
            debug { "QA overrides: af_status=$status, $injected campaign fields" }
        }
    }

    private fun localeTag(): String {
        val tag = Locale.getDefault().toLanguageTag()
        if (tag.isEmpty() || tag == "und") return "en"
        return tag.replace('-', '_')
    }

    private inline fun debug(message: () -> String) {
        if (BuildConfig.DEBUG) Log.d(TAG, message())
    }

    private companion object {
        val JSON = "application/json; charset=utf-8".toMediaType()
        const val TAG = "DriftAsk"
    }
}
