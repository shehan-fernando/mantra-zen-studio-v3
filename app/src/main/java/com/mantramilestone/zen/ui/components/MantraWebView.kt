package com.mantramilestone.zen.ui.components

import android.annotation.SuppressLint
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.mantramilestone.zen.bridge.WebViewZenObserverScript
import com.mantramilestone.zen.bridge.ZenBridge

const val MANTRA_WEB_APP_URL = "https://mantra-milestone-keeper.lovable.app"

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun MantraWebView(
    modifier: Modifier = Modifier,
    initialUrl: String = MANTRA_WEB_APP_URL,
    zenBridge: ZenBridge,
    onWebViewReady: (WebView) -> Unit,
    onPageLoaded: (WebView) -> Unit,
    onLoadingChanged: (Boolean) -> Unit,
    onFileChooserRequested: (ValueCallback<Array<Uri>>, WebChromeClient.FileChooserParams) -> Unit,
    onCustomFullscreenChanged: (View?, WebChromeClient.CustomViewCallback?) -> Unit
) {
    AndroidView(
        modifier = modifier,
        factory = { context ->
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#140B0D"))

                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    allowFileAccess = false
                    allowContentAccess = true
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    setSupportZoom(false)
                    cacheMode = if (isOnline(context)) {
                        WebSettings.LOAD_DEFAULT
                    } else {
                        WebSettings.LOAD_CACHE_ELSE_NETWORK
                    }
                }

                addJavascriptInterface(zenBridge, "AndroidBridge")

                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        onLoadingChanged(false)
                        if (view != null) {
                            view.evaluateJavascript(WebViewZenObserverScript.SCRIPT, null)
                            onPageLoaded(view)
                        }
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        return false
                    }
                }

                webChromeClient = object : WebChromeClient() {
                    override fun onShowFileChooser(
                        webView: WebView?,
                        filePathCallback: ValueCallback<Array<Uri>>?,
                        fileChooserParams: FileChooserParams?
                    ): Boolean {
                        if (filePathCallback != null && fileChooserParams != null) {
                            onFileChooserRequested(filePathCallback, fileChooserParams)
                            return true
                        }
                        return false
                    }

                    override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                        onCustomFullscreenChanged(view, callback)
                    }

                    override fun onHideCustomView() {
                        onCustomFullscreenChanged(null, null)
                    }
                }

                onWebViewReady(this)
                loadUrl(initialUrl)
            }
        }
    )
}

private fun isOnline(context: Context): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
}
