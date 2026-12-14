package com.dayl.app.ui.screens

import android.annotation.SuppressLint
import android.util.Log
import android.graphics.Bitmap
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.dayl.app.BuildConfig
import com.dayl.app.R
import com.dayl.core.ui.theme.DaylPalette
import org.json.JSONObject

data class CapturedStream(val url: String, val headers: Map<String, String>)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun SniffScreen(
    onDownload: (url: String, headersJson: String) -> Unit,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    var address by remember { mutableStateOf("") }
    var input by remember { mutableStateOf(address) }
    var webView by remember { mutableStateOf<WebView?>(null) }
    val captured = remember { mutableStateListOf<CapturedStream>() }

    fun capture(url: String, headers: Map<String, String> = emptyMap()) {
        if (!isMediaUrl(url)) return
        if (captured.any { it.url == url }) return
        captured.add(0, CapturedStream(url, headers))
    }

    fun runScan(view: WebView) {
        view.evaluateJavascript(SCAN_JS) { result ->
            val base = view.url ?: address
            val found = PageScanner.extract(result, base)
            var added = 0
            found.forEach { url ->
                if (isMediaUrl(url)) {
                    if (captured.none { it.url == url }) {
                        captured.add(0, CapturedStream(url, emptyMap()))
                        added++
                    }
                } else {
                    Log.d("DaylSniff", "scan non-media candidate: $url")
                }
            }
            onMessage(if (added > 0) "扫描到 $added 个新媒体地址" else "未扫描到新媒体地址，可在页面里点播放后再试")
        }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .background(DaylPalette.Card)
                    .border(1.dp, DaylPalette.Line, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                if (input.isEmpty()) {
                    Text("输入网页地址…", fontSize = 12.5.sp, color = DaylPalette.Mute)
                }
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    singleLine = true,
                    textStyle = TextStyle(fontSize = 12.5.sp, color = DaylPalette.Ink),
                    cursorBrush = SolidColor(DaylPalette.Brand),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(DaylPalette.Brand)
                    .clickable {
                        val target = input.trim()
                        if (target.isBlank()) {
                            onMessage("请输入网址")
                        } else {
                            address = target
                            webView?.loadUrl(address)
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text("打开", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Box(
                Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(DaylPalette.Card)
                    .border(1.dp, DaylPalette.Brand, RoundedCornerShape(10.dp))
                    .clickable { webView?.let { runScan(it) } }
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text("扫描", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Brand)
            }
        }

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.mediaPlaybackRequiresUserGesture = false
                    addJavascriptInterface(object {
                        @JavascriptInterface
                        fun capture(url: String) {
                            post { capture(url) }
                        }
                    }, "daylBridge")
                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val url = request?.url?.toString() ?: return null
                            if (BuildConfig.DEBUG) Log.d("DaylSniff", "request: $url")
                            if (isMediaUrl(url)) {
                                val headers = request.requestHeaders ?: emptyMap()
                                view?.post { capture(url, headers) }
                            }
                            return null
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            if (url != null && url != "about:blank") {
                                address = url
                                input = url
                            }
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            if (url == null || url == "about:blank") return
                            view?.evaluateJavascript(HOOK_JS, null)
                            view?.postDelayed({ view.let { runScan(it) } }, 1500)
                        }
                    }
                    if (address.isNotBlank()) loadUrl(address) else loadUrl("about:blank")
                }.also { webView = it }
            },
            update = { },
            modifier = Modifier.weight(1f)
        )

        Column(
            Modifier
                .fillMaxWidth()
                .background(DaylPalette.Card)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("已捕获 ${captured.size} 个媒体流", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Ink2)
                Spacer(Modifier.weight(1f))
                Text("仅点播 · 有权内容", fontSize = 11.sp, color = DaylPalette.Sub)
            }
            if (captured.isEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("在页面里播放视频，这里会出现可下载的媒体地址", fontSize = 11.5.sp, color = DaylPalette.Sub)
            } else {
                Column(
                    Modifier
                        .height(150.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    captured.forEach { stream ->
                        CapturedRow(stream) {
                            onDownload(stream.url, toHeadersJson(stream.headers))
                        }
                    }
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webView?.apply {
                stopLoading()
                destroy()
            }
            webView = null
        }
    }
}

@Composable
private fun CapturedRow(stream: CapturedStream, onDownload: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            painterResource(R.drawable.ic_play),
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = DaylPalette.Sniff
        )
        Text(
            stream.url,
            modifier = Modifier.weight(1f),
            fontSize = 11.5.sp,
            color = DaylPalette.Ink2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Box(
            Modifier
                .clip(RoundedCornerShape(8.dp))
                .border(1.dp, DaylPalette.Sniff, RoundedCornerShape(8.dp))
                .clickable(onClick = onDownload)
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text("下载", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = DaylPalette.Sniff)
        }
    }
}

private fun isMediaUrl(url: String): Boolean {
    val path = url.substringBefore('?').substringBefore('#').lowercase()
    return path.contains(".m3u8") || path.contains(".mpd") || path.contains(".mp4")
}

private fun toHeadersJson(headers: Map<String, String>): String {
    val json = JSONObject()
    listOf("Referer", "User-Agent", "Cookie", "Origin").forEach { key ->
        headers.entries.firstOrNull { it.key.equals(key, ignoreCase = true) }?.let {
            json.put(it.key, it.value)
        }
    }
    return json.toString()
}

private const val HOOK_JS = """
(function(){
  if (window.__daylHooked) return;
  window.__daylHooked = true;
  try {
    const origFetch = window.fetch;
    window.fetch = function(...args){
      try { if (args[0]) window.daylBridge.capture(String(args[0])); } catch(e) {}
      return origFetch.apply(this, args);
    };
    const origOpen = XMLHttpRequest.prototype.open;
    XMLHttpRequest.prototype.open = function(method, url){
      try { if (url) window.daylBridge.capture(String(url)); } catch(e) {}
      return origOpen.apply(this, arguments);
    };
  } catch(e) {}
})();
"""
private const val SCAN_JS = """
(function(){
  var perf = [];
  try { performance.getEntriesByType('resource').forEach(function(e){ perf.push(e.name); }); } catch(e) {}
  var frames = [];
  document.querySelectorAll('iframe').forEach(function(f){ if (f.src) frames.push(f.src); });
  var extra = '';
  document.querySelectorAll('iframe').forEach(function(f){
    try { if (f.contentDocument && f.contentDocument.documentElement) extra += '\n' + f.contentDocument.documentElement.outerHTML; } catch(e) {}
  });
  return JSON.stringify({ html: document.documentElement.outerHTML + extra, perf: perf, iframes: frames });
})();
"""