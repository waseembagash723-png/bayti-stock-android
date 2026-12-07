package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.MeasurementUnitDef
import com.example.domain.model.AlertItem
import com.example.domain.model.CategoryDef
import com.example.domain.model.LocationDef
import com.example.domain.model.PeriodReport
import com.example.domain.model.ProductSummary
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object DateFormats {
    fun shortDate(epochMs: Long?, isArabic: Boolean): String {
        if (epochMs == null || epochMs <= 0L) return if (isArabic) "غير محدد" else "Not set"
        val locale = if (isArabic) Locale("ar") else Locale.US
        return SimpleDateFormat("dd MMM yyyy", locale).format(Date(epochMs))
    }

    fun shortDateTime(epochMs: Long, isArabic: Boolean): String {
        val locale = if (isArabic) Locale("ar") else Locale.US
        return SimpleDateFormat("dd MMM, HH:mm", locale).format(Date(epochMs))
    }

    fun isoDate(epochMs: Long?): String {
        if (epochMs == null || epochMs <= 0L) return ""
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(epochMs))
    }

    fun parseIsoDate(raw: String): Long? {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return null
        return try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }.parse(trimmed)?.time
        } catch (_: Exception) {
            null
        }
    }
}

object ReportExporter {

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun shareCsvReport(
        context: Context,
        householdName: String,
        summaries: List<ProductSummary>,
        categories: List<CategoryDef>,
        locations: List<LocationDef>,
        customUnits: List<MeasurementUnitDef>,
        isArabic: Boolean,
    ): Result<Unit> = runCatching {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportDir(context), "bayti_stock_$stamp.csv")
        val sb = StringBuilder()
        // UTF-8 BOM for proper Arabic display in Excel / Sheets
        sb.append('\uFEFF')
        sb.appendLine("Name (AR),Name (EN),Category,Location,Quantity,Unit,Packages,Daily Rate,Remaining Days,Depletion Date,Nearest Expiry,Last Price,Currency")
        summaries.forEach { s ->
            val p = s.product
            val cat = categories.firstOrNull { it.id == p.categoryId }?.displayName(isArabic) ?: p.categoryId
            val loc = locations.firstOrNull { it.id == p.defaultLocationId }?.displayName(isArabic) ?: p.defaultLocationId
            val unit = MeasurementEngine.resolveUnit(p.unitCode, customUnits).symbol(isArabic)
            val days = s.prediction.remainingDays?.let { MeasurementEngine.formatQuantity(it, 1) } ?: ""
            val depDate = DateFormats.isoDate(s.prediction.expectedDepletionEpochMs)
            val expDate = DateFormats.isoDate(p.nearestExpirationMs)
            sb.appendLine(
                listOf(
                    csvCell(p.nameAr),
                    csvCell(p.nameEn),
                    csvCell(cat),
                    csvCell(loc),
                    MeasurementEngine.formatQuantity(p.currentQuantity, 3),
                    csvCell(unit),
                    p.packageCount.toString(),
                    MeasurementEngine.formatQuantity(s.prediction.dailyConsumption, 3),
                    days,
                    depDate,
                    expDate,
                    MeasurementEngine.formatQuantity(p.lastPurchasePrice, 2),
                    p.currency,
                ).joinToString(",")
            )
        }
        file.writeText(sb.toString(), Charsets.UTF_8)
        shareFile(context, file, "text/csv", "Khazin Bayti CSV - $householdName")
    }

    fun sharePdfReport(
        context: Context,
        householdName: String,
        summaries: List<ProductSummary>,
        report: PeriodReport,
        currencyCode: String,
        customUnits: List<MeasurementUnitDef>,
        isArabic: Boolean,
    ): Result<Unit> = runCatching {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val headerPaint = Paint().apply { color = Color.rgb(10, 92, 59); style = Paint.Style.FILL }
        val titlePaint = Paint().apply { color = Color.WHITE; textSize = 20f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val subPaint = Paint().apply { color = Color.rgb(243, 200, 106); textSize = 12f; isAntiAlias = true }
        val sectionPaint = Paint().apply { color = Color.rgb(10, 92, 59); textSize = 14f; typeface = Typeface.DEFAULT_BOLD; isAntiAlias = true }
        val bodyPaint = Paint().apply { color = Color.rgb(24, 38, 31); textSize = 11f; isAntiAlias = true }
        val linePaint = Paint().apply { color = Color.rgb(210, 222, 215); strokeWidth = 1f }

        // Header bar
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 88f, headerPaint)
        canvas.drawText("KHAZIN BAYTI | خزين بيتي — $householdName", 32f, 40f, titlePaint)
        val genDate = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
        canvas.drawText("Report (${report.period.labelEn} / ${report.period.labelAr}) • $genDate", 32f, 64f, subPaint)

        var y = 118f
        canvas.drawText("Summary / الملخص", 32f, y, sectionPaint)
        y += 22f
        val kpis = listOf(
            "Total Products: ${summaries.size}",
            "Total Spending (${report.period.labelEn}): ${MeasurementEngine.formatQuantity(report.totalSpent, 2)} $currencyCode (${report.purchaseCount} purchases)",
            "Avg Purchase Cost: ${MeasurementEngine.formatQuantity(report.averagePurchaseCost, 2)} $currencyCode",
            "Consumption Records: ${report.consumptionEvents}   |   Waste Records: ${report.wasteEvents} (${MeasurementEngine.formatQuantity(report.wasteValue, 2)} $currencyCode)",
            "Expiring Batches — Expired: ${report.expiredCount}, Today: ${report.expiresTodayCount}, <=3d: ${report.expires3DaysCount}, <=7d: ${report.expires7DaysCount}, <=30d: ${report.expires30DaysCount}",
        )
        kpis.forEach {
            canvas.drawText(it, 32f, y, bodyPaint)
            y += 18f
        }

        y += 14f
        canvas.drawLine(32f, y, (pageWidth - 32).toFloat(), y, linePaint)
        y += 22f
        canvas.drawText("Inventory / قائمة المخزون", 32f, y, sectionPaint)
        y += 20f

        summaries.forEachIndexed { idx, s ->
            if (y > pageHeight - 56) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            val p = s.product
            val qtyStr = MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isArabic = false, customUnits = customUnits)
            val daysStr = s.prediction.remainingDays?.let { "${MeasurementEngine.formatQuantity(it, 1)} days" } ?: "No rate"
            val label = "${idx + 1}. ${p.nameEn.ifBlank { p.nameAr }} (${p.nameAr}) — $qtyStr | $daysStr"
            canvas.drawText(label.take(92), 32f, y, bodyPaint)
            y += 17f
        }

        doc.finishPage(page)
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportDir(context), "khazin_bayti_report_$stamp.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        shareFile(context, file, "application/pdf", "Khazin Bayti Report - $householdName")
    }

    fun shareJsonBackup(
        context: Context,
        householdName: String,
        summaries: List<ProductSummary>,
    ): Result<Unit> = runCatching {
        val root = JSONObject().apply {
            put("app", "Khazin Bayti")
            put("household", householdName)
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("products", JSONArray(summaries.map { s ->
                val p = s.product
                JSONObject().apply {
                    put("nameAr", p.nameAr)
                    put("nameEn", p.nameEn)
                    put("categoryId", p.categoryId)
                    put("unitCode", p.unitCode)
                    put("currentQuantity", p.currentQuantity)
                    put("packageCount", p.packageCount)
                    put("defaultPackageSize", p.defaultPackageSize)
                    put("locationId", p.defaultLocationId)
                    put("estimatedDailyRate", p.estimatedDailyRate)
                    put("safetyMarginDays", p.safetyMarginDays)
                    put("lastPurchasePrice", p.lastPurchasePrice)
                    put("currency", p.currency)
                    put("nearestExpirationMs", p.nearestExpirationMs ?: JSONObject.NULL)
                    put("barcode", p.barcode ?: JSONObject.NULL)
                }
            }))
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        val file = File(exportDir(context), "khazin_bayti_backup_$stamp.json")
        file.writeText(root.toString(2), Charsets.UTF_8)
        shareFile(context, file, "application/json", "Khazin Bayti Backup - $householdName")
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, title).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooser)
    }

    private fun csvCell(raw: String): String {
        val escaped = raw.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}

object AlertNotificationHelper {
    private const val CHANNEL_ID = "bayti_expiry_alerts"
    private const val NOTIFICATION_ID = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_expiry_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.notification_channel_expiry_desc)
            }
            nm.createNotificationChannel(ch)
        }
    }

    fun sendUrgentDigestIfPermitted(
        context: Context,
        alerts: List<AlertItem>,
        isArabic: Boolean,
    ): Boolean {
        if (alerts.isEmpty()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        ensureChannel(context)
        val first = alerts.first()
        val title = if (isArabic) {
            "خزين بيتي: ${alerts.size} تنبيهات تحتاج انتباهك"
        } else {
            "Khazin Bayti: ${alerts.size} alerts need attention"
        }
        val body = if (isArabic) "${first.titleAr} — ${first.bodyAr}" else "${first.titleEn} — ${first.bodyEn}"
        val notif = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notif)
            true
        } catch (_: SecurityException) {
            false
        }
    }
}
