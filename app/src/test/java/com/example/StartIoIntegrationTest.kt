package com.example

import com.startapp.sdk.ads.banner.Banner
import com.startapp.sdk.ads.banner.BannerListener
import com.startapp.sdk.ads.splash.SplashConfig
import com.startapp.sdk.adsbase.AutoInterstitialPreferences
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class StartIoIntegrationTest {

    @Test
    fun `merged manifest contains internet permissions and startio app id 211620115`() {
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
        assertTrue(
            "Expected com.startapp.sdk.APPLICATION_ID=211620115 in manifest, found=$foundStartIoAppId",
            foundStartIoAppId == "211620115",
        )
    }

    @Test
    fun `startio live sdk splash auto interstitial and banner apis are bundled`() {
        val initMethod = StartAppSDK::class.java.methods.firstOrNull {
            it.name == "init" && it.parameterTypes.size == 3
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
        val splashConfig = SplashConfig()

        assertNotNull("StartAppSDK.init(Context, String, Boolean) not found", initMethod)
        assertNotNull("StartAppAd.showSplash(Activity, Bundle, SplashConfig) not found", showSplashMethod)
        assertNotNull("StartAppAd.enableAutoInterstitial() not found", enableAutoMethod)
        assertNotNull("StartAppAd.setAutoInterstitialPreferences not found", prefsMethod)
        assertNotNull("Banner(Context, BannerListener) constructor not found", bannerCtor)
        assertNotNull("SplashConfig instantiation failed", splashConfig)
    }

    @Test
    fun `main activity disables test ads and uses live app id 211620115`() {
        val mainActivityCandidates = listOf(
            File("src/main/java/com/example/MainActivity.kt"),
            File("app/src/main/java/com/example/MainActivity.kt"),
        )
        val source = mainActivityCandidates.firstOrNull { it.exists() }?.readText()
        assertNotNull("Expected MainActivity.kt to exist", source)
        val text = source!!

        assertFalse("Test ads must NOT be enabled", text.contains("setTestAdsEnabled(true)"))
        assertFalse("BuildConfig.DEBUG test ads must be removed", text.contains("setTestAdsEnabled(BuildConfig.DEBUG)"))
        assertTrue("Expected live App ID 211620115", text.contains("211620115"))
        assertTrue("Expected enableAutoInterstitial", text.contains("StartAppAd.enableAutoInterstitial()"))
        assertTrue("Expected setSecondsBetweenAds(60)", text.contains("setSecondsBetweenAds(60)"))
        assertTrue("Expected setActivitiesBetweenAds(3)", text.contains("setActivitiesBetweenAds(3)"))
        assertTrue("Expected StartAppAd.showSplash", text.contains("StartAppAd.showSplash("))
    }
}
