package com.euthopiar.ui.player

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.view.MotionEvent
import android.view.View
import android.webkit.*
import android.widget.FrameLayout
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import java.io.ByteArrayInputStream

private const val ASSETS = "https://appassets.androidplatform.net/sakuga/"
private const val SETTINGS = "https://appassets.androidplatform.net/settings/"

/** Offline-only, with no JavaScript interfaces, arbitrary paths or external navigation. */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
internal class SakugaWeb(context: Context, private val timeline: Boolean, val ready: (Boolean) -> Unit) : WebView(context) {
    private var last = ""
    private var loaded = false
    private var closed = false
    private val store = context.getSharedPreferences("cinema", 0)
    private val keys = mapOf("radius" to 36, "strength" to 100, "diffusion" to 100, "quality" to 2)
    private val switches = setOf("model", "enabled", "motion")
    private fun query(): String = Uri.Builder().apply {
        mapOf("radius" to 16,"strength" to 68,"diffusion" to 70,"quality" to 1).forEach { (k,v) ->
            appendQueryParameter(k, store.getInt(k,v).toString())
        }
        switches.forEach { appendQueryParameter(it,if (store.getBoolean(it,true)) "1" else "0") }
    }.build().encodedQuery.orEmpty()

    private fun save(uri: Uri) {
        if (timeline || uri.toString().substringBefore("?") != SETTINGS) return
        val edit = store.edit()
        for ((key,max) in keys) {
            val n = uri.getQueryParameter(key)?.toIntOrNull() ?: return
            if (n !in 0..max) return
            edit.putInt(key,n)
        }
        for (key in switches) {
            val v = uri.getQueryParameter(key) ?: return
            if (v != "1" && v != "0") return
            edit.putBoolean(key,v == "1")
        }
        edit.apply()
        evaluateJavascript("window.onSaved()", null)
    }

    init {
        setBackgroundColor(if (timeline) Color.TRANSPARENT else Color.rgb(246,245,255))
        isVerticalScrollBarEnabled = false
        isHorizontalScrollBarEnabled = false
        if (timeline) {
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
            isFocusable = false
        }
        settings.apply {
            javaScriptEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            blockNetworkLoads = true
            domStorageEnabled = false
            javaScriptCanOpenWindowsAutomatically = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            textZoom = 100
        }
        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
                if (request.isForMainFrame && !closed && !timeline) {
                    if (request.url.toString() == "https://appassets.androidplatform.net/close/") {
                        (context as? android.app.Activity)?.finish()
                    } else save(request.url)
                }
                return true
            }
            override fun shouldInterceptRequest(view: WebView, request: WebResourceRequest): WebResourceResponse {
                val url = request.url.toString().substringBefore("?")
                val name = url.removePrefix(ASSETS)
                if (url.startsWith(ASSETS) && name.matches(Regex("[a-z-]+[.](js|html)"))) {
                    val input = runCatching { context.assets.open("sakuga/" + name) }.getOrNull()
                    if (input != null) return WebResourceResponse(
                        if (name.endsWith(".js")) "application/javascript" else "text/html", "UTF-8", input)
                }
                return WebResourceResponse("text/plain", "UTF-8", 403, "Blocked", emptyMap(), ByteArrayInputStream(byteArrayOf()))
            }
            override fun onPageFinished(view: WebView, url: String) {
                if (closed) return
                val check = if (timeline) "typeof window.seekState==='function'" else "window.studioReady===true"
                evaluateJavascript(check) {
                    if (!closed) {
                        loaded = it == "true"
                        if (loaded && timeline && last.isNotEmpty()) evaluateJavascript("window.seekState($last)", null)
                        ready(loaded)
                    }
                }
            }
            override fun onRenderProcessGone(view: WebView, detail: RenderProcessGoneDetail): Boolean {
                closed = true
                loaded = false
                (parent as? android.view.ViewGroup)?.removeView(this@SakugaWeb)
                destroy()
                ready(false)
                return true
            }
        }
        loadUrl(ASSETS + if (timeline) "timeline.html" else "settings.html?" + query())
    }
    override fun onTouchEvent(event: MotionEvent) = !timeline && super.onTouchEvent(event)

    fun sync(position: Float, buffered: Float, millis: Long, dragging: Boolean) {
        if (closed) return
        val args = "${(position * 1000000).toInt()},${(buffered * 1000000).toInt()},$millis,$dragging"
        if (args == last) return
        last = args
        if (loaded) evaluateJavascript("window.seekState($args)", null)
    }
    fun release() {
        if (closed) return
        closed = true
        stopLoading()
        destroy()
    }
}

@Composable
internal fun rememberMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        context.getSharedPreferences("cinema", 0).getBoolean("motion", true) &&
            runCatching { WebView.getCurrentWebViewPackage() != null }.getOrDefault(false)
    }
}

/** Overscan allows the stock slider's cloud and the 78px-high English caption to escape the rail. */
@Composable
internal fun SakugaRail(position: Float, buffer: Float, time: Long, down: Boolean, onReady: (Boolean) -> Unit) {
    val currentReady by rememberUpdatedState(onReady)
    AndroidView(
        factory = { ctx ->
            FrameLayout(ctx).apply {
                runCatching {
                    addView(SakugaWeb(ctx, true) { currentReady(it) }, FrameLayout.LayoutParams(-1, -1))
                }.onFailure { currentReady(false) }
            }
        },
        modifier = Modifier.fillMaxWidth().requiredHeight(208.dp).offset(y = (-52).dp),
        onRelease = { holder ->
            val web = holder.getChildAt(0) as? SakugaWeb
            holder.removeAllViews()
            web?.release()
        },
        update = { holder ->
            (holder.getChildAt(0) as? SakugaWeb)?.sync(position,buffer,time,down)
        }
    )
}
