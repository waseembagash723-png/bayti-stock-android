package com.example.ui.components

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Message
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * Displays the user's live direct ad URL in a reliable, 50%-height bottom-docked Dialog
 * (avoiding ModalBottomSheet gesture conflicts with WebView scrolling/taps) with a clear
 * Close button, mobile browser compatibility, and WebView redirect guards.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun DirectWebAdSheet(
    adUrl: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    var loadProgress by remember { mutableIntStateOf(0) }
    var hasLoadError by remember { mutableStateOf(false) }
    var reloadNonce by remember { mutableIntStateOf(0) }
    var activeWebView by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                activeWebView?.stopLoading()
                activeWebView?.destroy()
            }
            activeWebView = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
        ),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.42f)),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.50f)
                    .testTag("direct_web_ad_sheet"),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 12.dp,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .navigationBarsPadding(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                            .padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = if (isArabic) "إعلان" else "Ad",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Text(
                                text = if (isArabic) "إعلان مباشر" else "Sponsored Ad",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(adUrl)).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("direct_web_ad_open_external"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInNew,
                                    contentDescription = if (isArabic) "فتح في المتصفح" else "Open in browser",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(2.dp))
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("direct_web_ad_close"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = if (isArabic) "إغلاق الإعلان" else "Close ad",
                                    tint = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }

                    if (loadProgress in 1..99 && !hasLoadError) {
                        LinearProgressIndicator(
                            progress = { loadProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp),
                        )
                    } else {
                        HorizontalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                        )
                    }

                    Box(modifier = Modifier.fillMaxSize()) {
                        if (hasLoadError) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Text(
                                    text = if (isArabic) "تعذّر تحميل الإعلان حالياً" else "Unable to load ad right now",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Spacer(Modifier.height(12.dp))
                                OutlinedButton(
                                    onClick = {
                                        hasLoadError = false
                                        loadProgress = 0
                                        reloadNonce += 1
                                        activeWebView?.loadUrl(adUrl)
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isArabic) "إعادة المحاولة" else "Retry")
                                }
                            }
                        } else {
                            AndroidView(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("direct_web_ad_webview"),
                                factory = { ctx ->
                                    runCatching {
                                        WebView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                            )
                                            runCatching {
                                                CookieManager.getInstance().setAcceptCookie(true)
                                                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                            }
                                            settings.apply {
                                                javaScriptEnabled = true
                                                domStorageEnabled = true
                                                databaseEnabled = true
                                                useWideViewPort = true
                                                loadWithOverviewMode = true
                                                loadsImagesAutomatically = true
                                                javaScriptCanOpenWindowsAutomatically = false
                                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                                allowFileAccess = false
                                                allowContentAccess = false
                                                setSupportMultipleWindows(true)
                                                userAgentString = userAgentString.replace("; wv", "")
                                            }
                                            webChromeClient = object : WebChromeClient() {
                                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                    loadProgress = newProgress
                                                }

                                                override fun onCreateWindow(
                                                    view: WebView?,
                                                    isDialog: Boolean,
                                                    isUserGesture: Boolean,
                                                    resultMsg: Message?,
                                                ): Boolean {
                                                    if (!isUserGesture) return false
                                                    val transport = resultMsg?.obj as? WebView.WebViewTransport
                                                    if (transport != null && view != null) {
                                                        val redirectCatcher = WebView(ctx).apply {
                                                            webViewClient = object : WebViewClient() {
                                                                override fun shouldOverrideUrlLoading(
                                                                    popupView: WebView?,
                                                                    request: WebResourceRequest?,
                                                                ): Boolean {
                                                                    val url = request?.url?.toString()
                                                                    if (!url.isNullOrBlank() &&
                                                                        (url.startsWith("https://") || url.startsWith("http://"))
                                                                    ) {
                                                                        view.loadUrl(url)
                                                                    }
                                                                    popupView?.destroy()
                                                                    return true
                                                                }
                                                            }
                                                        }
                                                        transport.webView = redirectCatcher
                                                        resultMsg.sendToTarget()
                                                        return true
                                                    }
                                                    return false
                                                }
                                            }
                                            webViewClient = object : WebViewClient() {
                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                ): Boolean {
                                                    val uri = request?.url ?: return true
                                                    val scheme = uri.scheme?.lowercase().orEmpty()
                                                    if (scheme == "https" || scheme == "http") {
                                                        return false
                                                    }
                                                    if (request.hasGesture() && (scheme == "market" || scheme == "intent")) {
                                                        runCatching {
                                                            val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            ctx.startActivity(intent)
                                                        }
                                                    }
                                                    return true
                                                }

                                                override fun onReceivedError(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                    error: WebResourceError?,
                                                ) {
                                                    if (request?.isForMainFrame != true) return
                                                    val code = error?.errorCode ?: 0
                                                    // Ignore redirect aborts / unsupported non-web schemes during ad redirects
                                                    val isFatalNetworkFailure = code == ERROR_HOST_LOOKUP ||
                                                        code == ERROR_CONNECT ||
                                                        code == ERROR_TIMEOUT ||
                                                        code == ERROR_IO
                                                    if (isFatalNetworkFailure) {
                                                        hasLoadError = true
                                                    }
                                                    Log.w("DirectWebAd", "WebView main frame notice ($code): ${error?.description}")
                                                }
                                            }
                                            activeWebView = this
                                            loadUrl(adUrl)
                                        }
                                    }.getOrElse { err ->
                                        Log.w("DirectWebAd", "WebView unavailable: ${err.message}")
                                        hasLoadError = true
                                        View(ctx)
                                    }
                                },
                                update = { view ->
                                    if (reloadNonce > 0 && view is WebView && view.url.isNullOrBlank()) {
                                        view.loadUrl(adUrl)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }
    }
}
