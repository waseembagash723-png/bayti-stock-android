package com.example.ui.components

import android.util.Log
import android.view.View
import android.view.ViewGroup
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener

/**
 * Displays a Start.io Banner ad above bottom navigation when an ad is received,
 * and collapses cleanly to 0 height when offline or when no fill is available.
 */
@Composable
fun StartIoBannerAd(
    modifier: Modifier = Modifier,
) {
    var hasLoadedAd by remember { mutableStateOf(false) }
    var sdkFailedToInstantiate by remember { mutableStateOf(false) }

    if (sdkFailedToInstantiate) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .testTag("startio_banner_container"),
        contentAlignment = Alignment.Center,
    ) {
        AnimatedVisibility(visible = hasLoadedAd) {
            Box(modifier = Modifier.padding(vertical = 2.dp))
        }
        AndroidView(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("startio_banner_view"),
            factory = { ctx ->
                runCatching {
                    Banner(
                        ctx,
                        object : BannerListener {
                            override fun onReceiveAd(banner: View?) {
                                hasLoadedAd = true
                                banner?.visibility = View.VISIBLE
                            }

                            override fun onFailedToReceiveAd(banner: View?) {
                                hasLoadedAd = false
                                banner?.visibility = View.GONE
                            }

                            override fun onImpression(banner: View?) = Unit

                            override fun onClick(banner: View?) = Unit
                        },
                    ).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                        )
                        visibility = View.GONE
                    }
                }.getOrElse { err ->
                    Log.w("StartIoBannerAd", "Banner init fallback: ${err.message}")
                    sdkFailedToInstantiate = true
                    View(ctx).apply { visibility = View.GONE }
                }
            },
            update = { view ->
                view.visibility = if (hasLoadedAd) View.VISIBLE else View.GONE
            },
        )
    }
}
