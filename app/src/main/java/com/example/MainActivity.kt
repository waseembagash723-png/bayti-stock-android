package com.example

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.navigation.BaytiApp
import com.example.ui.theme.BaytiStockTheme
import com.example.ui.theme.LocalBaytiColors
import com.startapp.sdk.ads.splash.SplashConfig
import com.startapp.sdk.adsbase.AutoInterstitialPreferences
import com.startapp.sdk.adsbase.StartAppAd
import com.startapp.sdk.adsbase.StartAppSDK

private const val CRASH_PREFS = "bayti_debug_crash_prefs"
private const val KEY_LAST_CRASH = "last_crash_trace"
private const val STARTIO_APP_ID = "211620115"

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (BuildConfig.DEBUG) {
            installDebugCrashRecorder(applicationContext)
        }

        runCatching {
            enableEdgeToEdge(
                statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
                navigationBarStyle = SystemBarStyle.auto(
                    android.graphics.Color.TRANSPARENT,
                    android.graphics.Color.TRANSPARENT,
                ),
            )
        }.onFailure { err ->
            Log.w("MainActivity", "enableEdgeToEdge fallback: ${err.message}")
        }

        runCatching {
            StartAppSDK.setTestAdsEnabled(false)
            StartAppSDK.init(this, STARTIO_APP_ID, true)
            StartAppAd.enableAutoInterstitial()
            StartAppAd.setAutoInterstitialPreferences(
                AutoInterstitialPreferences()
                    .setSecondsBetweenAds(60)
                    .setActivitiesBetweenAds(3),
            )
            StartAppAd.showSplash(
                this,
                savedInstanceState,
                SplashConfig()
                    .setAppName(getString(R.string.app_name))
                    .setLogo(R.drawable.img_brand_mark)
                    .setOrientation(SplashConfig.Orientation.PORTRAIT),
            )
        }.onFailure { err ->
            Log.w("MainActivity", "StartAppSDK init skipped: ${err.message}")
        }

        val previousCrash = if (BuildConfig.DEBUG) consumeSavedCrash(applicationContext) else null

        setContent {
            var crashReport by remember { mutableStateOf(previousCrash) }
            val activeCrash = crashReport
            if (activeCrash != null) {
                BaytiStockTheme(isArabic = true) {
                    DebugCrashRecoveryScreen(
                        trace = activeCrash,
                        onRetry = { crashReport = null },
                    )
                }
            } else {
                BaytiApp()
            }
        }
    }

    companion object {
        @Volatile
        private var handlerInstalled = false

        @SuppressLint("ApplySharedPref")
        private fun installDebugCrashRecorder(appContext: Context) {
            if (handlerInstalled) return
            handlerInstalled = true
            val previous = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val summary = buildString {
                        appendLine("${throwable.javaClass.name}: ${throwable.message}")
                        throwable.stackTrace.take(12).forEach { frame ->
                            appendLine("  at $frame")
                        }
                        var cause = throwable.cause
                        var depth = 0
                        while (cause != null && depth < 3) {
                            appendLine("Caused by: ${cause.javaClass.name}: ${cause.message}")
                            cause.stackTrace.take(6).forEach { frame ->
                                appendLine("  at $frame")
                            }
                            cause = cause.cause
                            depth++
                        }
                    }.take(3500)
                    appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
                        .edit()
                        .putString(KEY_LAST_CRASH, summary)
                        .commit()
                }
                previous?.uncaughtException(thread, throwable)
            }
        }

        @SuppressLint("ApplySharedPref")
        private fun consumeSavedCrash(appContext: Context): String? = runCatching {
            val prefs = appContext.getSharedPreferences(CRASH_PREFS, Context.MODE_PRIVATE)
            val saved = prefs.getString(KEY_LAST_CRASH, null)?.takeIf { it.isNotBlank() }
            if (saved != null) {
                prefs.edit().remove(KEY_LAST_CRASH).commit()
            }
            saved
        }.getOrNull()
    }
}

@Composable
private fun DebugCrashRecoveryScreen(
    trace: String,
    onRetry: () -> Unit,
) {
    val context = LocalContext.current
    val ext = LocalBaytiColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ext.headerEnd)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "حدث خطأ غير متوقع في التشغيل السابق",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
        )
        Text(
            text = "يمكنك نسخ التفاصيل التالية وإرسالها لإصلاح المشكلة فوراً، أو الضغط على إعادة المحاولة لفتح التطبيق.",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White.copy(alpha = 0.85f),
        )
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
        ) {
            Text(
                text = trace,
                color = MaterialTheme.colorScheme.error,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            )
        }
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedButton(
                onClick = {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("KhazinBaytiCrash", trace))
                    Toast.makeText(context, "تم نسخ تفاصيل الخطأ", Toast.LENGTH_SHORT).show()
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("crash_copy_button"),
            ) {
                Text("نسخ الخطأ", color = Color.White)
            }
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .weight(1f)
                    .testTag("crash_retry_button"),
            ) {
                Text("إعادة المحاولة")
            }
        }
    }
}
