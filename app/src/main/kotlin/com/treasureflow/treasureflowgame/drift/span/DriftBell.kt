package com.treasureflow.treasureflowgame.drift.span

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.treasureflow.treasureflowgame.BuildConfig
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.drift.DriftHubActivity
import com.treasureflow.treasureflowgame.drift.DriftKernel
import com.treasureflow.treasureflowgame.drift.form.DriftLane
import com.treasureflow.treasureflowgame.drift.sieve.DriftHref
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Push plumbing. [CHANNEL_ID] must match the manifest meta-data.
 */
object DriftBell {

    // [FINGERPRINT]
    const val CHANNEL_ID = "drift_tide_notes"
    private const val CHANNEL_NAME = "Treasure alerts"
    private const val CHANNEL_DESC = "Bonuses, promos and important updates"
    private const val TAG = "DriftBell"

    const val EXTRA_URL = "drift_href"
    const val EXTRA_FROM_PUSH = "drift_from_chime"

    private val RAW_URL_KEYS = listOf("url", "link", "target_url")

    fun ensureChannel(ctx: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val mgr = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (mgr.getNotificationChannel(CHANNEL_ID) != null) return
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, CHANNEL_NAME, NotificationManager.IMPORTANCE_HIGH).apply {
                description = CHANNEL_DESC
                enableLights(true)
                enableVibration(true)
            },
        )
    }

    suspend fun fetchToken(): String? = suspendCancellableCoroutine { cont ->
        runCatching {
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { if (cont.isActive) cont.resume(it) }
                .addOnFailureListener { if (cont.isActive) cont.resume(null) }
        }.onFailure {
            if (cont.isActive) cont.resume(null)
        }
    }

    fun extractUrl(intent: Intent?): String? {
        if (intent == null) return null
        val own = intent.getStringExtra(EXTRA_URL)
        val raw = RAW_URL_KEYS.firstNotNullOfOrNull { intent.getStringExtra(it) }
        return DriftHref.sanitize(own ?: raw)
    }

    fun isPushTap(intent: Intent?): Boolean {
        if (intent == null) return false
        if (intent.getBooleanExtra(EXTRA_FROM_PUSH, false)) return true
        return RAW_URL_KEYS.any { intent.hasExtra(it) }
    }

    internal fun buildTapIntent(ctx: Context, url: String?): Intent =
        Intent(ctx, DriftHubActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(EXTRA_FROM_PUSH, true)
            if (!url.isNullOrEmpty()) putExtra(EXTRA_URL, url)
        }

    internal fun render(ctx: Context, title: String, body: String, url: String?, imageUrl: String?) {
        ensureChannel(ctx)
        val mgr = NotificationManagerCompat.from(ctx)
        if (!mgr.areNotificationsEnabled()) {
            if (BuildConfig.DEBUG) Log.w(TAG, "tray refused — notifications disabled")
            return
        }
        val pending = PendingIntent.getActivity(
            ctx,
            System.currentTimeMillis().toInt(),
            buildTapIntent(ctx, url),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(ctx, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_drift_flame)
            .setColor(ContextCompat.getColor(ctx, R.color.drift_flame_gold))
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(pending)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
        val bitmap = imageUrl?.takeIf { it.isNotEmpty() }?.let(::loadBitmap)
        if (bitmap != null) {
            builder.setLargeIcon(bitmap).setStyle(
                NotificationCompat.BigPictureStyle().bigPicture(bitmap).bigLargeIcon(null as Bitmap?),
            )
        } else {
            builder.setStyle(NotificationCompat.BigTextStyle().bigText(body))
        }
        val id = (System.currentTimeMillis() and 0x7FFFFFFF).toInt()
        runCatching { mgr.notify(id, builder.build()) }
    }

    suspend fun relayFreshToken(ctx: Context, token: String) {
        if (token.isEmpty()) return
        val app = ctx.applicationContext as? DriftKernel ?: return
        val tracker = runCatching { app.tracker }.getOrNull() ?: return
        val vault = DriftKeep(ctx)
        if (vault.readLane() == DriftLane.Native) return
        val body = tracker.collectBody(firstLaunch = false)
        val ask = DriftAsk()
        ask.decorate(body, ctx, tracker, forcedToken = token)
        ask.query(body)
    }

    private fun loadBitmap(url: String): Bitmap? = runCatching {
        DriftMask.http.newCall(okhttp3.Request.Builder().url(url).get().build())
            .execute().use { resp ->
                val body = resp.body ?: return@use null
                if (!resp.isSuccessful) null
                else body.byteStream().use { BitmapFactory.decodeStream(it) }
            }
    }.getOrElse {
        if (BuildConfig.DEBUG) Log.w(TAG, "big-picture load failed: ${it.message}")
        null
    }
}

class DriftChimeService : FirebaseMessagingService() {

    private val bg = CoroutineScope(Dispatchers.IO + SupervisorJob())

    override fun onDestroy() {
        bg.cancel()
        super.onDestroy()
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        val vault = DriftKeep(applicationContext)
        vault.writePushToken(token)
        bg.launch { DriftBell.relayFreshToken(applicationContext, token) }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        val data = message.data
        val notification = message.notification
        val title = data["title"] ?: notification?.title.orEmpty()
        val body = data["body"] ?: notification?.body.orEmpty()
        if (title.isEmpty() && body.isEmpty()) return

        val url = DriftHref.sanitize(data["url"] ?: data["link"] ?: data["target_url"])
        val image = data["image"] ?: notification?.imageUrl?.toString()
        val vault = DriftKeep(applicationContext)
        val lane = vault.readLane()

        if (url != null && lane != DriftLane.Native) {
            if (DriftHand.offer(url)) {
                bg.launch { DriftBell.render(applicationContext, title, body, null, image) }
                return
            }
            vault.stashPushLink(url)
        }
        val tapUrl = if (lane == DriftLane.Native) null else url
        bg.launch { DriftBell.render(applicationContext, title, body, tapUrl, image) }
    }
}
