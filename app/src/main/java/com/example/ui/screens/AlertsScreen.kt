package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.model.AlertSeverity
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.AlertNotificationHelper

@Composable
fun AlertsScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onOpenProduct: (String) -> Unit,
    onBack: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current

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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 26.dp, bottomEnd = 26.dp))
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 12.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("alerts_back")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                    Column {
                        Text(
                            text = if (isAr) "التنبيهات الذكية" else "Smart Alerts",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                        )
                        Text(
                            text = if (isAr) "${state.alerts.size} تنبيه نشط" else "${state.alerts.size} active alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.goldBright,
                        )
                    }
                }
                if (state.alerts.isNotEmpty()) {
                    IconButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                if (ok) sendDigest() else notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else sendDigest()
                        },
                        modifier = Modifier.testTag("alerts_send_notif_btn"),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = "Send reminder", tint = Color.White)
                    }
                }
            }
        }

        if (state.alerts.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.NotificationsNone,
                title = if (isAr) "مخزون منزلك في حالة ممتازة" else "All Clear!",
                body = if (isAr) "لا توجد منتجات منخفضة أو قريبة من انتهاء الصلاحية حالياً."
                else "No low-stock or expiring items need your attention right now.",
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                items(state.alerts, key = { it.id }) { alert ->
                    val (bg, fg, icon) = when (alert.severity) {
                        AlertSeverity.CRITICAL -> Triple(ext.statusDangerBg, ext.statusDanger, Icons.Rounded.ErrorOutline)
                        AlertSeverity.WARNING -> Triple(ext.statusWarnBg, ext.statusWarn, Icons.Rounded.WarningAmber)
                        AlertSeverity.INFO -> Triple(ext.statusOkBg, ext.statusOk, Icons.Rounded.Lightbulb)
                    }
                    Surface(
                        onClick = { onOpenProduct(alert.productId) },
                        modifier = Modifier.fillMaxWidth().testTag("alert_card_${alert.id}"),
                        shape = RoundedCornerShape(20.dp),
                        color = bg,
                        shadowElevation = 1.dp,
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier.size(44.dp).clip(RoundedCornerShape(13.dp)).background(fg.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(24.dp))
                            }
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = if (isAr) alert.titleAr else alert.titleEn,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = fg,
                                )
                                Text(
                                    text = if (isAr) alert.bodyAr else alert.bodyEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                )
                            }
                        }
                    }
                }
                item {
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                                if (ok) sendDigest() else notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            } else sendDigest()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isAr) "إرسال ملخص كإشعار على الجهاز" else "Send Local Notification Digest")
                    }
                }
            }
        }
    }
}
