package com.treasureflow.treasureflowgame.screen

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import androidx.appcompat.app.AppCompatActivity
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.look.Caption
import com.treasureflow.treasureflowgame.look.DotButton
import com.treasureflow.treasureflowgame.look.HUG
import com.treasureflow.treasureflowgame.look.Hue
import com.treasureflow.treasureflowgame.look.PillButton
import com.treasureflow.treasureflowgame.look.SPAN
import com.treasureflow.treasureflowgame.look.column
import com.treasureflow.treasureflowgame.look.lineParams
import com.treasureflow.treasureflowgame.look.pxi
import com.treasureflow.treasureflowgame.look.row

/** Privacy Policy and Support. Everything else in the game runs without a network. */
class PageScreen : AppCompatActivity() {

    companion object {
        const val PRIVACY = "https://treasurefllow.com/privacy-policy.html"
        const val SUPPORT = "https://treasurefllow.com/support.html"

        private const val TITLE = "page_title"
        private const val ADDRESS = "page_address"

        fun show(context: Context, title: String, address: String) {
            context.startActivity(
                Intent(context, PageScreen::class.java)
                    .putExtra(TITLE, title)
                    .putExtra(ADDRESS, address)
            )
        }
    }

    private lateinit var page: WebView
    private lateinit var offline: LinearLayout
    private lateinit var spinner: ProgressBar
    private var address = PRIVACY
    private var failed = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        )

        val title = intent.getStringExtra(TITLE) ?: getString(R.string.app_name)
        address = intent.getStringExtra(ADDRESS) ?: PRIVACY

        val root = FrameLayout(this).apply { setBackgroundColor(Color.WHITE) }
        val body = column(this).apply { setBackgroundColor(Color.WHITE) }

        val back = DotButton(this, "\u2039")
        back.whenTapped { finish() }
        val header = row(this) {
            gravity = Gravity.CENTER_VERTICAL
            setPadding(pxi(14f), pxi(18f), pxi(14f), pxi(8f))
            addView(back, LinearLayout.LayoutParams(pxi(44f), pxi(44f)))
            addView(
                Caption(this@PageScreen, title, 18f, Hue.ink, Paint.Align.CENTER, Color.WHITE),
                LinearLayout.LayoutParams(0, pxi(44f), 1f)
            )
            addView(View(this@PageScreen), LinearLayout.LayoutParams(pxi(44f), pxi(44f)))
        }
        body.addView(header, lineParams(SPAN, HUG))

        val holder = FrameLayout(this)

        page = WebView(this).apply {
            setBackgroundColor(Color.WHITE)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadWithOverviewMode = true
            settings.useWideViewPort = true
            settings.builtInZoomControls = true
            settings.displayZoomControls = false
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webViewClient = object : WebViewClient() {
                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                    failed = false
                    spinner.visibility = View.VISIBLE
                }

                override fun onPageFinished(view: WebView?, url: String?) {
                    spinner.visibility = View.GONE
                    if (!failed) {
                        offline.visibility = View.GONE
                        page.visibility = View.VISIBLE
                    }
                }

                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                    if (request?.isForMainFrame == true) showOffline()
                }

                @Deprecated("Kept for API 21-22 devices")
                override fun onReceivedError(view: WebView?, errorCode: Int, description: String?, failingUrl: String?) {
                    showOffline()
                }
            }
        }
        holder.addView(page, FrameLayout.LayoutParams(SPAN, SPAN))

        spinner = ProgressBar(this)
        holder.addView(spinner, FrameLayout.LayoutParams(HUG, HUG, Gravity.CENTER))

        offline = column(this) {
            gravity = Gravity.CENTER
            visibility = View.GONE
            setBackgroundColor(Color.WHITE)
            setPadding(pxi(26f), pxi(26f), pxi(26f), pxi(26f))
        }
        offline.addView(
            Caption(this, getString(R.string.no_connection), 19f, Hue.ink, Paint.Align.CENTER, Color.WHITE),
            lineParams(SPAN, HUG)
        )
        offline.addView(
            Caption(this, getString(R.string.no_connection_hint), 13f, Hue.ink, Paint.Align.CENTER, Color.WHITE),
            lineParams(SPAN, HUG, top = pxi(8f))
        )
        val retry = PillButton(this, getString(R.string.try_again), Hue.leaf, 16f)
        retry.whenTapped { fetch() }
        offline.addView(retry, lineParams(SPAN, pxi(56f), top = pxi(16f)))
        holder.addView(offline, FrameLayout.LayoutParams(SPAN, SPAN))

        body.addView(holder, lineParams(SPAN, 0, 1f))
        root.addView(body, FrameLayout.LayoutParams(SPAN, SPAN))
        setContentView(root)

        fetch()
    }

    private fun fetch() {
        if (!online()) {
            showOffline()
            return
        }
        failed = false
        offline.visibility = View.GONE
        page.visibility = View.VISIBLE
        spinner.visibility = View.VISIBLE
        page.loadUrl(address)
    }

    private fun showOffline() {
        failed = true
        spinner.visibility = View.GONE
        page.visibility = View.GONE
        offline.visibility = View.VISIBLE
    }

    private fun online(): Boolean {
        val manager = getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val active = manager.activeNetwork ?: return false
            val caps = manager.getNetworkCapabilities(active) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            manager.activeNetworkInfo?.isConnected == true
        }
    }

    @Deprecated("In-page history first, then the screen closes")
    override fun onBackPressed() {
        if (page.canGoBack()) {
            page.goBack()
        } else {
            @Suppress("DEPRECATION")
            super.onBackPressed()
        }
    }

    override fun onDestroy() {
        page.destroy()
        super.onDestroy()
    }
}
