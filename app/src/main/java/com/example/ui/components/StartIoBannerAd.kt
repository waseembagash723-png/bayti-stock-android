package com.example.ui.components

import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ads.StartIoAdManager
import com.example.ads.findActivity
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener
import kotlinx.coroutines.delay

/**
 * Displays a Start.io Banner ad above the bottom navigation bar.
 * Instantiates Banner once after SDK initialization so Banner's constructor
 * performs a single clean ad request without duplicate loadAd() calls.
 */
@Composable
fun StartIoBannerAd(
    modifier: Modifier = Modifier,
) {
    val localContext = LocalContext.current
    val isSdkReady by StartIoAdManager.isInitialized.collectAsStateWithLifecycle()
    val hasNetwork = remember(localContext) { StartIoAdManager.hasNetworkConnection(localContext) }
    val isEmulator = remember { StartIoAdManager.isAndroidEmulator() }
    var hasLoadedAd by remember { mutableStateOf(false) }
    var sdkFailedToInstantiate by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        delay(1500)
        StartIoAdManager.markReadyFallback()
    }

    if (isEmulator || !isSdkReady || !hasNetwork || sdkFailedToInstantiate) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (hasLoadedAd) {
                    Modifier
                        .wrapContentHeight()
                        .padding(vertical = 2.dp)
                } else {
                    Modifier
                        .height(1.dp)
                        .alpha(0f)
                },
            )
            .testTag("startio_banner_container"),
        contentAlignment = Alignment.Center,
    ) {
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("startio_banner_view"),
            factory = { ctx ->
                val hostContext = ctx.findActivity() ?: localContext.findActivity() ?: ctx
                runCatching {
                    Banner(
                        hostContext,
                        object : BannerListener {
                            override fun onReceiveAd(banner: View?) {
                                hasLoadedAd = true
                                (banner as? Banner)?.showBanner()
                                Log.d("StartIoAds", "Banner ad received and shown")
                            }

                            override fun onFailedToReceiveAd(banner: View?) {
                                hasLoadedAd = false
                                val reason = (banner as? Banner)?.errorMessage ?: "NO FILL"
                                Log.w("StartIoAds", "Banner waiting for fill: $reason")
                            }

                            override fun onImpression(banner: View?) = Unit

                            override fun onClick(banner: View?) = Unit
                        },
                    ).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                        visibility = View.VISIBLE
                    }
                }.getOrElse { err ->
                    Log.w("StartIoAds", "Banner init fallback: ${err.message}")
                    sdkFailedToInstantiate = true
                    View(ctx).apply { visibility = View.GONE }
                }
            },
            update = { view ->
                if (hasLoadedAd && view is Banner) {
                    view.showBanner()
                }
            },
        )
    }
}
