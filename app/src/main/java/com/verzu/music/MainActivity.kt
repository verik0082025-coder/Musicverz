package com.verzu.music

import android.app.Activity
import android.os.Bundle
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.ValueCallback
import android.webkit.JavascriptInterface
import android.net.Uri
import android.content.Intent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build

class MainActivity : Activity() {
    private lateinit var webView: WebView
    private var filePathCallback: ValueCallback<Array<Uri>>? = null
    private val filePickerRequest = 4107
    private var receiverRegistered = false

    private val mediaReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            val action = intent?.getStringExtra(MusicPlaybackService.EXTRA_ACTION) ?: return
            val position = intent.getLongExtra(MusicPlaybackService.EXTRA_POSITION, 0L)
            val js = when (action) {
                MusicPlaybackService.ACTION_PLAY -> "window.verzuMediaControl&&window.verzuMediaControl('play')"
                MusicPlaybackService.ACTION_PAUSE -> "window.verzuMediaControl&&window.verzuMediaControl('pause')"
                MusicPlaybackService.ACTION_NEXT -> "window.verzuMediaControl&&window.verzuMediaControl('next')"
                MusicPlaybackService.ACTION_PREVIOUS -> "window.verzuMediaControl&&window.verzuMediaControl('previous')"
                MusicPlaybackService.ACTION_SEEK -> "window.verzuMediaControl&&window.verzuMediaControl('seek',$position)"
                else -> return
            }
            if (::webView.isInitialized) webView.post { webView.evaluateJavascript(js, null) }
        }
    }

    @Suppress("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = Color.rgb(12, 13, 19)
        window.navigationBarColor = Color.rgb(12, 13, 19)
        window.decorView.systemUiVisibility = 0
        webView = WebView(this)
        webView.setBackgroundColor(Color.rgb(12, 13, 19))
        webView.settings.javaScriptEnabled = true
        webView.settings.domStorageEnabled = true
        webView.settings.mediaPlaybackRequiresUserGesture = false
        webView.settings.allowFileAccess = true
        webView.addJavascriptInterface(MediaBridge(), "VerzuNative")
        webView.webChromeClient = object : WebChromeClient() {
            override fun onShowFileChooser(webView: WebView?, callback: ValueCallback<Array<Uri>>?, fileChooserParams: FileChooserParams?): Boolean {
                filePathCallback?.onReceiveValue(null)
                filePathCallback = callback
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "audio/*"; addCategory(Intent.CATEGORY_OPENABLE) }
                startActivityForResult(Intent.createChooser(intent, "Выбери песню"), filePickerRequest)
                return true
            }
        }
        webView.webViewClient = WebViewClient()
        setContentView(webView)
        val filter = IntentFilter(MusicPlaybackService.ACTION_CONTROL)
        if (Build.VERSION.SDK_INT >= 33) registerReceiver(mediaReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        else @Suppress("DEPRECATION") registerReceiver(mediaReceiver, filter)
        receiverRegistered = true
        webView.loadUrl("file:///android_asset/index.html")
    }

    inner class MediaBridge {
        @JavascriptInterface fun update(title: String, artist: String, duration: Long, position: Long, playing: Boolean) {
            val intent = Intent(this@MainActivity, MusicPlaybackService::class.java).apply {
                action = MusicPlaybackService.ACTION_UPDATE
                putExtra(MusicPlaybackService.EXTRA_TITLE, title)
                putExtra(MusicPlaybackService.EXTRA_ARTIST, artist)
                putExtra(MusicPlaybackService.EXTRA_DURATION, duration)
                putExtra(MusicPlaybackService.EXTRA_POSITION, position)
                putExtra(MusicPlaybackService.EXTRA_PLAYING, playing)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent) else startService(intent)
        }
        @JavascriptInterface fun stop() {
            startService(Intent(this@MainActivity, MusicPlaybackService::class.java).setAction(MusicPlaybackService.ACTION_STOP))
        }
    }

    override fun onDestroy() {
        if (receiverRegistered) unregisterReceiver(mediaReceiver)
        super.onDestroy()
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == filePickerRequest) {
            val uri = if (resultCode == RESULT_OK) data?.data else null
            filePathCallback?.onReceiveValue(if (uri != null) arrayOf(uri) else null)
            filePathCallback = null
        }
    }
    override fun onBackPressed() {
        if (::webView.isInitialized && webView.canGoBack()) webView.goBack() else super.onBackPressed()
    }
}