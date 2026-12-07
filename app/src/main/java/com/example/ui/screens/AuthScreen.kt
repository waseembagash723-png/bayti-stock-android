package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.BuildConfig
import com.example.data.firebase.attemptAutoSignIn
import com.example.data.firebase.getAppSigningSha1
import com.example.data.firebase.onGoogleSignInClicked
import com.example.ui.components.BaytiBrandEmblem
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(ext.headerEnd, ext.headerStart, MaterialTheme.colorScheme.background)
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top Language Switcher
            Row(
                modifier = Modifier.fillMaxWidth(),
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
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.Language,
                            contentDescription = if (isArabic) "تبديل اللغة" else "Switch language",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = if (isArabic) "English" else "العربية",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Brand Emblem with subtle golden halo
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .clip(RoundedCornerShape(34.dp))
                    .background(ext.goldBright.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                BaytiBrandEmblem(size = 110.dp, showBadgeBackground = true)
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "خزين بيتي",
                style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "KHAZIN BAYTI",
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = ext.goldBright,
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(10.dp))

            Text(
                text = if (isArabic) "كم بقي في بيتي؟ وكم سيكفيني؟"
                else "How much do I have at home?\nAnd how long will it last?",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White.copy(alpha = 0.95f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (isArabic) "كل ما في بيتك، نعرف كميته وكم سيكفيك."
                else "Everything in Your Home. Every Quantity. Every Day.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            // Elevated Sign-In & Highlights Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, ext.cardBorder),
            ) {
                Column(
                    modifier = Modifier.padding(22.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = if (isArabic) "مدير مخزون منزلك الذكي" else "Your Smart Home Inventory Manager",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )

                    AuthFeatureRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = if (isArabic) "تسجيل شامل بالذكاء الاصطناعي" else "Smart Bulk AI Entry",
                        subtitle = if (isArabic) "سجّل كل ما في بيتك في رسالة واحدة" else "Register your entire pantry in one message",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    AuthFeatureRow(
                        icon = Icons.Rounded.Mic,
                        title = if (isArabic) "أوامر صوتية وتصوير فوري" else "Voice & Camera Recognition",
                        subtitle = if (isArabic) "تحدّث بلهجتك أو صوّر المنتجات والفواتير" else "Speak naturally or scan items & receipts",
                        tint = ext.vibrantAccent,
                    )
                    AuthFeatureRow(
                        icon = Icons.Rounded.CameraAlt,
                        title = if (isArabic) "حساب دقيق لمدة الكفاية والصلاحية" else "Exact Depletion & Expiry Math",
                        subtitle = if (isArabic) "تحويل تلقائي للوحدات وتنبيهات قبل النفاد" else "Smart unit conversion & proactive alerts",
                        tint = ext.gold,
                    )
                    AuthFeatureRow(
                        icon = Icons.Rounded.CloudDone,
                        title = if (isArabic) "مزامنة سحابية ومشاركة عائلية" else "Cloud Sync & Shared Households",
                        subtitle = if (isArabic) "بياناتك محمية ومتاحة لجميع أفراد الأسرة" else "Private, synced across all family devices",
                        tint = ext.statusInfo,
                    )

                    Spacer(Modifier.height(4.dp))

                    if (!isFirebaseConfigured) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = ext.statusWarnBg,
                            border = BorderStroke(1.dp, ext.statusWarn.copy(alpha = 0.35f)),
                        ) {
                            Text(
                                text = if (isArabic) {
                                    "هذه النسخة بُنيت من GitHub بدون ملف إعدادات Firebase (google-services.json). لتفعيل تسجيل الدخول بحساب Google: حمّل APK من Google AI Studio (Settings ← Generate APK)، أو أضف السر GOOGLE_SERVICES_JSON في إعدادات GitHub Secrets وأعد البناء."
                                } else {
                                    "This APK was built without Firebase config (google-services.json). To enable Google Sign-In, generate the APK from AI Studio (Settings → Generate APK) or add the GOOGLE_SERVICES_JSON secret in GitHub Secrets and rebuild."
                                },
                                color = ext.statusWarn,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    } else if (errorMsg != null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(14.dp),
                            color = ext.statusDangerBg,
                        ) {
                            Text(
                                text = errorMsg.orEmpty(),
                                color = ext.statusDanger,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(12.dp),
                                textAlign = TextAlign.Center,
                            )
                        }
                    }

                    Button(
                        onClick = {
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
                                        "لم يكتمل تسجيل الدخول. حاول مرة أخرى، وإذا لم تظهر نافذة حسابات Google فتأكد من مطابقة شهادة التوقيع في Firebase (DEBUG_KEYSTORE_BASE64).$shaHint"
                                    } else {
                                        "Sign-in was cancelled. Please try again. If no Google account picker appeared, verify this APK's SHA-1 is registered in Firebase (DEBUG_KEYSTORE_BASE64).$shaHint"
                                    }
                                },
                            )
                        },
                        enabled = !signingIn && !checkingAuto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("google_sign_in_button"),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        if (signingIn || checkingAuto) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.5.dp,
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (isArabic) "جارٍ التحقق..." else "Signing in...",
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
                                    color = Color(0xFF0A5C3B),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = if (isArabic) "ابدأ الآن بحساب Google" else "Continue with Google",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (isArabic) "مخزونك خاص وآمن ومحفوظ في حسابك السحابي"
                            else "Your household inventory is private and synced securely",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AuthFeatureRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tint: Color,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(tint.copy(alpha = 0.13f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(21.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
