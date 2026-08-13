package com.treasureflow.treasureflowgame.drift.span

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.treasureflow.treasureflowgame.drift.brand.DriftMark
import com.treasureflow.treasureflowgame.drift.form.DriftLane

/**
 * Persistence for the gray shell. URLs live in an encrypted store;
 * flags live in a plain file with opaque keys.
 *
 * [osGranted] is true ONLY on API 33+ with POST_NOTIFICATIONS held.
 * Below 33 the promo screen must still appear once.
 */
class DriftKeep(context: Context) {

    private val app = context.applicationContext

    private val plain: SharedPreferences =
        app.getSharedPreferences(PLAIN_FILE, Context.MODE_PRIVATE)

    private val sealed: SharedPreferences? = runCatching {
        val key = MasterKey.Builder(app)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            app,
            SECRET_FILE,
            key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }.getOrNull()

    private val scratch = HashMap<String, String?>()

    private fun readSealed(key: String): String? =
        sealed?.getString(key, null) ?: scratch[key]

    private fun writeSealed(key: String, value: String?) {
        val store = sealed
        if (store == null) {
            scratch[key] = value
            return
        }
        val editor = store.edit()
        if (value.isNullOrEmpty()) editor.remove(key) else editor.putString(key, value)
        editor.apply()
    }

    fun readLane(): DriftLane = DriftLane.fromWire(plain.getString(K_LANE, null))

    fun writeLane(lane: DriftLane) {
        plain.edit().putString(K_LANE, lane.wire).apply()
    }

    fun readCachedLink(): String? = readSealed(K_CACHED)

    fun writeCachedLink(link: String) = writeSealed(K_CACHED, link)

    fun readLinkTtl(): Long? =
        if (plain.contains(K_TTL)) plain.getLong(K_TTL, 0L) else null

    fun writeLinkTtl(unixSeconds: Long) {
        plain.edit().putLong(K_TTL, unixSeconds).apply()
    }

    fun hasUsableLink(): Boolean {
        if (readCachedLink().isNullOrEmpty()) return false
        val ttl = readLinkTtl() ?: return true
        return ttl == 0L || nowSeconds() < ttl
    }

    fun stashPushLink(link: String?) = writeSealed(K_PUSH, link)

    fun takePushLink(): String? {
        val link = readSealed(K_PUSH) ?: return null
        writeSealed(K_PUSH, null)
        return link.ifEmpty { null }
    }

    fun readPushToken(): String? = readSealed(K_TOKEN)

    fun writePushToken(token: String?) = writeSealed(K_TOKEN, token)

    fun isPushAllowed(): Boolean = plain.getBoolean(K_OK, false)

    fun markPushAllowed(value: Boolean) {
        plain.edit().putBoolean(K_OK, value).apply()
    }

    fun isPushBlockedByOs(): Boolean = plain.getBoolean(K_BLOCKED, false)

    fun markPushBlockedByOs() {
        plain.edit().putBoolean(K_BLOCKED, true).apply()
    }

    fun wasOsAsked(): Boolean = plain.getBoolean(K_ASKED, false)

    fun markOsAsked() {
        plain.edit().putBoolean(K_ASKED, true).apply()
    }

    fun armInviteCooldown() {
        plain.edit()
            .putLong(K_SNOOZE, nowSeconds() + DriftMark.INVITE_COOLDOWN_SECONDS)
            .apply()
    }

    fun shouldOfferInvite(host: Activity): Boolean {
        if (isPushAllowed() || isPushBlockedByOs()) return false
        if (osGranted()) {
            markPushAllowed(true)
            return false
        }
        if (osRefusedForGood(host)) {
            markPushBlockedByOs()
            return false
        }
        val until = if (plain.contains(K_SNOOZE)) plain.getLong(K_SNOOZE, 0L) else 0L
        return nowSeconds() >= until
    }

    /** True only when API 33+ AND the runtime permission is held. */
    fun osGranted(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(app, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED

    private fun osRefusedForGood(host: Activity): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            wasOsAsked() &&
                !host.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            !NotificationManagerCompat.from(host).areNotificationsEnabled()
        }

    private fun nowSeconds(): Long = System.currentTimeMillis() / 1000L

    private companion object {
        const val PLAIN_FILE = "tide_plain_box"
        const val SECRET_FILE = "tide_sealed_box"
        const val K_LANE = "lane_pref_v2"
        const val K_CACHED = "href_blob"
        const val K_TTL = "href_ttl"
        const val K_PUSH = "one_shot_href"
        const val K_TOKEN = "chime_id"
        const val K_SNOOZE = "ping_after"
        const val K_OK = "chime_ok"
        const val K_BLOCKED = "chime_blocked"
        const val K_ASKED = "chime_asked"
    }
}
