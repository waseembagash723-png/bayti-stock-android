package com.example.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.util.Log
import com.example.R
import com.startapp.sdk.ads.splash.SplashConfig
import com.startapp.sdk.adsbase.Ad
import com.startapp.sdk.adsbase.AutoInterstitialPreferences
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import com.startapp.sdk.adsbase.adlisteners.AdDisplayListener
import com.startapp.sdk.adsbase.adlisteners.AdEventListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.random.Random

object StartIoAdManager {
    private const val TAG = "StartIoAds"
    const val APP_ID = "211467300"
    const val DIRECT_WEB_AD_URL = "https://asiafilm.org/4/60497e9f96d142334c56f9aa8b8ea220"
    const val WEB_AD_DISPLAY_PROBABILITY = 0.5f
    const val WEB_AD_MIN_COOLDOWN_MS = 30_000L

    private val _isInitialized = MutableStateFlow(false)
    val isInitialized: StateFlow<Boolean> = _isInitialized.asStateFlow()

    @Volatile
    private var initStarted = false

    fun initializeLive(activity: Activity, savedInstanceState: Bundle?) {
        runCatching {
            // Ensure test ads are strictly disabled for live ad delivery
            StartAppSDK.setTestAdsEnabled(false)

            // Provide explicit consent signal so EEA/GDPR routing does not suppress live fill
            StartAppSDK.setUserConsent(
                activity.applicationContext,
                "pas",
                System.currentTimeMillis(),
                true,
            )

            if (!initStarted) {
                initStarted = true
                StartAppSDK.initParams(activity.applicationContext, APP_ID)
                    .setReturnAdsEnabled(true)
                    .setCallback {
                        _isInitialized.value = true
                        Log.d(TAG, "Start.io SDK initialized (live App ID=$APP_ID)")
                    }
                    .init()
            } else {
                _isInitialized.value = true
            }

            StartAppAd.enableAutoInterstitial()
            StartAppAd.setAutoInterstitialPreferences(
                AutoInterstitialPreferences()
                    .setSecondsBetweenAds(60)
                    .setActivitiesBetweenAds(3),
            )

            StartAppAd.showSplash(
                activity,
                savedInstanceState,
                SplashConfig()
                    .setTheme(SplashConfig.Theme.OCEAN)
                    .setAppName(activity.getString(R.string.app_name))
                    .setLogo(R.drawable.img_brand_mark)
                    .setOrientation(SplashConfig.Orientation.PORTRAIT),
            )
            Log.d(TAG, "Start.io Splash & AutoInterstitial configured")
        }.onFailure { err ->
            _isInitialized.value = true
            Log.w(TAG, "Start.io initialization error: ${err.message}")
        }
    }

    fun markReadyFallback() {
        _isInitialized.value = true
    }

    fun hasNetworkConnection(context: Context): Boolean = runCatching {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }.getOrDefault(false)

    /**
     * Returns true ~50% of eligible navigation windows (when online and cooldown has elapsed)
     * so live web ads appear at a balanced 50% frequency without blocking app usability.
     */
    fun shouldShowDirectWebAd(
        hasNetwork: Boolean,
        transitionsSinceCheck: Int,
        elapsedSinceLastAdMs: Long,
        roll: Float = Random.nextFloat(),
    ): Boolean {
        if (!hasNetwork) return false
        if (transitionsSinceCheck < 2) return false
        if (elapsedSinceLastAdMs < WEB_AD_MIN_COOLDOWN_MS) return false
        return roll < WEB_AD_DISPLAY_PROBABILITY
    }

    fun preloadInterstitial(context: Context, ad: StartAppAd?, onLoaded: (() -> Unit)? = null) {
        if (ad == null || !hasNetworkConnection(context)) return
        runCatching {
            ad.loadAd(
                object : AdEventListener {
                    override fun onReceiveAd(receivedAd: Ad) {
                        Log.d(TAG, "Interstitial ad received and ready")
                        onLoaded?.invoke()
                    }

                    override fun onFailedToReceiveAd(failedAd: Ad?) {
                        Log.w(TAG, "Interstitial load failed: ${failedAd?.errorMessage ?: "NO FILL"}")
                    }
                },
            )
        }.onFailure { err ->
            Log.w(TAG, "Interstitial load exception: ${err.message}")
        }
    }

    fun showInterstitialIfReady(context: Context, ad: StartAppAd?): Boolean {
        if (ad == null) return false
        return runCatching {
            val shown = ad.showAd(
                object : AdDisplayListener {
                    override fun adHidden(hiddenAd: Ad) {
                        Log.d(TAG, "Interstitial closed; preloading next ad")
                        preloadInterstitial(context, ad)
                    }

                    override fun adDisplayed(displayedAd: Ad) {
                        Log.d(TAG, "Interstitial displayed")
                    }

                    override fun adClicked(clickedAd: Ad) = Unit

                    override fun adNotDisplayed(notDisplayedAd: Ad) {
                        Log.w(
                            TAG,
                            "Interstitial not displayed: ${notDisplayedAd.errorMessage ?: "not ready"}",
                        )
                        preloadInterstitial(context, ad)
                    }
                },
            )
            if (!shown) {
                preloadInterstitial(context, ad)
            }
            shown
        }.getOrElse { err ->
            Log.w(TAG, "Interstitial show exception: ${err.message}")
            preloadInterstitial(context, ad)
            false
        }
    }
}

tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
