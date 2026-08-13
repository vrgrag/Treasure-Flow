package com.treasureflow.treasureflowgame.drift

import android.annotation.SuppressLint
import android.content.Intent
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ProgressBar
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.lifecycle.lifecycleScope
import com.treasureflow.treasureflowgame.BuildConfig
import com.treasureflow.treasureflowgame.R
import com.treasureflow.treasureflowgame.drift.brand.DriftMark
import com.treasureflow.treasureflowgame.drift.sieve.DriftHref
import com.treasureflow.treasureflowgame.drift.skin.hideChrome
import com.treasureflow.treasureflowgame.drift.span.DriftHand
import com.treasureflow.treasureflowgame.drift.span.DriftKeep
import com.treasureflow.treasureflowgame.drift.span.DriftMask
import com.treasureflow.treasureflowgame.drift.span.DriftWire
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Full-screen WebView shell. Back never finishes. Cutout-only padding. */
class DriftPaneActivity : AppCompatActivity() {

    private lateinit var holder: FrameLayout
    private lateinit var web: WebView
    private lateinit var vault: DriftKeep
    private lateinit var wire: DriftWire

    private var settledUrl: String? = null
    private var landingUrl: String? = null
    private var deepestHop: String? = null
    private var redirectRetries = 0
    private var entryPointRetried = false
    private var rendererRecoveries = 0
    private var loadFailed = false
    private var chainSettled = false

    private var cover: View? = null
    private var coverTimer: Job? = null

    @Volatile private var resumed = false
    @Volatile private var leftForOffline = false
    @Volatile private var offlineDeferred = false

    private var filePathCallback: ValueCallback<Array<Uri>>? = null

    private val filePicker = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val callback = filePathCallback ?: return@registerForActivityResult
        filePathCallback = null
        callback.onReceiveValue(
            WebChromeClient.FileChooserParams.parseResult(result.resultCode, result.data)
                ?: emptyArray(),
        )
    }

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        allowCutoutArea()

        vault = DriftKeep(this)
        wire = DriftWire(this)
        DriftHand.shellAlive = true

        holder = FrameLayout(this)
        holder.setBackgroundColor(Color.BLACK)
        holder.fitsSystemWindows = false
        setContentView(holder)
        installInsetRule()
        goFullscreen()
        buildWebView()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    retreatTowardLanding()
                }
            },
        )

        val initial = resolveInitialUrl()
        if (initial == null) {
            info("no URL to load, finishing")
            finish()
            return
        }
        raiseCover()
        web.loadUrl(initial)
        watchConnectivity()
        startHeartbeat()
        lifecycleScope.launch {
            delay(DriftMark.SAFE_AREA_DELAY_MS)
            injectSafeAreaKill()
        }
    }

    private fun resolveInitialUrl(): String? {
        val fromIntent = intent.getStringExtra(EXTRA_TARGET_URL)
        val pushed = vault.takePushLink()
        return DriftHref.sanitize(pushed)
            ?: DriftHref.sanitize(fromIntent)
            ?: DriftHref.sanitize(vault.readCachedLink())
    }

    override fun onStart() {
        super.onStart()
        leftForOffline = false
        DriftHand.attach { url ->
            runOnUiThread { runCatching { web.loadUrl(url) } }
        }
        DriftHand.drain()?.let { url ->
            info("parked push URL delivered")
            runCatching { web.loadUrl(url) }
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        goFullscreen()
        val deferred = offlineDeferred
        offlineDeferred = false
        lifecycleScope.launch {
            val alive = wire.isReachable()
            when {
                !alive -> goOffline("offline on resume")
                deferred -> restoreAfterLoss()
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) goFullscreen()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
    }

    override fun onStop() {
        DriftHand.detach()
        super.onStop()
    }

    override fun onDestroy() {
        DriftHand.detach()
        DriftHand.shellAlive = false
        runCatching {
            web.stopLoading()
            holder.removeView(web)
            web.destroy()
        }
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        leftForOffline = false
        val pushed = DriftHref.sanitize(vault.takePushLink())
            ?: DriftHref.sanitize(intent.getStringExtra(EXTRA_TARGET_URL))
            ?: return
        val current = web.url
        if (current.isNullOrEmpty() || current == BLANK || current != pushed) {
            info("new intent, loading target")
            landingUrl = null
            chainSettled = false
            web.loadUrl(pushed)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun buildWebView() {
        val view = WebView(this)
        val s: WebSettings = view.settings
        s.javaScriptEnabled = true
        s.domStorageEnabled = true
        s.allowFileAccess = true
        s.allowContentAccess = true
        s.loadWithOverviewMode = true
        s.useWideViewPort = true
        s.setSupportZoom(false)
        s.builtInZoomControls = false
        s.displayZoomControls = false
        s.mediaPlaybackRequiresUserGesture = false
        s.textZoom = 100
        s.loadsImagesAutomatically = true
        s.blockNetworkImage = false
        s.cacheMode = WebSettings.LOAD_DEFAULT
        s.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        s.userAgentString = DriftMask.value
        s.setSupportMultipleWindows(false)
        s.javaScriptCanOpenWindowsAutomatically = true
        view.setBackgroundColor(Color.BLACK)
        view.isHorizontalScrollBarEnabled = false
        view.isVerticalScrollBarEnabled = false
        view.webViewClient = pageClient
        view.webChromeClient = chromeClient
        web = view
        holder.addView(
            view,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT),
        )
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(view, true)
        }
    }

    private fun replaceWebView() {
        val resumeAt = settledUrl ?: deepestHop ?: vault.readCachedLink() ?: return
        val dead = web
        holder.removeView(dead)
        runCatching { dead.destroy() }
        buildWebView()
        web.loadUrl(resumeAt)
    }

    private fun raiseCover() {
        coverTimer?.cancel()
        coverTimer = null
        cover?.let { existing ->
            existing.animate().cancel()
            existing.alpha = 1f
            return
        }
        val frame = FrameLayout(this)
        frame.setBackgroundColor(Color.BLACK)
        frame.isClickable = true
        val art = ImageView(this)
        art.setImageResource(coverArt())
        art.scaleType = ImageView.ScaleType.CENTER_CROP
        frame.addView(art, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        val spinner = ProgressBar(this)
        spinner.isIndeterminate = true
        spinner.indeterminateTintList = ColorStateList.valueOf(COVER_ACCENT)
        val spinnerParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL,
        )
        spinnerParams.bottomMargin = (56f * resources.displayMetrics.density).toInt()
        frame.addView(spinner, spinnerParams)
        cover = frame
        coverHost().addView(frame, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        coverTimer = lifecycleScope.launch {
            delay(DriftMark.COVER_MAX_MS)
            if (cover === frame) {
                info("loading cover timed out")
                dropCover(0L)
            }
        }
    }

    private fun dropCover(after: Long = DriftMark.CHAIN_SETTLE_MS) {
        val frame = cover
        coverTimer?.cancel()
        coverTimer = lifecycleScope.launch {
            delay(after)
            if (frame != null && cover !== frame) return@launch
            sealChain()
            if (frame == null) return@launch
            cover = null
            frame.animate().alpha(0f).setDuration(150L).withEndAction {
                coverHost().removeView(frame)
            }.start()
        }
    }

    private fun sealChain() {
        if (chainSettled) return
        chainSettled = true
        if (::web.isInitialized) pinLandingPane(web)
    }

    private fun coverHost(): FrameLayout = findViewById(android.R.id.content)

    private fun coverArt(): Int =
        if (isLandscape()) R.drawable.drift_warm_h else R.drawable.drift_warm_v

    private val pageClient = object : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, req: WebResourceRequest): Boolean {
            val target = req.url?.toString() ?: return false
            val scheme = target.substringBefore(':').lowercase()
            if (req.isForMainFrame && req.hasGesture()) sealChain()
            return when {
                scheme in WEB_SCHEMES -> {
                    val upgraded = DriftHref.sanitize(target)
                    if (req.isForMainFrame && upgraded != null && upgraded != target) {
                        info("cleartext hop upgraded to https")
                        deepestHop = upgraded
                        view.post { if (!isFinishing && !isDestroyed) view.loadUrl(upgraded) }
                        true
                    } else {
                        if (req.isForMainFrame) deepestHop = target
                        false
                    }
                }
                scheme == "intent" -> {
                    openIntentUri(target)
                    true
                }
                else -> {
                    openExternally(target)
                    true
                }
            }
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            loadFailed = false
            if (url != BLANK) deepestHop = url
            if (url != BLANK && !chainSettled) raiseCover()
        }

        override fun onPageFinished(view: WebView, url: String) {
            if (loadFailed || url == BLANK) return
            redirectRetries = 0
            entryPointRetried = false
            settledUrl = url
            deepestHop = url
            CookieManager.getInstance().flush()
            injectSafeAreaKill()
            injectKeyboardScrollFix()
            dropCover()
        }

        override fun onReceivedError(view: WebView, req: WebResourceRequest, err: WebResourceError) {
            if (!req.isForMainFrame) return
            loadFailed = true
            val code = err.errorCode
            val description = runCatching { err.description?.toString() }.getOrNull().orEmpty()
            info("main-frame error $code on ${req.url?.host}")
            if (code == ERROR_UNSUPPORTED_SCHEME) {
                dropCover(0L)
                return
            }
            val looping = code == ERROR_REDIRECT_LOOP ||
                code == ERROR_TOO_MANY_REQUESTS ||
                code == -1007 ||
                description.contains("too_many", ignoreCase = true)
            if (looping) {
                resumeChain(view, req.url?.toString().orEmpty())
                return
            }
            if (code in NETWORK_ERRORS || !wire.hasAnyAdapter()) {
                view.stopLoading()
                view.loadUrl(BLANK)
                goOffline("main-frame network error $code")
                return
            }
            dropCover(0L)
        }

        override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
            info("render process gone, crashed=${detail.didCrash()}")
            if (isFinishing || view !== web) {
                runCatching { view.destroy() }
                return true
            }
            if (rendererRecoveries >= DriftMark.RENDERER_RECOVERY_MAX) {
                goOffline("renderer recovery budget exhausted")
                return true
            }
            rendererRecoveries++
            replaceWebView()
            return true
        }
    }

    private val chromeClient = object : WebChromeClient() {
        override fun onProgressChanged(view: WebView, newProgress: Int) {
            if (newProgress < 100 || view.url == BLANK) return
            dropCover()
        }

        override fun onShowFileChooser(
            view: WebView,
            callback: ValueCallback<Array<Uri>>,
            params: FileChooserParams,
        ): Boolean {
            filePathCallback?.onReceiveValue(emptyArray())
            filePathCallback = callback
            return try {
                filePicker.launch(params.createIntent())
                true
            } catch (_: Throwable) {
                filePathCallback = null
                false
            }
        }

        override fun onPermissionRequest(request: PermissionRequest) {
            request.grant(request.resources)
        }
    }

    private fun resumeChain(view: WebView, failedUrl: String) {
        if (redirectRetries < DriftMark.REDIRECT_RETRY_MAX) {
            redirectRetries++
            info("redirect loop, resume attempt $redirectRetries")
            queueLoad(view, deepestHop ?: failedUrl)
            return
        }
        val entryPoint = vault.readCachedLink()
        if (!entryPointRetried && !entryPoint.isNullOrEmpty() && entryPoint != deepestHop) {
            entryPointRetried = true
            info("redirect budget spent, retrying entry point")
            queueLoad(view, entryPoint)
            return
        }
        info("redirect chain unresolvable")
        dropCover(0L)
    }

    private fun queueLoad(view: WebView, url: String) {
        view.postDelayed({
            if (!isFinishing && !isDestroyed) view.loadUrl(url)
        }, RETRY_PAUSE_MS)
    }

    private fun openExternally(url: String) {
        val intent = runCatching {
            Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }.getOrNull() ?: return
        launchOrIgnore(intent)
    }

    private fun openIntentUri(url: String) {
        val parsed = runCatching {
            Intent.parseUri(url, Intent.URI_INTENT_SCHEME)
        }.getOrNull() ?: return
        val fallback = parsed.getStringExtra("browser_fallback_url")
        parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        parsed.addCategory(Intent.CATEGORY_BROWSABLE)
        parsed.component = null
        parsed.selector = null
        if (launchOrIgnore(parsed)) return
        parsed.`package` = null
        if (launchOrIgnore(parsed)) return
        DriftHref.sanitize(fallback)?.let { web.loadUrl(it) }
    }

    private fun launchOrIgnore(intent: Intent): Boolean =
        runCatching { startActivity(intent) }.isSuccess

    private fun watchConnectivity() {
        lifecycleScope.launch {
            wire.statusStream().collect { pulse ->
                if (pulse == DriftWire.Pulse.Offline) goOffline("default network lost")
            }
        }
    }

    private fun startHeartbeat() {
        lifecycleScope.launch {
            while (true) {
                delay(DriftMark.HEARTBEAT_MS)
                if (!resumed || leftForOffline) continue
                if (!wire.isReachable()) goOffline("network unreachable")
            }
        }
    }

    private fun goOffline(why: String) {
        if (leftForOffline) return
        if (!resumed) {
            offlineDeferred = true
            info("offline while backgrounded ($why), deferred to resume")
            return
        }
        leftForOffline = true
        info("offline ($why)")
        val resumeAt = settledUrl ?: web.url
        runCatching {
            web.stopLoading()
            web.loadUrl(BLANK)
        }
        startActivity(
            Intent(this, DriftHushActivity::class.java).apply {
                if (!resumeAt.isNullOrEmpty() && resumeAt != BLANK) {
                    putExtra(DriftHushActivity.EXTRA_RESUME_URL, resumeAt)
                }
                addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            },
        )
    }

    private fun restoreAfterLoss() {
        val current = web.url
        if (!current.isNullOrEmpty() && current != BLANK) return
        val resumeAt = settledUrl ?: deepestHop ?: vault.readCachedLink() ?: return
        info("link back after a loss, reloading")
        web.loadUrl(resumeAt)
    }

    private fun allowCutoutArea() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
    }

    private fun goFullscreen() {
        hideChrome()
        if (::holder.isInitialized) holder.requestApplyInsets()
    }

    private fun pinLandingPane(view: WebView) {
        val current = view.url ?: return
        val siteDomain = registeredDomain(current) ?: return
        val list = view.copyBackForwardList()
        for (i in 0 until list.size) {
            val candidate = list.getItemAtIndex(i)?.url ?: continue
            if (registeredDomain(candidate) == siteDomain) {
                landingUrl = candidate
                info("landing pinned: $candidate")
                return
            }
        }
        landingUrl = current
        info("landing pinned (no tracker match): $current")
    }

    private fun retreatTowardLanding() {
        if (!::web.isInitialized) return
        val home = landingUrl
        val current = web.url
        if (current.isNullOrEmpty() || current == BLANK) return
        if (home != null && samePage(current, home)) return
        val list = web.copyBackForwardList()
        val idx = list.currentIndex
        var homeIdx = -1
        if (home != null) {
            for (i in 0 until list.size) {
                val item = list.getItemAtIndex(i)?.url ?: continue
                if (samePage(item, home)) {
                    homeIdx = i
                    break
                }
            }
        }
        if (homeIdx >= 0 && idx > 0 && idx - 1 < homeIdx) {
            web.goBackOrForward(homeIdx - idx)
            return
        }
        if (web.canGoBack()) {
            web.goBack()
            return
        }
        if (home != null && !samePage(current, home)) {
            web.loadUrl(home)
        }
    }

    private fun registeredDomain(url: String): String? {
        val host = runCatching { Uri.parse(url).host }.getOrNull() ?: return null
        val parts = host.trimEnd('.').split('.')
        return if (parts.size >= 2) parts.takeLast(2).joinToString(".") else host
    }

    private fun samePage(a: String, b: String): Boolean {
        val cutA = a.indexOf('#').let { if (it >= 0) a.substring(0, it) else a }
        val cutB = b.indexOf('#').let { if (it >= 0) b.substring(0, it) else b }
        return cutA == cutB
    }

    private fun installInsetRule() {
        holder.setOnApplyWindowInsetsListener { view, insets ->
            val safe = safeArea(insets)
            view.setPadding(safe[0], safe[1], safe[2], safe[3])
            insets
        }
        holder.requestApplyInsets()
    }

    private fun safeArea(insets: WindowInsets): IntArray {
        val cutout = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            insets.displayCutout
        } else {
            null
        }
        return intArrayOf(
            cutout?.safeInsetLeft ?: 0,
            cutout?.safeInsetTop ?: 0,
            cutout?.safeInsetRight ?: 0,
            cutout?.safeInsetBottom ?: 0,
        )
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        goFullscreen()
        holder.requestApplyInsets()
        ((cover as? FrameLayout)?.getChildAt(0) as? ImageView)?.setImageResource(coverArt())
    }

    private fun isLandscape(): Boolean =
        resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    private fun injectSafeAreaKill() {
        val js = """(function () {
          if (window.__driftSa) return; window.__driftSa = true;
          var ID = '__drift_sa';
          var CSS = ':root{' +
              '--safe-area-inset-top:0px!important;' +
              '--safe-area-inset-right:0px!important;' +
              '--safe-area-inset-bottom:0px!important;' +
              '--safe-area-inset-left:0px!important;' +
              '--sat:0px!important;--sar:0px!important;' +
              '--sab:0px!important;--sal:0px!important;' +
              '--safe-top:0px!important;--safe-bottom:0px!important;' +
              '--safe-left:0px!important;--safe-right:0px!important;' +
            '}' +
            '.gameview-mobile-header,.app-header,.js-safe-top{' +
              'padding-top:0!important;margin-top:0!important;' +
            '}';
          function kbOpen(){
            if (!window.visualViewport) return false;
            return window.visualViewport.height < window.innerHeight * 0.75;
          }
          function apply(){
            if (kbOpen()) return;
            var head = document.head || document.documentElement; if (!head) return;
            var m = document.querySelector('meta[name="viewport"]');
            if (!m) {
              m = document.createElement('meta');
              m.setAttribute('name','viewport');
              m.setAttribute('content','width=device-width, initial-scale=1, viewport-fit=contain');
              head.appendChild(m);
            } else if (!/viewport-fit\s*=\s*contain/i.test(m.getAttribute('content')||'')) {
              var c = (m.getAttribute('content')||'').replace(/,?\s*viewport-fit\s*=\s*\w+/ig,'').trim();
              m.setAttribute('content', c + (c ? ', ' : '') + 'viewport-fit=contain');
            }
            var s = document.getElementById(ID);
            if (!s) { s = document.createElement('style'); s.id = ID; head.appendChild(s); }
            if (s.textContent !== CSS) s.textContent = CSS;
            if (head.lastElementChild !== s) head.appendChild(s);
          }
          apply();
          ['pushState','replaceState'].forEach(function (fn) {
            var o = history[fn]; history[fn] = function () {
              var r = o.apply(this, arguments);
              setTimeout(apply, 80); setTimeout(apply, 400); return r;
            };
          });
          window.addEventListener('popstate', function(){ setTimeout(apply, 80); });
          setInterval(apply, 2500);
        })();""".trimIndent()
        runCatching { web.evaluateJavascript(js, null) }
    }

    private fun injectKeyboardScrollFix() {
        val js = """(function(){
          if (window.__driftKb) return; window.__driftKb = true;
          document.addEventListener('focusin', function(e){
            var el = e.target;
            if (!el || (el.tagName !== 'INPUT' && el.tagName !== 'TEXTAREA')) return;
            setTimeout(function(){
              try { el.scrollIntoView({behavior:'auto',block:'center',inline:'nearest'}); } catch(_){}
            }, 350);
          });
        })();""".trimIndent()
        runCatching { web.evaluateJavascript(js, null) }
    }

    private fun info(message: String) {
        if (BuildConfig.DEBUG) Log.i(TAG, message)
    }

    companion object {
        const val EXTRA_TARGET_URL = "drift_dest_href"
        private const val TAG = "DriftPane"
        private const val BLANK = "about:blank"
        private const val RETRY_PAUSE_MS = 70L
        private const val COVER_ACCENT = 0xFFFFD54A.toInt()
        private val WEB_SCHEMES = setOf("http", "https", "about", "data", "blob", "file", "javascript")
        private val NETWORK_ERRORS = setOf(-2, -6, -7, -8, -11)
    }
}
