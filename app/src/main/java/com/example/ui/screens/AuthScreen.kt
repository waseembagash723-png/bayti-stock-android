package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.R
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.getAppSigningSha1
import com.example.data.firebase.onGoogleSignInClicked
import com.example.ui.components.BaytiBrandEmblem
import com.example.ui.components.EmeraldGradientButton
import com.example.ui.theme.LocalBaytiColors

@Composable
fun AuthScreen(
    isArabic: Boolean,
    isFirebaseConfigured: Boolean = true,
    onToggleLanguage: (String) -> Unit,
    onSignedIn: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val ext = LocalBaytiColors.current

    var checkingAuto by remember(isFirebaseConfigured) { mutableStateOf(isFirebaseConfigured) }
    var signingIn by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(isFirebaseConfigured) {
        if (!isFirebaseConfigured) {
            checkingAuto = false
            return@LaunchedEffect
        }
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                checkingAuto = false
                onSignedIn()
            },
            onUnauthenticated = {
                checkingAuto = false
            },
            scope = scope,
        )
    }

    fun triggerGoogleSignIn() {
        if (signingIn || checkingAuto) return
        errorMsg = null
        signingIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                signingIn = false
                onSignedIn()
            },
            onAuthError = { msg ->
                signingIn = false
                errorMsg = msg
            },
            scope = scope,
            onAuthCancelled = {
                signingIn = false
                val shaHint = if (BuildConfig.DEBUG) {
                    getAppSigningSha1(context)?.let { "\nSHA-1: $it" }.orEmpty()
                } else {
                    ""
                }
                errorMsg = if (isArabic) {
                    "لم يكتمل تسجيل الدخول. حاول مرة أخرى، وإذا لم تظهر نافذة حسابات Google فتأكد من مطابقة شهادة التوقيع في Firebase.$shaHint"
                } else {
                    "Sign-in was cancelled. Please try again. If no Google account picker appeared, verify this APK's SHA-1 is registered in Firebase.$shaHint"
                }
            },
        )
    }

    val canvasTopBg = if (ext.isDark) ext.headerEnd else Color(0xFF044B29)
    val canvasMidBg = if (ext.isDark) ext.headerStart else Color(0xFF107A46)
    val canvasSoftBg = if (ext.isDark) MaterialTheme.colorScheme.background else Color(0xFFF6F8F5)
    val canvasBottomBg = ext.welcomeBottomBg

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.00f to canvasTopBg,
                        0.17f to canvasMidBg,
                        0.32f to canvasSoftBg,
                        0.82f to canvasSoftBg,
                        1.00f to canvasBottomBg,
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Subtle language toggle pill in top corner
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.End,
            ) {
                Surface(
                    onClick = { onToggleLanguage(if (isArabic) "en" else "ar") },
                    modifier = Modifier.testTag("auth_language_toggle"),
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.30f)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = if (isArabic) "تبديل اللغة" else "Switch language",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isArabic) "English" else "العربية",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Iconic floating glossy house + leaves + golden checkmark emblem
            BaytiBrandEmblem(
                size = 122.dp,
                showBadgeBackground = false,
            )

            Spacer(Modifier.height(10.dp))

            // Brand Title matching mockup Phone #1 verbatim
            Text(
                text = "مخزون بيتي",
                style = MaterialTheme.typography.displayMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 36.sp,
                ),
                color = if (ext.isDark) Color.White else Color(0xFF0A3D22),
                textAlign = TextAlign.Center,
            )
            Text(
                text = "BAYTI STOCK",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.6.sp,
                ),
                color = if (ext.isDark) ext.goldBright else Color(0xFF0D4E2C),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text = if (isArabic) "مدير مخزون منزلك الذكي" else "Your Smart Home Inventory Manager",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 24.dp),
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isArabic) "سهل . دقيق . مفيد" else "Easy · Accurate · Helpful",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(8.dp))

            // Full-width charming sunny 3D house & lush green garden illustration
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(264.dp),
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_welcome_house),
                    contentDescription = if (isArabic) "منزل مخزون بيتي" else "Bayti Stock home",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                // Soft seamless bottom blend into warm cream button stage
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, canvasSoftBg)
                            )
                        )
                )
                // Soft seamless top blend
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                listOf(canvasSoftBg, Color.Transparent)
                            )
                        )
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (!isFirebaseConfigured) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.statusWarnBg,
                        border = BorderStroke(1.dp, ext.statusWarn.copy(alpha = 0.35f)),
                    ) {
                        Text(
                            text = if (isArabic) {
                                "هذه النسخة بُنيت بدون ملف Firebase (google-services.json). حمّل APK من Google AI Studio (Settings ← Generate APK) أو أضف السر GOOGLE_SERVICES_JSON_BASE64 في GitHub Secrets."
                            } else {
                                "This APK was built without Firebase config (google-services.json). Generate the APK from AI Studio or add GOOGLE_SERVICES_JSON_BASE64 in GitHub Secrets."
                            },
                            color = ext.statusWarn,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                } else if (errorMsg != null) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = ext.statusDangerBg,
                        border = BorderStroke(1.dp, ext.statusDanger.copy(alpha = 0.25f)),
                    ) {
                        Text(
                            text = errorMsg.orEmpty(),
                            color = ext.statusDanger,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                            textAlign = TextAlign.Center,
                        )
                    }
                }

                // Iconic glossy green pill button matching Phone #1: "ابدأ الآن / Get Started"
                EmeraldGradientButton(
                    onClick = ::triggerGoogleSignIn,
                    enabled = !signingIn && !checkingAuto,
                    height = 62.dp,
                    cornerRadius = 31.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("google_sign_in_button"),
                ) {
                    if (signingIn || checkingAuto) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = if (isArabic) "جارٍ التحقق بحساب Google..." else "Signing in with Google...",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color.White),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "G",
                                color = Color(0xFF0A663B),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = if (isArabic) "ابدأ الآن" else "Get Started",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp,
                                ),
                            )
                            Text(
                                text = if (isArabic) "Get Started" else "Continue with Google",
                                color = Color.White.copy(alpha = 0.88f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }

                // Secondary link matching Phone #1: "أو تسجيل الدخول / Login"
                Column(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !signingIn && !checkingAuto, onClick = ::triggerGoogleSignIn)
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .testTag("auth_secondary_login_link"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (isArabic) "أو تسجيل الدخول" else "Or sign in with Google",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Text(
                        text = if (isArabic) "Login" else "Google Account Sync",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Spacer(Modifier.height(10.dp))
            }
        }
    }
}
