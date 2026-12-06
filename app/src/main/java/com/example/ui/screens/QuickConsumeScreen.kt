package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.ProductSummary
import com.example.ui.components.BaytiCard
import com.example.ui.components.DepletionPill
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.SpeechCaptureController

@Composable
fun QuickConsumeScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onBack: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current

    var batchText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var customTarget by remember { mutableStateOf<ProductSummary?>(null) }

    val speech = remember(context) { SpeechCaptureController(context) }
    DisposableEffect(speech) { onDispose { speech.stop() } }

    fun startMic() {
        speech.startListening(
            isArabic = isAr,
            onPartialResult = { batchText = it },
            onFinalResult = { batchText = it },
            onError = { viewModel.showMessage(it) },
            onListeningChanged = { isListening = it },
        )
    }

    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) startMic()
    }

    val activeProducts = remember(state.summaries) {
        state.summaries
            .filter { it.product.currentQuantity > 0.0 }
            .sortedByDescending { it.product.lastUsedEpochMs }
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
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("quick_consume_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Column {
                    Text(
                        text = if (isAr) "الاستهلاك اليومي السريع" else "Quick Daily Consumption",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = if (isAr) "سجّل استهلاكك بضغطة واحدة أو بأمر صوتي واحد"
                        else "Log usage with one tap or a single voice sentence",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.goldBright,
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Multi-item voice/text batch bar
            item {
                BaytiCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = if (isAr) "تسجيل عدة أصناف دفعة واحدة" else "Log Multiple Items at Once",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        )
                        OutlinedTextField(
                            value = batchText,
                            onValueChange = { batchText = it },
                            placeholder = {
                                Text(
                                    if (isAr) "استهلكنا اليوم كيلو ونصف أرز ومئتين مل زيت وأربع بيضات"
                                    else "Today we used 1.5 kg rice, 200 ml oil, and 4 eggs"
                                )
                            },
                            modifier = Modifier.fillMaxWidth().testTag("quick_batch_input"),
                            shape = RoundedCornerShape(14.dp),
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        if (isListening) {
                                            speech.stop()
                                            isListening = false
                                        } else {
                                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                            if (ok) startMic() else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    }
                                ) {
                                    Icon(
                                        if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                        contentDescription = "Voice",
                                        tint = if (isListening) ext.statusDanger else MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                        )
                        Button(
                            onClick = { viewModel.extractBatchActions(batchText) },
                            enabled = batchText.isNotBlank() && state.actionsAiState !is AiTaskState.Loading,
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("quick_batch_analyze_btn"),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            if (state.actionsAiState is AiTaskState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.goldBright, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isAr) "استخراج وخصم الاستهلاك" else "Extract & Deduct Usage")
                            }
                        }
                        if (state.actionsAiState is AiTaskState.Error) {
                            Text(state.actionsAiState.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
                        }
                    }
                }
            }

            if (state.actionDrafts.isNotEmpty()) {
                item {
                    BatchActionsReviewSection(
                        state = state,
                        onRemoveAction = viewModel::removeActionDraft,
                        onConfirmAll = {
                            viewModel.confirmAllActionDrafts { batchText = "" }
                        },
                    )
                }
            }

            item {
                SectionHeader(title = if (isAr) "خصم سريع بضغطة زر" else "One-Tap Deduction")
            }

            if (activeProducts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.RemoveCircleOutline,
                        title = if (isAr) "لا توجد منتجات متوفرة للخصم" else "No Available Stock to Deduct",
                        body = if (isAr) "أضف منتجات إلى مخزون بيتك أولاً لتتمكن من تسجيل استهلاكها هنا."
                        else "Add items to your inventory first to log quick daily consumption.",
                    )
                }
            } else {
                items(activeProducts, key = { it.product.id }) { summary ->
                    val p = summary.product
                    val baseRef = if (p.defaultPackageSize > 0.0 && p.defaultPackageSize <= p.currentQuantity) p.defaultPackageSize else p.currentQuantity
                    BaytiCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        p.displayName(isAr),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        MeasurementEngine.formatWithUnit(p.currentQuantity, p.unitCode, isAr, state.customUnits),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                DepletionPill(summary, isAr)
                            }
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                QuickFracBtn(if (isAr) "قليل" else "Little", Modifier.weight(1f)) {
                                    viewModel.consumeProduct(p.id, MeasurementEngine.roundSafe(baseRef * 0.1, 3).coerceAtLeast(0.01), p.unitCode, "Little")
                                }
                                QuickFracBtn(if (isAr) "ربع" else "¼", Modifier.weight(1f)) {
                                    viewModel.consumeProduct(p.id, MeasurementEngine.roundSafe(baseRef * 0.25, 3).coerceAtLeast(0.01), p.unitCode, "Quarter")
                                }
                                QuickFracBtn(if (isAr) "نصف" else "½", Modifier.weight(1f)) {
                                    viewModel.consumeProduct(p.id, MeasurementEngine.roundSafe(baseRef * 0.5, 3).coerceAtLeast(0.01), p.unitCode, "Half")
                                }
                                QuickFracBtn(if (isAr) "الكل" else "All", Modifier.weight(1f)) {
                                    viewModel.consumeProduct(p.id, p.currentQuantity, p.unitCode, "Finished")
                                }
                                OutlinedButton(
                                    onClick = { customTarget = summary },
                                    contentPadding = PaddingValues(horizontal = 8.dp),
                                    modifier = Modifier.height(42.dp),
                                    shape = RoundedCornerShape(10.dp),
                                ) {
                                    Text(if (isAr) "مخصص" else "Custom", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    customTarget?.let { sum ->
        ConsumeProductDialog(
            summary = sum,
            state = state,
            asWaste = false,
            onDismiss = { customTarget = null },
            onConfirm = { qty, unit, note ->
                customTarget = null
                viewModel.consumeProduct(sum.product.id, qty, unit, note)
            },
        )
    }
}

@Composable
private fun QuickFracBtn(label: String, modifier: Modifier, onClick: () -> Unit) {
    FilledTonalButton(
        onClick = onClick,
        modifier = modifier.height(42.dp),
        contentPadding = PaddingValues(horizontal = 4.dp),
        shape = RoundedCornerShape(10.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}
