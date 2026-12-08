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
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ai.CameraAnalysisMode
import com.example.data.remote.BarcodeLookupResult
import com.example.domain.engine.MeasurementEngine
import com.example.domain.model.DraftInventoryItem
import com.example.ui.components.BaytiCard
import com.example.ui.components.CameraScannerBracketsOverlay
import com.example.ui.components.EmeraldGradientButton
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.SpeechCaptureController
import java.io.File

@Composable
fun AddHubScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    initialMode: AddStartMode = AddStartMode.MANUAL,
    onSavedNavigateInventory: () -> Unit,
    onBack: (() -> Unit)? = null,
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
            if (activeMode == AddStartMode.CAMERA) {
                decodeScaledBitmap(pendingCameraUri!!)?.let { bmp ->
                    viewModel.analyzeCameraPhoto(bmp, camMode)
                }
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

    fun launchCameraCapture() {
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
    }

    // Zero-permission Android Photo Picker (Google Play policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            if (activeMode == AddStartMode.CAMERA) {
                decodeScaledBitmap(uri)?.let { bmp ->
                    viewModel.analyzeCameraPhoto(bmp, camMode)
                }
            }
        }
    }

    fun launchGalleryPicker() {
        photoPickerLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart))),
    ) {
        // Deep Emerald Top Bar ("إضافة منتج جديد" — Mockup Phone #3)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            if (onBack != null) {
                IconButton(onClick = onBack, modifier = Modifier.size(48.dp).testTag("add_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = if (isAr) "رجوع" else "Back", tint = Color.White)
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }

            Text(
                text = if (isAr) "إضافة منتج جديد" else "Add New Product",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                color = Color.White,
            )

            Spacer(Modifier.size(48.dp))
        }

        // Crisp Rounded White-Cream Sheet Body (Mockup Phone #3)
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = MaterialTheme.colorScheme.background,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().navigationBarsPadding(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                // 3 Large White Mode Cards matching mockup Phone #3 ("يدوياً" | "صوت" | "تصوير")
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MockupAddModeCard(
                                label = if (isAr) "يدوياً" else "Manual",
                                icon = Icons.Rounded.TouchApp,
                                selected = activeMode == AddStartMode.MANUAL,
                                onClick = { activeMode = AddStartMode.MANUAL },
                                modifier = Modifier.weight(1f).testTag("add_tab_manual"),
                            )
                            MockupAddModeCard(
                                label = if (isAr) "صوت" else "Voice",
                                icon = Icons.Rounded.Mic,
                                selected = activeMode == AddStartMode.VOICE,
                                onClick = { activeMode = AddStartMode.VOICE },
                                modifier = Modifier.weight(1f).testTag("add_tab_voice"),
                            )
                            MockupAddModeCard(
                                label = if (isAr) "تصوير" else "Camera",
                                icon = Icons.Rounded.CameraAlt,
                                selected = activeMode == AddStartMode.CAMERA,
                                onClick = { activeMode = AddStartMode.CAMERA },
                                modifier = Modifier.weight(1f).testTag("add_tab_camera"),
                            )
                        }

                        // Compact Smart Bulk AI entry pill
                        Surface(
                            onClick = { activeMode = AddStartMode.BULK },
                            shape = RoundedCornerShape(14.dp),
                            color = if (activeMode == AddStartMode.BULK) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, if (activeMode == AddStartMode.BULK) MaterialTheme.colorScheme.primary else ext.cardBorder),
                            modifier = Modifier.fillMaxWidth().height(44.dp).testTag("add_tab_bulk"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                Icon(
                                    Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = if (activeMode == AddStartMode.BULK) ext.goldBright else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(7.dp))
                                Text(
                                    text = if (isAr) "تسجيل شامل ذكي (عدة منتجات في رسالة واحدة)" else "Smart Bulk AI Entry (multiple items at once)",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (activeMode == AddStartMode.BULK) Color.White else MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                when (activeMode) {
                    AddStartMode.MANUAL -> {
                        item {
                            ManualProductForm(
                                state = state,
                                viewModel = viewModel,
                                selectedImageUri = selectedImageUri,
                                onTakePhoto = ::launchCameraCapture,
                                onPickPhoto = ::launchGalleryPicker,
                                onSaved = onSavedNavigateInventory,
                            )
                        }
                    }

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
                                onTakePhoto = ::launchCameraCapture,
                                onPickPhoto = ::launchGalleryPicker,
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
                }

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
}

@Composable
private fun MockupAddModeCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalBaytiColors.current
    Surface(
        onClick = onClick,
        modifier = modifier.height(82.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else ext.metricTileBg,
        shadowElevation = if (selected) 4.dp else 0.dp,
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) ext.vibrantAccent else ext.cardBorder,
        ),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.primary else Color(0xFF173628),
                modifier = Modifier.size(30.dp),
            )
            Spacer(Modifier.height(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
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
    val sampleAddAr = "عندي في البيت كيس أرز خمسين كيلو، وكيس سكر عشرة كيلو، وكيس دقيق خمسة كيلو، وعبوتين زيت نباتي كل عبوة لتر."
    val sampleAddEn = "I have a 50 kg bag of rice, 10 kg sugar, 5 kg flour, and 2 bottles of cooking oil 1 liter each."
    val sampleConsumeAr = "استهلكنا اليوم كيلو ونصف أرز ومئتين مل زيت"
    val sampleConsumeEn = "Today we used 1.5 kg rice and 200 ml cooking oil"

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
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.White),
                )
                FilterChip(
                    selected = bulkIsConsume,
                    onClick = { onToggleType(true) },
                    label = { Text(if (isArabic) "تسجيل استهلاك" else "Log Consumption") },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = ext.statusWarn, selectedLabelColor = Color.White),
                )
            }

            OutlinedTextField(
                value = text,
                onValueChange = onTextChange,
                modifier = Modifier.fillMaxWidth().height(138.dp).testTag("bulk_text_input"),
                placeholder = {
                    Text(
                        if (bulkIsConsume) (if (isArabic) "مثال: $sampleConsumeAr" else "e.g. $sampleConsumeEn")
                        else (if (isArabic) "اكتب أو تحدث بكل ما في منزلك باللهجة العربية أو الإنجليزية..." else "Type or dictate your items...")
                    )
                },
                shape = RoundedCornerShape(16.dp),
            )

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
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
                OutlinedButton(onClick = onToggleMic, shape = RoundedCornerShape(12.dp), modifier = Modifier.testTag("bulk_mic_btn")) {
                    Icon(
                        if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Mic",
                        tint = if (isListening) ext.statusDanger else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(if (isListening) (if (isArabic) "إيقاف" else "Stop") else (if (isArabic) "إملاء صوتي" else "Dictate"))
                }
            }

            if (speechError != null) Text(speechError, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
            if (aiState is AiTaskState.Error) {
                Surface(shape = RoundedCornerShape(12.dp), color = ext.statusDangerBg, modifier = Modifier.fillMaxWidth()) {
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger, modifier = Modifier.padding(10.dp))
                }
            }

            EmeraldGradientButton(
                onClick = onAnalyze,
                enabled = text.isNotBlank() && aiState !is AiTaskState.Loading,
                height = 54.dp,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth().testTag("bulk_analyze_btn"),
            ) {
                if (aiState is AiTaskState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (isArabic) "جارٍ التحليل بالذكاء الاصطناعي..." else "Analyzing with AI...", color = Color.White)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.goldBright)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        if (bulkIsConsume) (if (isArabic) "استخراج عمليات الاستهلاك" else "Extract Consumption")
                        else (if (isArabic) "تحليل واستخراج المنتجات" else "Extract All Products"),
                        color = Color.White,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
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
                text = if (isArabic) "أوامر صوتية (بدون كتابة)" else "Voice Commands",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = !bulkIsConsume, onClick = { onToggleType(false) }, label = { Text(if (isArabic) "إضافة مخزون" else "Add Stock") })
                FilterChip(selected = bulkIsConsume, onClick = { onToggleType(true) }, label = { Text(if (isArabic) "تسجيل استهلاك" else "Log Used") })
            }

            Box(
                modifier = Modifier
                    .size(104.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(
                        if (isListening) Brush.verticalGradient(listOf(ext.statusDanger, Color(0xFF931A10)))
                        else Brush.verticalGradient(listOf(ext.ctaStart, ext.ctaEnd))
                    )
                    .clickable(onClick = onToggleMic)
                    .testTag("voice_big_mic_btn"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                    contentDescription = if (isListening) "Stop listening" else "Start listening",
                    tint = Color.White,
                    modifier = Modifier.size(44.dp),
                )
            }

            Text(
                text = if (isListening) (if (isArabic) "أستمع إليك الآن... تحدّث بوضوح" else "Listening...")
                else (if (isArabic) "اضغط الميكروفون وتحدّث بلهجتك الطبيعية" else "Tap the microphone and speak naturally"),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )

            if (speechError != null) Text(speechError, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger, textAlign = TextAlign.Center)

            OutlinedTextField(
                value = transcript,
                onValueChange = onTranscriptChange,
                modifier = Modifier.fillMaxWidth().height(108.dp),
                label = { Text(if (isArabic) "النص الملتقط (قابل للتعديل)" else "Captured text (editable)") },
                shape = RoundedCornerShape(14.dp),
            )

            EmeraldGradientButton(
                onClick = onAnalyze,
                enabled = transcript.isNotBlank() && aiState !is AiTaskState.Loading,
                height = 54.dp,
                cornerRadius = 18.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                if (aiState is AiTaskState.Loading) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = ext.goldBright)
                    Spacer(Modifier.width(8.dp))
                    Text(if (isArabic) "تحليل الأمر الصوتي" else "Analyze Voice Input", color = Color.White, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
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
        // Signature Camera Viewfinder Card
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .shadow(4.dp, RoundedCornerShape(22.dp))
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.verticalGradient(listOf(Color(0xFF4F3E2D), Color(0xFF7B5B3A), Color(0xFF9C7248))))
                .clickable(onClick = onTakePhoto),
            contentAlignment = Alignment.Center,
        ) {
            if (selectedImageUri != null) {
                AsyncImage(model = selectedImageUri, contentDescription = "Captured photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                Image(painter = painterResource(id = R.drawable.img_pantry_rice), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.size(160.dp))
            }
            CameraScannerBracketsOverlay(modifier = Modifier.fillMaxSize(), bracketColor = Color(0xFF20C169))
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(12.dp)
                    .size(54.dp)
                    .shadow(8.dp, CircleShape)
                    .clip(CircleShape)
                    .background(Brush.verticalGradient(listOf(ext.ctaStart, ext.ctaEnd)))
                    .border(2.5.dp, Color.White, CircleShape)
                    .clickable(onClick = onTakePhoto)
                    .testTag("camera_capture_btn"),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = if (isArabic) "التقاط صورة" else "Take Photo", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }

        BaytiCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primary, selectedLabelColor = Color.White),
                        )
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(onClick = onTakePhoto, enabled = aiState !is AiTaskState.Loading, modifier = Modifier.weight(1f).height(48.dp), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "التقاط صورة" else "Take Photo")
                    }
                    OutlinedButton(onClick = onPickPhoto, enabled = aiState !is AiTaskState.Loading, modifier = Modifier.weight(1f).height(48.dp).testTag("camera_gallery_btn"), shape = RoundedCornerShape(14.dp)) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (isArabic) "من المعرض" else "Gallery")
                    }
                }
                if (aiState is AiTaskState.Loading) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(if (isArabic) "جارٍ قراءة الصورة والملصقات..." else "Analyzing photo...", style = MaterialTheme.typography.bodySmall)
                    }
                } else if (aiState is AiTaskState.Error) {
                    Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
                }
                Surface(shape = RoundedCornerShape(12.dp), color = ext.metricTileBg) {
                    Row(modifier = Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(
                            text = if (isArabic) "لا يخمن التطبيق محتوى العبوات المغلقة وسيطلب منك التأكيد." else "AI asks you to confirm details for opaque packages.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        BaytiCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(if (isArabic) "بحث بالباركود (Open Food Facts)" else "Barcode Lookup", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = barcodeInput,
                        onValueChange = onBarcodeInputChange,
                        placeholder = { Text(if (isArPlaceholder(isArabic)) "أدخل رقم الباركود..." else "Enter barcode...") },
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("barcode_input"),
                        shape = RoundedCornerShape(12.dp),
                    )
                    Button(onClick = onLookupBarcode, enabled = barcodeInput.isNotBlank() && !barcodeLoading, modifier = Modifier.height(54.dp).testTag("barcode_lookup_btn"), shape = RoundedCornerShape(12.dp)) {
                        if (barcodeLoading) CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                        else Text(if (isArabic) "بحث" else "Lookup")
                    }
                }
                when (barcodeResult) {
                    is BarcodeLookupResult.Found -> {
                        val d = barcodeResult.item
                        Surface(shape = RoundedCornerShape(12.dp), color = ext.statusOkBg, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(if (isArabic) d.nameAr.ifBlank { d.nameEn } else d.nameEn.ifBlank { d.nameAr }, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                Text("${MeasurementEngine.formatWithUnit(d.totalQuantity, d.unitCode, isArabic)}${d.brand?.let { " • $it" }.orEmpty()}", style = MaterialTheme.typography.bodySmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { onAcceptBarcodeDraft(d) }) { Text(if (isArabic) "إضافة للمراجعة" else "Add to Review") }
                                    TextButton(onClick = onClearBarcode) { Text(if (isArabic) "إغلاق" else "Dismiss") }
                                }
                            }
                        }
                    }
                    is BarcodeLookupResult.NotFound -> Text(if (isArabic) "الباركود ${barcodeResult.barcode} غير مسجل. يمكنك إضافته يدوياً." else "Barcode not found.", style = MaterialTheme.typography.bodySmall, color = ext.statusWarn)
                    is BarcodeLookupResult.Error -> Text(barcodeResult.message, style = MaterialTheme.typography.bodySmall, color = ext.statusDanger)
                    null -> Unit
                }
            }
        }
    }
}

private fun isArPlaceholder(isArabic: Boolean): Boolean = isArabic
