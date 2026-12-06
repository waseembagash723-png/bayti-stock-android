package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.data.ai.CameraAnalysisMode
import com.example.data.remote.BarcodeLookupResult
import com.example.domain.engine.ArabicNumberParser
import com.example.domain.engine.MeasurementEngine
import com.example.domain.engine.PackageCalculator
import com.example.domain.engine.UnitDimension
import com.example.domain.model.DraftInventoryItem
import com.example.ui.components.BaytiCard
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.DateFormats
import com.example.util.SpeechCaptureController
import java.io.File

@Composable
fun AddHubScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    initialMode: AddStartMode = AddStartMode.BULK,
    onSavedNavigateInventory: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current

    var activeMode by remember(initialMode) { mutableStateOf(initialMode) }
    var bulkIsConsume by remember { mutableStateOf(false) }
    var bulkText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var speechError by remember { mutableStateOf<String?>(null) }

    val speechController = remember(context) { SpeechCaptureController(context) }
    DisposableEffect(speechController) {
        onDispose { speechController.stop() }
    }

    fun startVoice() {
        speechError = null
        speechController.startListening(
            isArabic = isAr,
            onPartialResult = { partial -> bulkText = partial },
            onFinalResult = { finalTxt ->
                bulkText = if (bulkText.isBlank() || activeMode == AddStartMode.VOICE) finalTxt else "$bulkText، $finalTxt"
            },
            onError = { err -> speechError = err },
            onListeningChanged = { listening -> isListening = listening },
        )
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startVoice()
        else speechError = if (isAr) "تم رفض إذن الميكروفون. يمكنك الكتابة مباشرة." else "Microphone permission denied. You can type instead."
    }

    fun toggleMic() {
        if (isListening) {
            speechController.stop()
            isListening = false
            return
        }
        val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (ok) startVoice() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
    }

    // Camera & Photo Picker states
    var camMode by remember { mutableStateOf(CameraAnalysisMode.SINGLE_OR_MULTI_PRODUCTS) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var barcodeInput by remember { mutableStateOf("") }

    fun decodeScaledBitmap(uri: Uri): Bitmap? = try {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return null
            val maxDim = 1280
            if (raw.width > maxDim || raw.height > maxDim) {
                val scale = maxDim.toFloat() / maxOf(raw.width, raw.height)
                Bitmap.createScaledBitmap(raw, (raw.width * scale).toInt(), (raw.height * scale).toInt(), true)
            } else raw
        }
    } catch (_: Exception) {
        null
    }

    val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        if (saved && pendingCameraUri != null) {
            selectedImageUri = pendingCameraUri
            decodeScaledBitmap(pendingCameraUri!!)?.let { bmp ->
                viewModel.analyzeCameraPhoto(bmp, camMode)
            }
        }
    }

    val camPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val dir = File(context.cacheDir, "camera").apply { mkdirs() }
            val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            pendingCameraUri = uri
            takePictureLauncher.launch(uri)
        } else {
            viewModel.showMessage(if (isAr) "يمكنك اختيار صورة من المعرض بدون إذن الكاميرا." else "You can choose a photo from the gallery without camera permission.")
        }
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            decodeScaledBitmap(uri)?.let { bmp ->
                viewModel.analyzeCameraPhoto(bmp, camMode)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // Curved Emerald Header with 4-mode tiles matching mockup
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isAr) "إضافة وتسجيل المخزون" else "Add & Register Stock",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = Color.White,
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AddModeTile(
                        label = if (isAr) "شامل ذكي" else "Bulk AI",
                        icon = Icons.Rounded.AutoAwesome,
                        selected = activeMode == AddStartMode.BULK,
                        onClick = { activeMode = AddStartMode.BULK },
                        modifier = Modifier.weight(1f).testTag("add_tab_bulk"),
                    )
                    AddModeTile(
                        label = if (isAr) "صوت" else "Voice",
                        icon = Icons.Rounded.Mic,
                        selected = activeMode == AddStartMode.VOICE,
                        onClick = { activeMode = AddStartMode.VOICE },
                        modifier = Modifier.weight(1f).testTag("add_tab_voice"),
                    )
                    AddModeTile(
                        label = if (isAr) "تصوير" else "Camera",
                        icon = Icons.Rounded.CameraAlt,
                        selected = activeMode == AddStartMode.CAMERA,
                        onClick = { activeMode = AddStartMode.CAMERA },
                        modifier = Modifier.weight(1f).testTag("add_tab_camera"),
                    )
                    AddModeTile(
                        label = if (isAr) "يدوياً" else "Manual",
                        icon = Icons.Rounded.EditNote,
                        selected = activeMode == AddStartMode.MANUAL,
                        onClick = { activeMode = AddStartMode.MANUAL },
                        modifier = Modifier.weight(1f).testTag("add_tab_manual"),
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (activeMode) {
                AddStartMode.BULK -> {
                    item {
                        BulkTextEntryCard(
                            isArabic = isAr,
                            bulkIsConsume = bulkIsConsume,
                            onToggleType = { bulkIsConsume = it },
                            text = bulkText,
                            onTextChange = { bulkText = it },
                            isListening = isListening,
                            speechError = speechError,
                            onToggleMic = ::toggleMic,
                            aiState = if (bulkIsConsume) state.actionsAiState else state.bulkAiState,
                            onAnalyze = {
                                if (bulkIsConsume) viewModel.extractBatchActions(bulkText)
                                else viewModel.extractBulkInventory(bulkText)
                            },
                        )
                    }
                }

                AddStartMode.VOICE -> {
                    item {
                        VoiceCaptureCard(
                            isArabic = isAr,
                            bulkIsConsume = bulkIsConsume,
                            onToggleType = { bulkIsConsume = it },
                            isListening = isListening,
                            transcript = bulkText,
                            onTranscriptChange = { bulkText = it },
                            speechError = speechError,
                            onToggleMic = ::toggleMic,
                            aiState = if (bulkIsConsume) state.actionsAiState else state.bulkAiState,
                            onAnalyze = {
                                if (bulkIsConsume) viewModel.extractBatchActions(bulkText)
                                else viewModel.extractBulkInventory(bulkText)
                            },
                        )
                    }
                }

                AddStartMode.CAMERA -> {
                    item {
                        CameraAndBarcodeCard(
                            isArabic = isAr,
                            camMode = camMode,
                            onSelectCamMode = { camMode = it },
                            selectedImageUri = selectedImageUri,
                            aiState = state.bulkAiState,
                            onTakePhoto = {
                                val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                if (ok) {
                                    val dir = File(context.cacheDir, "camera").apply { mkdirs() }
                                    val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                    pendingCameraUri = uri
                                    takePictureLauncher.launch(uri)
                                } else {
                                    camPermLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            onPickPhoto = {
                                photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            barcodeInput = barcodeInput,
                            onBarcodeInputChange = { barcodeInput = it },
                            barcodeLoading = state.barcodeLoading,
                            barcodeResult = state.barcodeResult,
                            onLookupBarcode = { viewModel.lookupBarcode(barcodeInput) },
                            onAcceptBarcodeDraft = { draft -> viewModel.pushDraftToBulkReview(draft) },
                            onClearBarcode = { viewModel.clearBarcodeResult() },
                        )
                    }
                }

                AddStartMode.MANUAL -> {
                    item {
                        ManualProductForm(
                            state = state,
                            viewModel = viewModel,
                            onSaved = onSavedNavigateInventory,
                        )
                    }
                }
            }

            // Shared Editable Bulk Inventory Review Table (populated from Bulk, Voice, Camera, or Barcode)
            if (state.bulkDrafts.isNotEmpty() && activeMode != AddStartMode.MANUAL) {
                item {
                    BulkInventoryReviewSection(
                        state = state,
                        onUpdateDraft = viewModel::updateBulkDraft,
                        onRemoveDraft = viewModel::removeBulkDraft,
                        onAddEmptyDraft = viewModel::addEmptyBulkDraft,
                        onClearAll = viewModel::clearBulkDrafts,
                        onConfirmAll = {
                            viewModel.confirmAllBulkDrafts {
                                bulkText = ""
                                onSavedNavigateInventory()
                            }
                        },
                    )
                }
            }

            // Shared Multi-Item Consumption / Action Review Table
            if (state.actionDrafts.isNotEmpty() && (activeMode == AddStartMode.BULK || activeMode == AddStartMode.VOICE)) {
                item {
                    BatchActionsReviewSection(
                        state = state,
                        onRemoveAction = viewModel::removeActionDraft,
                        onConfirmAll = {
                            viewModel.confirmAllActionDrafts {
                                bulkText = ""
                                onSavedNavigateInventory()
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AddModeTile(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(66.dp),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.White.copy(alpha = 0.14f),
        border = if (selected) BorderStroke(1.5.dp, ext.goldBright) else null,
    ) {
        Column(
            modifier = Modifier.padding(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(22.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
                color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun BulkTextEntryCard(
    isArabic: Boolean,
    bulkIsConsume: Boolean,
    onToggleType: (Boolean) -> Unit,
    text: String,
    onTextChange: (String) -> Unit,
    isListening: Boolean,
    speechError: String?,
    onToggleMic: () -> Unit,
    aiState: AiTaskState,
    onAnalyze: () -> Unit,
) {
    val ext = LocalBaytiColors.current
    val sampleAddAr = "عندي في البيت كيس أرز خمسين كيلو، وكيس سكر خمسة وعشرين كيلو، وكيس دقيق عشرين كيلو، وخمس عبوات زيت كل عبوة لتر، وثلاثين بيضة، وعشر لترات حليب، وثلاثة أكياس مسحوق غسيل كل كيس أربعة كيلو، وعندي خمس علب صابون."
    val sampleAddEn = "I have a 50 kg bag of rice, 25 kg bag of sugar, 20 kg flour, 5 bottles of cooking oil 1 liter each, 30 eggs, 10 liters of milk, 3 bags of laundry detergent 4 kg each, and 5 boxes of soap."
    val sampleConsumeAr = "استهلكنا اليوم كيلو ونصف أرز ومئتين مل زيت وأربع بيضات"
    val sampleConsumeEn = "Today we used 1.5 kg rice, 200 ml cooking oil, and 4 eggs"

    BaytiCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (isArabic) "سجّل كل ما في بيتك برسالة واحدة" else "Register Everything in One Message",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !bulkIsConsume,
                    onClick = { onToggleType(false) },
                    label = { Text(if (isArabic) "إضافة منتجات" else "Add Inventory") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                )
                FilterChip(
                    selected = bulkIsConsume,
                    onClick = { onToggleType(true) },
                    label = { Text(if (isArabic) "تسجيل استهلاك متعدد" else "Log Consumption") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.statusWarn,
                        selectedLabelColor = Color.White,
                    ),
                )
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(144.dp)
                    .testTag("bulk_text_input"),
                placeholder = {
                    Text(
                        text = if (bulkIsConsume) {
                            if (isArabic) "مثال: $sampleConsumeAr" else "e.g. $sampleConsumeEn"
                        } else {
                            if (isArabic) "اكتب أو تحدث بكل ما في منزلك باللهجة العربية أو الإنجليزية..."
                            else "Type or dictate your items, package counts, sizes, prices, expiry..."
                        }
                    )
                },
                shape = RoundedCornerShape(16.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        onTextChange(
                            if (bulkIsConsume) (if (isArabic) sampleConsumeAr else sampleConsumeEn)
                            else (if (isArabic) sampleAddAr else sampleAddEn)
                        )
                    },
                    modifier = Modifier.testTag("bulk_insert_example_btn"),
                ) {
                    Text(if (isArabic) "إدراج مثال جاهز" else "Insert sample")
                }
                OutlinedButton(
                    onClick = onToggleMic,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("bulk_mic_btn"),
                ) {
                    Icon(
                        if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Mic",
                        tint = if (isListening) ext.statusDanger else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        if (isListening) (if (isArabic) "إيقاف" else "Stop")
                        else (if (isArabic) "إملاء صوتي" else "Dictate")
                    )
                }
            }

            if (speechError != null) {
                Text(speechError, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
            }
            if (aiState is AiTaskState.Error) {
                Surface(shape = RoundedCornerShape(12.dp), color = ext.statusDangerBg, modifier = Modifier.fillMaxWidth()) {
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger, modifier = Modifier.padding(10.dp))
                }
            }

            Button(
                onClick = onAnalyze,
                enabled = text.isNotBlank() && aiState !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(52.dp).testTag("bulk_analyze_btn"),
                shape = RoundedCornerShape(16.dp),
            ) {
                if (aiState is AiTaskState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (isArabic) "جارٍ التحليل بالذكاء الاصطناعي..." else "Analyzing with Gemini AI...")
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.goldBright)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (bulkIsConsume) (if (isArabic) "استخراج عمليات الاستهلاك" else "Extract Consumption Actions")
                        else (if (isArabic) "تحليل واستخراج المنتجات" else "Extract All Products")
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceCaptureCard(
    isArabic: Boolean,
    bulkIsConsume: Boolean,
    onToggleType: (Boolean) -> Unit,
    isListening: Boolean,
    transcript: String,
    onTranscriptChange: (String) -> Unit,
    speechError: String?,
    onToggleMic: () -> Unit,
    aiState: AiTaskState,
    onAnalyze: () -> Unit,
) {
    val ext = LocalBaytiColors.current
    BaytiCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (isArabic) "تحدّث بلهجتك الطبيعية" else "Speak Naturally",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !bulkIsConsume,
                    onClick = { onToggleType(false) },
                    label = { Text(if (isArabic) "إضافة مخزون" else "Add Stock") },
                )
                FilterChip(
                    selected = bulkIsConsume,
                    onClick = { onToggleType(true) },
                    label = { Text(if (isArabic) "تسجيل استهلاك" else "Log Used") },
                )
            }

            Surface(
                onClick = onToggleMic,
                modifier = Modifier.size(104.dp).testTag("voice_big_mic_btn"),
                shape = CircleShape,
                color = if (isListening) ext.statusDanger else MaterialTheme.colorScheme.primary,
                shadowElevation = 6.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = if (isListening) "Stop listening" else "Start listening",
                        tint = Color.White,
                        modifier = Modifier.size(44.dp),
                    )
                }
            }

            Text(
                text = if (isListening) {
                    if (isArabic) "أستمع إليك الآن... تحدّث بوضوح" else "Listening... speak clearly"
                } else {
                    if (isArabic) "اضغط الميكروفون للبدء (يدعم اللهجة اليمنية والخليجية والمصرية والشامية)"
                    else "Tap the microphone to speak (Arabic dialects & English)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (speechError != null) {
                Text(speechError, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger, textAlign = TextAlign.Center)
            }

            OutlinedTextField(
                value = transcript,
                onValueChange = onTranscriptChange,
                modifier = Modifier.fillMaxWidth().height(112.dp),
                label = { Text(if (isArabic) "النص الملتقط (قابل للتعديل)" else "Captured text (editable)") },
                shape = RoundedCornerShape(14.dp),
            )

            Button(
                onClick = onAnalyze,
                enabled = transcript.isNotBlank() && aiState !is AiTaskState.Loading,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                if (aiState is AiTaskState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.goldBright)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isArabic) "تحليل الأمر الصوتي" else "Analyze Voice Input")
                }
            }
        }
    }
}

@Composable
private fun CameraAndBarcodeCard(
    isArabic: Boolean,
    camMode: CameraAnalysisMode,
    onSelectCamMode: (CameraAnalysisMode) -> Unit,
    selectedImageUri: Uri?,
    aiState: AiTaskState,
    onTakePhoto: () -> Unit,
    onPickPhoto: () -> Unit,
    barcodeInput: String,
    onBarcodeInputChange: (String) -> Unit,
    barcodeLoading: Boolean,
    barcodeResult: BarcodeLookupResult?,
    onLookupBarcode: () -> Unit,
    onAcceptBarcodeDraft: (DraftInventoryItem) -> Unit,
    onClearBarcode: () -> Unit,
) {
    val ext = LocalBaytiColors.current
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        BaytiCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = if (isArabic) "التصوير الذكي بالذكاء الاصطناعي" else "Smart AI Camera Scanner",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val labels = listOf(
                        CameraAnalysisMode.SINGLE_OR_MULTI_PRODUCTS to (if (isArabic) "منتجات / رفوف" else "Products / Shelf"),
                        CameraAnalysisMode.SHOPPING_RECEIPT to (if (isArabic) "فاتورة شراء" else "Receipt"),
                        CameraAnalysisMode.EXPIRATION_DATE to (if (isArabic) "تاريخ انتهاء" else "Expiry Date"),
                        CameraAnalysisMode.BARCODE_AND_LABEL to (if (isArabic) "باركود وملصق" else "Barcode & Label"),
                    )
                    items(labels) { (mode, lbl) ->
                        FilterChip(
                            selected = camMode == mode,
                            onClick = { onSelectCamMode(mode) },
                            label = { Text(lbl) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                            ),
                        )
                    }
                }

                if (selectedImageUri != null) {
                    AsyncImage(
                        model = selectedImageUri,
                        contentDescription = "Captured photo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp)
                            .clip(RoundedCornerShape(16.dp)),
                    )
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = onTakePhoto,
                        enabled = aiState !is AiTaskState.Loading,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("camera_capture_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "التقاط صورة" else "Take Photo")
                    }
                    OutlinedButton(
                        onClick = onPickPhoto,
                        enabled = aiState !is AiTaskState.Loading,
                        modifier = Modifier.weight(1f).height(50.dp).testTag("camera_gallery_btn"),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "من المعرض" else "Gallery")
                    }
                }

                if (aiState is AiTaskState.Loading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(if (isArabic) "جارٍ قراءة الصورة والملصقات..." else "Analyzing photo & labels...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (aiState is AiTaskState.Error) {
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
                }

                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isArabic) "ملاحظة أمانة: لا يخمن التطبيق محتوى العبوات المغلقة أو المعتمة وسيطلب منك التأكيد."
                            else "Honesty note: AI never guesses inside opaque packages and will ask you to confirm.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Open Food Facts Real Barcode Lookup
        BaytiCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isArabic) "بحث حقيقي بالباركود (Open Food Facts)" else "Real Barcode Lookup (Open Food Facts)",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = onBarcodeInputChange,
                        placeholder = { Text(if (isArabic) "أدخل رقم الباركود..." else "Enter barcode digits...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("barcode_input"),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(
                        onClick = onLookupBarcode,
                        enabled = barcodeInput.isNotBlank() && !barcodeLoading,
                        modifier = Modifier.height(54.dp).testTag("barcode_lookup_btn"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (barcodeLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text(if (isArabic) "بحث" else "Lookup")
                    }
                }

                when (barcodeResult) {
                    is BarcodeLookupResult.Found -> {
                        val d = barcodeResult.item
                        Surface(shape = RoundedCornerShape(12.dp), color = ext.statusOkBg, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = if (isArabic) "تم العثور على المنتج:" else "Product found:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ext.statusOk,
                                )
                                Text(
                                    text = if (isArabic) d.nameAr.ifBlank { d.nameEn } else d.nameEn.ifBlank { d.nameAr },
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                )
                                Text(
                                    text = "${MeasurementEngine.formatWithUnit(d.totalQuantity, d.unitCode, isArabic)}${d.brand?.let { " • $it" }.orEmpty()}",
                                    style = MaterialTheme.typography.bodySmall,
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onAcceptBarcodeDraft(d) }) {
                                        Text(if (isArabic) "إضافة للمراجعة" else "Add to Review")
                                    }
                                    TextButton(onClick = onClearBarcode) { Text(if (isArabic) "إغلاق" else "Dismiss") }
                                }
                            }
                        }
                    }
                    is BarcodeLookupResult.NotFound -> {
                        Text(
                            text = if (isArabic) "الباركود ${barcodeResult.barcode} غير مسجل في Open Food Facts. يمكنك إضافته يدوياً."
                            else "Barcode ${barcodeResult.barcode} was not found. Please enter details manually.",
                            style = MaterialTheme.typography.bodySmall,
                            color = ext.statusWarn,
                        )
                    }
                    is BarcodeLookupResult.Error -> {
                        Text(barcodeResult.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
                    }
                    null -> Unit
                }
            }
        }
    }
}

@Composable
private fun ManualProductForm(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onSaved: () -> Unit,
) {
    val isAr = state.isArabic
    var nameAr by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var pkgCountText by remember { mutableStateOf("1") }
    var pkgSizeText by remember { mutableStateOf("") }
    var unitCode by remember { mutableStateOf("kg") }
    var catId by remember { mutableStateOf("FOOD") }
    var locId by remember { mutableStateOf("KITCHEN") }
    var dailyRateText by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var expIso by remember { mutableStateOf("") }
    var brand by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    var showCustomDialogType by remember { mutableStateOf<String?>(null) }

    val pkgCount = (ArabicNumberParser.parseNumberOrNull(pkgCountText)?.toInt() ?: 1).coerceAtLeast(1)
    val pkgSize = (ArabicNumberParser.parseNumberOrNull(pkgSizeText) ?: 0.0).coerceAtLeast(0.0)
    val totalCalc = PackageCalculator.calculateTotal(pkgCount, pkgSize, unitCode, customUnits = state.customUnits)

    BaytiCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                text = if (isAr) "إضافة منتج يدوياً بدقة" else "Add Product Manually",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            OutlinedTextField(
                value = nameAr,
                onValueChange = { nameAr = it },
                label = { Text(if (isAr) "اسم المنتج (عربي) *" else "Product Name (Arabic)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("manual_name_ar"),
                shape = RoundedCornerShape(14.dp),
            )
            OutlinedTextField(
                value = nameEn,
                onValueChange = { nameEn = it },
                label = { Text(if (isAr) "اسم المنتج (إنجليزي - اختياري)" else "Product Name (English) *") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("manual_name_en"),
                shape = RoundedCornerShape(14.dp),
            )

            // Distinct Package Count × Package Size = Total Quantity
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pkgCountText,
                    onValueChange = { pkgCountText = it },
                    label = { Text(if (isAr) "عدد العبوات" else "Packages") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("manual_pkg_count"),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = pkgSizeText,
                    onValueChange = { pkgSizeText = it },
                    label = { Text(if (isAr) "حجم العبوة الواحدة" else "Size per Pkg") },
                    singleLine = true,
                    modifier = Modifier.weight(1.3f).testTag("manual_pkg_size"),
                    shape = RoundedCornerShape(14.dp),
                )
            }

            if (pkgSize > 0.0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = if (isAr) "الإجمالي المحسوب: $pkgCount × ${MeasurementEngine.formatQuantity(pkgSize)} = ${MeasurementEngine.formatWithUnit(totalCalc.totalQuantity, unitCode, true, state.customUnits)}"
                        else "Total: $pkgCount × ${MeasurementEngine.formatQuantity(pkgSize)} = ${MeasurementEngine.formatWithUnit(totalCalc.totalQuantity, unitCode, false, state.customUnits)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isAr) "وحدة القياس" else "Unit", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showCustomDialogType = "UNIT" }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isAr) "وحدة مخصصة" else "Custom")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.allUnits, key = { it.code }) { u ->
                    FilterChip(
                        selected = unitCode == u.code,
                        onClick = { unitCode = u.code },
                        label = { Text(u.label(isAr)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isAr) "الفئة" else "Category", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showCustomDialogType = "CATEGORY" }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isAr) "فئة جديدة" else "Custom")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.allCategories, key = { it.id }) { c ->
                    FilterChip(
                        selected = catId == c.id,
                        onClick = { catId = c.id },
                        label = { Text(c.displayName(isAr)) },
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isAr) "مكان التخزين" else "Storage Location", style = MaterialTheme.typography.labelLarge)
                TextButton(onClick = { showCustomDialogType = "LOCATION" }) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Text(if (isAr) "مكان جديد" else "Custom")
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(state.allLocations, key = { it.id }) { l ->
                    FilterChip(
                        selected = locId == l.id,
                        onClick = { locId = l.id },
                        label = { Text(l.displayName(isAr)) },
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = dailyRateText,
                    onValueChange = { dailyRateText = it },
                    label = { Text(if (isAr) "الاستهلاك اليومي التقديري" else "Est. Daily Rate") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text(if (isAr) "السعر (${state.activeCurrency})" else "Price (${state.activeCurrency})") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
            }

            OutlinedTextField(
                value = expIso,
                onValueChange = { expIso = it },
                label = { Text(if (isAr) "تاريخ الانتهاء (YYYY-MM-DD اختياري)" else "Expiry Date (YYYY-MM-DD optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { brand = it },
                    label = { Text(if (isAr) "العلامة التجارية" else "Brand") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text(if (isAr) "الباركود" else "Barcode") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                )
            }
            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text(if (isAr) "ملاحظات" else "Notes") },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
            )

            Button(
                onClick = {
                    val draft = DraftInventoryItem(
                        nameAr = nameAr.trim().ifBlank { nameEn.trim() },
                        nameEn = nameEn.trim().ifBlank { nameAr.trim() },
                        packageCount = pkgCount,
                        packageSize = if (pkgSize > 0.0) pkgSize else 1.0,
                        totalQuantity = if (pkgSize > 0.0) totalCalc.totalQuantity else pkgCount.toDouble(),
                        unitCode = unitCode,
                        categoryId = catId,
                        locationId = locId,
                        estimatedDailyRate = (ArabicNumberParser.parseNumberOrNull(dailyRateText) ?: 0.0).coerceAtLeast(0.0),
                        purchasePrice = (ArabicNumberParser.parseNumberOrNull(priceText) ?: 0.0).coerceAtLeast(0.0),
                        expirationEpochMs = DateFormats.parseIsoDate(expIso),
                        brand = brand.trim().takeIf { it.isNotBlank() },
                        barcode = barcode.trim().takeIf { it.isNotBlank() },
                        notes = notes.trim().takeIf { it.isNotBlank() },
                    )
                    viewModel.addManualProduct(draft, onDone = onSaved)
                },
                enabled = (nameAr.isNotBlank() || nameEn.isNotBlank()) && !state.isBusy,
                modifier = Modifier.fillMaxWidth().height(54.dp).testTag("manual_save_btn"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text(if (isAr) "حفظ المنتج" else "Save Product", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
            }
        }
    }

    showCustomDialogType?.let { type ->
        AddCustomMetaDialog(
            type = type,
            isArabic = isAr,
            onDismiss = { showCustomDialogType = null },
            onAddCategory = { a, e -> viewModel.addCustomCategory(a, e); showCustomDialogType = null },
            onAddLocation = { a, e -> viewModel.addCustomLocation(a, e); showCustomDialogType = null },
            onAddUnit = { a, e, sa, se, dim -> viewModel.addCustomUnit(a, e, sa, se, dim); showCustomDialogType = null },
        )
    }
}

@Composable
fun AddCustomMetaDialog(
    type: String,
    isArabic: Boolean,
    onDismiss: () -> Unit,
    onAddCategory: (String, String) -> Unit,
    onAddLocation: (String, String) -> Unit,
    onAddUnit: (String, String, String, String, UnitDimension) -> Unit,
) {
    var nameAr by remember { mutableStateOf("") }
    var nameEn by remember { mutableStateOf("") }
    var symbolAr by remember { mutableStateOf("") }
    var symbolEn by remember { mutableStateOf("") }
    var dim by remember { mutableStateOf(UnitDimension.OTHER) }

    val title = when (type) {
        "CATEGORY" -> if (isArabic) "فئة مخصصة جديدة" else "New Custom Category"
        "LOCATION" -> if (isArabic) "مكان تخزين جديد" else "New Storage Location"
        else -> if (isArabic) "وحدة قياس مخصصة" else "New Custom Unit"
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = nameAr, onValueChange = { nameAr = it }, label = { Text(if (isArabic) "الاسم بالعربية" else "Arabic Name") }, singleLine = true)
                OutlinedTextField(value = nameEn, onValueChange = { nameEn = it }, label = { Text(if (isArabic) "الاسم بالإنجليزية" else "English Name") }, singleLine = true)
                if (type == "UNIT") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = symbolAr, onValueChange = { symbolAr = it }, label = { Text(if (isArabic) "الرمز عربي" else "Symbol AR") }, singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = symbolEn, onValueChange = { symbolEn = it }, label = { Text(if (isArabic) "الرمز إنجليزي" else "Symbol EN") }, singleLine = true, modifier = Modifier.weight(1f))
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(UnitDimension.entries) { d ->
                            FilterChip(selected = dim == d, onClick = { dim = d }, label = { Text(d.displayName(isArabic)) })
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = nameAr.isNotBlank() || nameEn.isNotBlank(),
                onClick = {
                    val a = nameAr.trim().ifBlank { nameEn.trim() }
                    val e = nameEn.trim().ifBlank { nameAr.trim() }
                    when (type) {
                        "CATEGORY" -> onAddCategory(a, e)
                        "LOCATION" -> onAddLocation(a, e)
                        else -> onAddUnit(a, e, symbolAr.trim(), symbolEn.trim(), dim)
                    }
                },
            ) { Text(if (isArabic) "إضافة" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(if (isArabic) "إلغاء" else "Cancel") } },
    )
}
