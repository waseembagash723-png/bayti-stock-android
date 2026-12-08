package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.domain.engine.ExpirationBucket
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.AlertItem
import com.example.domain.model.AlertSeverity
import com.example.domain.model.CatalogDefaults
import com.example.domain.model.ProductSummary
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.ProductArtwork
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.AlertNotificationHelper

@Composable
fun AlertsScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onOpenProduct: (String) -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current
    var showAll by remember { mutableStateOf(false) }

    fun sendDigest() {
        val sent = AlertNotificationHelper.sendUrgentDigestIfPermitted(context, state.alerts, isAr)
        viewModel.showMessage(
            if (sent) (if (isAr) "تم إرسال إشعار التذكير" else "Reminder notification sent")
            else (if (isAr) "لا توجد تنبيهات نشطة أو إذن الإشعارات غير مفعّل" else "No active alerts or notification permission missing")
        )
    }

    val notifPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) sendDigest()
        else viewModel.showMessage(if (isAr) "يمكنك تفعيل الإشعارات من إعدادات الجهاز" else "Enable notifications from system settings")
    }

    fun triggerReminderNotification() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (ok) sendDigest() else notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            sendDigest()
        }
    }

    val visibleAlerts = remember(state.alerts, showAll) {
        if (showAll || state.alerts.size <= 4) state.alerts else state.alerts.take(4)
    }

    // Real computed household insight grounded exclusively in live inventory records
    val healthyCount = remember(state.summaries) {
        state.summaries.count { s ->
            !s.prediction.isOutOfStock &&
                s.nearestExpiryBucket != ExpirationBucket.EXPIRED &&
                s.nearestExpiryBucket != ExpirationBucket.EXPIRES_TODAY &&
                s.nearestExpiryBucket != ExpirationBucket.WITHIN_3_DAYS &&
                (s.prediction.remainingDays == null || s.prediction.remainingDays > 7.0)
        }
    }
    val monthlyEst = remember(state.summaries, state.transactions, state.customUnits) {
        state.periodReport().estimatedMonthlyCost
    }
    val currency = remember(state.activeCurrency, isAr) {
        CatalogDefaults.findCurrency(state.activeCurrency).symbol(isAr)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Clean pure-white / warm-canvas top header matching mockup Phone #5
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 14.dp),
        ) {
            if (onBack != null) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .size(48.dp)
                        .testTag("alerts_back"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (isAr) "رجوع" else "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.Center),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = if (isAr) "التنبيهات" else "Alerts",
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 26.sp,
                    ),
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Box(contentAlignment = Alignment.TopEnd) {
                    Icon(
                        imageVector = Icons.Rounded.Notifications,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(32.dp),
                    )
                    if (state.alerts.isNotEmpty()) {
                        Box(
                            modifier = Modifier
                                .offset(x = 3.dp, y = (-3).dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(ext.statusDanger)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = state.alerts.size.coerceAtMost(99).toString(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 10.sp,
                                ),
                                color = Color.White,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            if (state.alerts.isNotEmpty()) {
                IconButton(
                    onClick = { triggerReminderNotification() },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .size(48.dp)
                        .testTag("alerts_send_notif_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = if (isAr) "إرسال إشعار تذكير" else "Send reminder",
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        if (state.alerts.isEmpty()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (state.summaries.isNotEmpty()) {
                    item {
                        InsightGradientCard(
                            title = if (isAr) "معلومة مفيدة" else "Helpful Insight",
                            body = if (isAr) {
                                buildString {
                                    append("مخزون بيتك مستقر! لديك $healthyCount من أصل ${state.summaries.size} صنف بحالة آمنة")
                                    if (monthlyEst > 0.0) {
                                        append(" • التقدير الشهري ${MeasurementEngine.formatQuantity(monthlyEst, 0)} $currency")
                                    }
                                }
                            } else {
                                buildString {
                                    append("Your stock looks great! $healthyCount of ${state.summaries.size} items are well stocked")
                                    if (monthlyEst > 0.0) {
                                        append(" • Est. ${MeasurementEngine.formatQuantity(monthlyEst, 0)} $currency/mo")
                                    }
                                }
                            },
                            modifier = Modifier.widthIn(max = 600.dp),
                        )
                    }
                }
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.NotificationsNone,
                        title = if (isAr) "لا توجد تنبيهات عاجلة" else "All Clear!",
                        body = if (isAr) {
                            "لا توجد منتجات منخفضة أو قريبة من انتهاء الصلاحية حالياً."
                        } else {
                            "No low-stock or expiring items need your attention right now."
                        },
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                items(visibleAlerts, key = { it.id }) { alert ->
                    val summary = remember(state.summaries, alert.productId) {
                        state.summaryFor(alert.productId)
                    }
                    val catIconKey = remember(state.allCategories, summary?.product?.categoryId) {
                        val cid = summary?.product?.categoryId
                        state.allCategories.firstOrNull { it.id == cid }?.iconKey ?: "other"
                    }
                    MockupAlertCard(
                        alert = alert,
                        summary = summary,
                        categoryIconKey = catIconKey,
                        isArabic = isAr,
                        onClick = { onOpenProduct(alert.productId) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 600.dp)
                            .testTag("alert_card_${alert.id}"),
                    )
                }

                // Helpful computed insight card (mint gradient + glowing bulb) matching Phone #5
                if (state.summaries.isNotEmpty() && state.alerts.none { it.severity == AlertSeverity.INFO }) {
                    item(key = "computed_insight_card") {
                        val body = if (isAr) {
                            if (monthlyEst > 0.0) {
                                "لديك $healthyCount صنف بمخزون آمن • متوسط الإنفاق الشهري المتوقع ${MeasurementEngine.formatQuantity(monthlyEst, 0)} $currency"
                            } else {
                                "لديك $healthyCount من أصل ${state.summaries.size} صنف بمخزون آمن ومستقر حالياً."
                            }
                        } else {
                            if (monthlyEst > 0.0) {
                                "$healthyCount items well stocked • Est. monthly spend ${MeasurementEngine.formatQuantity(monthlyEst, 0)} $currency"
                            } else {
                                "$healthyCount of ${state.summaries.size} items currently have healthy stock levels."
                            }
                        }
                        InsightGradientCard(
                            title = if (isAr) "معلومة مفيدة" else "Helpful Insight",
                            body = body,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp),
                        )
                    }
                }

                // Centered rounded pill button ("عرض الكل" or "إرسال تذكير الآن") matching Phone #5
                item(key = "alerts_bottom_actions") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (state.alerts.size > 4) {
                            Surface(
                                onClick = { showAll = !showAll },
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface,
                                shadowElevation = 3.dp,
                                border = BorderStroke(1.dp, ext.cardBorder),
                                modifier = Modifier
                                    .widthIn(min = 180.dp)
                                    .height(48.dp)
                                    .testTag("alerts_toggle_all_btn"),
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 28.dp),
                                ) {
                                    Text(
                                        text = if (showAll) {
                                            if (isAr) "عرض أقل" else "Show Less"
                                        } else {
                                            if (isAr) "عرض الكل (${state.alerts.size})" else "View All (${state.alerts.size})"
                                        },
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                            }
                        }

                        Surface(
                            onClick = { triggerReminderNotification() },
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface,
                            shadowElevation = 2.dp,
                            border = BorderStroke(1.dp, ext.cardBorder),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("alerts_send_digest_pill"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(horizontal = 24.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (isAr) "إرسال تذكير على الجهاز" else "Send Reminder Notification",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MockupAlertCard(
    alert: AlertItem,
    summary: ProductSummary?,
    categoryIconKey: String,
    isArabic: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    val (bgStart, bgEnd, titleColor) = when (alert.severity) {
        AlertSeverity.CRITICAL -> Triple(ext.statusDangerBg, ext.statusDangerBgEnd, ext.statusDanger)
        AlertSeverity.WARNING -> Triple(ext.statusWarnBg, ext.statusWarnBgEnd, ext.statusWarn)
        AlertSeverity.INFO -> Triple(ext.statusOkBg, ext.statusOkBgEnd, ext.statusOk)
    }
    val shape = RoundedCornerShape(22.dp)
    val borderStrokeColor = if (ext.isDark) {
        titleColor.copy(alpha = 0.25f)
    } else {
        Color.White.copy(alpha = 0.78f)
    }

    Box(
        modifier = modifier
            .shadow(
                elevation = if (ext.isDark) 2.dp else 4.dp,
                shape = shape,
                ambientColor = titleColor.copy(alpha = 0.18f),
                spotColor = titleColor.copy(alpha = 0.22f),
            )
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(bgStart, bgEnd)))
            .border(1.dp, borderStrokeColor, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Start side (Right in RTL — matches Phone #5 mockup: 3D product artwork on right!)
            if (alert.severity == AlertSeverity.INFO || summary == null) {
                GlowingBulbBadge(tint = if (alert.severity == AlertSeverity.INFO) ext.goldBright else titleColor)
            } else {
                Box(
                    modifier = Modifier.size(64.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    ProductArtwork(
                        nameAr = summary.product.nameAr,
                        nameEn = summary.product.nameEn,
                        categoryId = summary.product.categoryId,
                        iconKey = categoryIconKey,
                        contentDescription = summary.product.displayName(isArabic),
                        size = 62.dp,
                    )
                }
            }

            // Center text block
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = if (isArabic) alert.titleAr else alert.titleEn,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    ),
                    color = titleColor,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = if (isArabic) alert.bodyAr else alert.bodyEn,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 20.sp,
                    ),
                    color = if (ext.isDark) {
                        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.92f)
                    } else {
                        titleColor.copy(alpha = 0.88f)
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Subtle chevron on end side (Left in RTL — matches Phone #5)
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = titleColor.copy(alpha = 0.7f),
                modifier = Modifier.size(22.dp),
            )
        }
    }
}

@Composable
private fun InsightGradientCard(
    title: String,
    body: String,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .shadow(
                elevation = if (ext.isDark) 2.dp else 4.dp,
                shape = shape,
                ambientColor = ext.statusOk.copy(alpha = 0.16f),
                spotColor = ext.statusOk.copy(alpha = 0.18f),
            )
            .clip(shape)
            .background(Brush.horizontalGradient(listOf(ext.statusOkBg, ext.statusOkBgEnd)))
            .border(
                1.dp,
                if (ext.isDark) ext.statusOk.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.8f),
                shape,
            )
            .padding(horizontal = 16.dp, vertical = 16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GlowingBulbBadge(tint = ext.goldBright)
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                    ),
                    color = ext.statusOk,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                        lineHeight = 20.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                    textAlign = TextAlign.Center,
                )
            }
            Spacer(Modifier.width(12.dp))
        }
    }
}

@Composable
private fun GlowingBulbBadge(tint: Color) {
    Box(
        modifier = Modifier
            .size(58.dp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    listOf(tint.copy(alpha = 0.42f), tint.copy(alpha = 0.08f))
                )
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Lightbulb,
            contentDescription = null,
            tint = Color(0xFFF5B700),
            modifier = Modifier.size(36.dp),
        )
    }
}
