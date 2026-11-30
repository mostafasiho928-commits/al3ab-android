package com.al3ab.app

import android.app.Activity
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.webkit.WebViewAssetLoader
import java.io.ByteArrayInputStream
import java.io.File

class GamePlayerActivity : Activity() {
    private var gameWebView: WebView? = null
    private var gameId: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        gameId = intent.getStringExtra(EXTRA_GAME_ID).orEmpty()
        if (!gameId.matches(Regex("^[a-z0-9][a-z0-9-]{1,63}$"))) {
            finish()
            return
        }

        val gamesRoot = File(filesDir, "games")
        val gameDirectory = File(gamesRoot, gameId)
        val indexFile = File(gameDirectory, "index.html")
        if (!indexFile.isFile ||
            !runCatching { gameDirectory.canonicalPath.startsWith(gamesRoot.canonicalPath + File.separator) }.getOrDefault(false)
        ) {
            Toast.makeText(this, "ملفات اللعبة غير موجودة", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()

        val assetLoader = WebViewAssetLoader.Builder()
            .addPathHandler("/games/", WebViewAssetLoader.InternalStoragePathHandler(this, gamesRoot))
            .build()

        val webView = WebView(this).apply {
            setBackgroundColor(android.graphics.Color.BLACK)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.databaseEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.setSupportMultipleWindows(false)
            settings.mediaPlaybackRequiresUserGesture = false
            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            settings.textZoom = 100
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                settings.safeBrowsingEnabled = true
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun shouldInterceptRequest(
                    view: WebView?,
                    request: WebResourceRequest?
                ): android.webkit.WebResourceResponse? {
                    val uri = request?.url ?: return blockedResourceResponse()
                    val isLocalGameResource =
                        uri.scheme == "https" &&
                        uri.host == WebViewAssetLoader.DEFAULT_DOMAIN &&
                        (uri.path ?: "").startsWith("/games/$gameId/")

                    // Block remote scripts, textures, fonts, audio, and other subresources.
                    // A game's installed package must contain everything it needs to run offline.
                    if (!isLocalGameResource) return blockedResourceResponse()

                    // A missing local asset is blocked too; never fall through to the network.
                    return assetLoader.shouldInterceptRequest(uri) ?: blockedResourceResponse()
                }

                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val uri = request?.url ?: return true
                    val allowed = uri.scheme == "https" &&
                        uri.host == WebViewAssetLoader.DEFAULT_DOMAIN &&
                        (uri.path ?: "").startsWith("/games/$gameId/")
                    return !allowed
                }

                override fun onReceivedError(
                    view: WebView?,
                    request: WebResourceRequest?,
                    error: android.webkit.WebResourceError?
                ) {
                    super.onReceivedError(view, request, error)
                    if (request?.isForMainFrame == true) {
                        Toast.makeText(
                            this@GamePlayerActivity,
                            "تعذر تحميل صفحة اللعبة",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: android.webkit.RenderProcessGoneDetail?
                ): Boolean {
                    Toast.makeText(
                        this@GamePlayerActivity,
                        "توقفت عملية عرض اللعبة بسبب استهلاك الموارد أو خطأ داخلي",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                    return true
                }
            }
        }

        gameWebView = webView
        setContentView(webView)
        webView.loadUrl(
            "https://${WebViewAssetLoader.DEFAULT_DOMAIN}/games/$gameId/index.html"
        )
    }

    private fun blockedResourceResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            403,
            "Forbidden",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    private fun enterImmersiveMode() {
        @Suppress("DEPRECATION")
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                View.SYSTEM_UI_FLAG_FULLSCREEN or
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
                View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
                View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) enterImmersiveMode()
    }

    override fun onPause() {
        gameWebView?.onPause()
        gameWebView?.pauseTimers()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        gameWebView?.onResume()
        gameWebView?.resumeTimers()
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {
        val webView = gameWebView
        if (webView?.canGoBack() == true) {
            webView.goBack()
        } else {
            finish()
        }
    }

    override fun onDestroy() {
        gameWebView?.let { webView ->
            (webView.parent as? android.view.ViewGroup)?.removeView(webView)
            webView.stopLoading()
            webView.loadUrl("about:blank")
            webView.clearHistory()
            webView.destroy()
        }
        gameWebView = null
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_GAME_ID = "com.al3ab.app.GAME_ID"
    }
}
