package com.example

import com.example.ads.StartIoAdManager
import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener
import com.startapp.sdk.ads.splash.SplashConfig
import com.startapp.sdk.adsbase.AutoInterstitialPreferences
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StartIoIntegrationTest {

    @Test
    fun `merged manifest contains internet permissions and startio app id 211467300`() {
        val candidates = listOf(
            File("build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml"),
            File("app/build/intermediates/merged_manifests/debug/processDebugManifest/AndroidManifest.xml"),
            File("src/main/AndroidManifest.xml"),
            File("app/src/main/AndroidManifest.xml"),
        )
        val manifestFile = candidates.firstOrNull { it.exists() }
        assertNotNull("Expected AndroidManifest.xml to exist", manifestFile)

        val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(manifestFile)
        val permissions = mutableSetOf<String>()
        val permNodes = doc.getElementsByTagName("uses-permission")
        for (i in 0 until permNodes.length) {
            val attr = permNodes.item(i).attributes?.getNamedItem("android:name")?.nodeValue
            if (!attr.isNullOrBlank()) permissions.add(attr)
        }

        assertTrue("INTERNET permission missing", permissions.contains("android.permission.INTERNET"))
        assertTrue(
            "ACCESS_NETWORK_STATE permission missing",
            permissions.contains("android.permission.ACCESS_NETWORK_STATE"),
        )
        assertTrue(
            "AD_ID permission missing",
            permissions.contains("com.google.android.gms.permission.AD_ID"),
        )

        val metaNodes = doc.getElementsByTagName("meta-data")
        var foundStartIoAppId: String? = null
        for (i in 0 until metaNodes.length) {
            val attrs = metaNodes.item(i).attributes ?: continue
            val name = attrs.getNamedItem("android:name")?.nodeValue
            if (name == "com.startapp.sdk.APPLICATION_ID") {
                foundStartIoAppId = attrs.getNamedItem("android:value")?.nodeValue
            }
        }
        assertEquals("211467300", foundStartIoAppId)
    }

    @Test
    fun `startio live sdk splash auto interstitial and banner apis are bundled`() {
        val initParamsMethod = StartAppSDK::class.java.methods.firstOrNull {
            it.name == "initParams" && it.parameterTypes.size == 2
        }
        val consentMethod = StartAppSDK::class.java.methods.firstOrNull {
            it.name == "setUserConsent" && it.parameterTypes.size == 4
        }
        val showSplashMethod = StartAppAd::class.java.methods.firstOrNull {
            it.name == "showSplash" && it.parameterTypes.size == 3
        }
        val enableAutoMethod = StartAppAd::class.java.methods.firstOrNull {
            it.name == "enableAutoInterstitial" && it.parameterTypes.isEmpty()
        }
        val prefsMethod = StartAppAd::class.java.methods.firstOrNull {
            it.name == "setAutoInterstitialPreferences" &&
                it.parameterTypes.size == 1 &&
                it.parameterTypes[0] == AutoInterstitialPreferences::class.java
        }
        val bannerCtor = Banner::class.java.constructors.firstOrNull { ctor ->
            ctor.parameterTypes.any { it == BannerListener::class.java }
        }
        val loadAdMethod = Banner::class.java.methods.firstOrNull {
            it.name == "loadAd" && it.parameterTypes.isEmpty()
        }
        val showBannerMethod = Banner::class.java.methods.firstOrNull {
            it.name == "showBanner" && it.parameterTypes.isEmpty()
        }

        assertNotNull("StartAppSDK.initParams(Context, String) not found", initParamsMethod)
        assertNotNull("StartAppSDK.setUserConsent not found", consentMethod)
        assertNotNull("StartAppAd.showSplash(Activity, Bundle, SplashConfig) not found", showSplashMethod)
        assertNotNull("StartAppAd.enableAutoInterstitial() not found", enableAutoMethod)
        assertNotNull("StartAppAd.setAutoInterstitialPreferences not found", prefsMethod)
        assertNotNull("Banner(Context, BannerListener) constructor not found", bannerCtor)
        assertNotNull("Banner.loadAd() not found", loadAdMethod)
        assertNotNull("Banner.showBanner() not found", showBannerMethod)
        assertEquals(SplashConfig.Theme.OCEAN.name, "OCEAN")
    }

    @Test
    fun `startio ad manager disables test ads and configures live app id 211467300`() {
        assertEquals("211467300", StartIoAdManager.APP_ID)

        val candidates = listOf(
            File("src/main/java/com/example/ads/StartIoAdManager.kt"),
            File("app/src/main/java/com/example/ads/StartIoAdManager.kt"),
        )
        val managerSource = candidates.firstOrNull { it.exists() }?.readText()
        assertNotNull("Expected StartIoAdManager.kt to exist", managerSource)
        val text = managerSource!!

        assertFalse("Test ads must NOT be enabled", text.contains("setTestAdsEnabled(true)"))
        assertFalse("BuildConfig.DEBUG test ads must not exist", text.contains("setTestAdsEnabled(BuildConfig.DEBUG)"))
        assertTrue("Expected setTestAdsEnabled(false)", text.contains("setTestAdsEnabled(false)"))
        assertTrue("Expected live App ID 211467300", text.contains("211467300"))
        assertTrue("Expected initParams live init", text.contains("StartAppSDK.initParams("))
        assertTrue("Expected setUserConsent", text.contains("StartAppSDK.setUserConsent("))
        assertTrue("Expected StartAppAd.enableAutoInterstitial()", text.contains("StartAppAd.enableAutoInterstitial()"))
        assertTrue("Expected setSecondsBetweenAds(60)", text.contains("setSecondsBetweenAds(60)"))
        assertTrue("Expected setActivitiesBetweenAds(3)", text.contains("setActivitiesBetweenAds(3)"))
        assertTrue("Expected StartAppAd.showSplash", text.contains("StartAppAd.showSplash("))
    }

    @Test
    fun `direct web ad url and 50 percent scheduling behave accurately`() {
        assertEquals(
            "https://asiafilm.org/4/60497e9f96d142334c56f9aa8b8ea220",
            StartIoAdManager.DIRECT_WEB_AD_URL,
        )
        assertEquals(0.5f, StartIoAdManager.WEB_AD_DISPLAY_PROBABILITY)

        // Must not show offline
        assertFalse(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = false,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 60_000L,
                roll = 0.1f,
            ),
        )
        // Must respect transition count and cooldown
        assertFalse(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 1,
                elapsedSinceLastAdMs = 60_000L,
                roll = 0.1f,
            ),
        )
        assertFalse(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 10_000L,
                roll = 0.1f,
            ),
        )
        // 50% deterministic alternating cycles (even = show, odd = skip)
        assertTrue(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 30_000L,
                eligibleCycleIndex = 0,
            ),
        )
        assertFalse(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 30_000L,
                eligibleCycleIndex = 1,
            ),
        )
        assertTrue(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 30_000L,
                eligibleCycleIndex = 2,
            ),
        )
        // Explicit roll threshold (< 0.5f shows, >= 0.5f skips)
        assertTrue(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 30_000L,
                roll = 0.49f,
            ),
        )
        assertFalse(
            StartIoAdManager.shouldShowDirectWebAd(
                hasNetwork = true,
                transitionsSinceCheck = 2,
                elapsedSinceLastAdMs = 30_000L,
                roll = 0.50f,
            ),
        )
    }
}
