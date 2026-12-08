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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.LocalBaytiColors
import com.example.ui.viewmodel.AiTaskState
import com.example.ui.viewmodel.BaytiUiState
import com.example.ui.viewmodel.BaytiViewModel
import com.example.util.NetworkUtils
import com.example.util.SpeechCaptureController

@Composable
fun AssistantScreen(
    state: BaytiUiState,
    viewModel: BaytiViewModel,
    onBack: () -> Unit,
) {
    val isAr = state.isArabic
    val ext = LocalBaytiColors.current
    val context = LocalContext.current
    val listState = rememberLazyListState()
    val isOnline = remember(state.messages.size, state.summaries.size) { NetworkUtils.isOnline(context) }

    var input by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }

    val speech = remember(context) { SpeechCaptureController(context) }
    DisposableEffect(speech) { onDispose { speech.stop() } }

    fun startMic() {
        speech.startListening(
            isArabic = isAr,
            onPartialResult = { input = it },
            onFinalResult = { input = it },
            onError = { viewModel.showMessage(it) },
            onListeningChanged = { isListening = it },
        )
    }

    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startMic()
    }

    val quickPrompts = remember(isAr) {
        if (isAr) listOf(
            "كم بقي في بيتي؟",
            "كم سيكفيني الأرز؟",
            "ماذا أحتاج أن أشتري؟",
            "ما المنتجات القريبة من الانتهاء؟",
            "كم صرفت هذا الشهر؟",
            "أين وضعت الدقيق؟",
        ) else listOf(
            "What do I have at home?",
            "How long will rice last?",
            "What should I buy?",
            "What is expiring soon?",
            "How much did I spend this month?",
        )
    }

    val isBusy = state.assistantState is AiTaskState.Loading || state.assistantState is AiTaskState.Streaming

    LaunchedEffect(state.messages.size, state.assistantState) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .imePadding(),
    ) {
        // Header
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
                .background(Brush.verticalGradient(listOf(ext.headerEnd, ext.headerStart)))
                .statusBarsPadding()
                .padding(horizontal = 8.dp, vertical = 10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("assistant_back")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
                Box(
                    modifier = Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.SmartToy, contentDescription = null, tint = ext.goldBright, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAr) "مساعد مخزون بيتي الذكي" else "Bayti Stock Assistant",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = if (!isOnline) {
                            if (isAr) "وضع بدون إنترنت • إجابات فورية من مخزونك المحلي (${state.summaries.size} صنف)"
                            else "Offline mode · Instant answers from local stock (${state.summaries.size} items)"
                        } else {
                            if (isAr) "يجيب من بيانات مخزونك الحقيقية (${state.summaries.size} صنف)"
                            else "Grounded in your live inventory (${state.summaries.size} items)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.88f),
                    )
                }
            }
        }

        // Messages
        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (state.messages.isEmpty() && !isBusy) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.SmartToy,
                        title = if (isAr) "اسألني أي شيء عن بيتك" else "Ask Me About Your Home Stock",
                        body = if (isAr) "يعمل حتى بدون إنترنت! اضغط أي سؤال جاهز بالأسفل أو اكتب مثلاً: كم بقي في بيتي؟ كم سيكفيني الأرز؟ ماذا أحتاج للشراء؟"
                        else "Works even offline! Tap any quick question below or ask: How long will rice last? What needs restocking?",
                    )
                }
            }

            items(state.messages, key = { it.id }) { msg ->
                ChatBubble(text = msg.text, fromUser = msg.fromUser)
            }

            when (val ai = state.assistantState) {
                is AiTaskState.Loading -> item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text(
                            if (isAr) "جارٍ فحص مخزونك..." else "Checking your inventory...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                is AiTaskState.Streaming -> item {
                    ChatBubble(text = ai.partialText, fromUser = false)
                }
                is AiTaskState.Error -> item {
                    Surface(shape = RoundedCornerShape(14.dp), color = ext.statusDangerBg, modifier = Modifier.fillMaxWidth()) {
                        Text(ai.message, color = ext.statusDanger, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(12.dp))
                    }
                }
                AiTaskState.Idle -> Unit
            }
        }

        // Quick question chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(quickPrompts) { prompt ->
                AssistChip(
                    onClick = { if (!isBusy) viewModel.sendAssistantMessage(prompt) },
                    label = { Text(prompt, style = MaterialTheme.typography.labelMedium) },
                )
            }
        }

        // Composer
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 4.dp,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                IconButton(
                    onClick = {
                        if (isListening) {
                            speech.stop()
                            isListening = false
                        } else {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (ok) startMic() else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    modifier = Modifier.size(48.dp).testTag("assistant_mic_btn"),
                ) {
                    Icon(
                        if (isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                        contentDescription = "Voice",
                        tint = if (isListening) ext.statusDanger else MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text(if (isAr) "اكتب سؤالك عن المخزون..." else "Ask about your inventory...") },
                    modifier = Modifier.weight(1f).testTag("assistant_input"),
                    shape = RoundedCornerShape(18.dp),
                    maxLines = 3,
                )
                Surface(
                    onClick = {
                        val txt = input.trim()
                        if (txt.isNotBlank() && !isBusy) {
                            input = ""
                            viewModel.sendAssistantMessage(txt)
                        }
                    },
                    modifier = Modifier.size(48.dp).testTag("assistant_send_btn"),
                    shape = CircleShape,
                    color = if (input.isNotBlank() && !isBusy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send",
                            tint = if (input.isNotBlank() && !isBusy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(text: String, fromUser: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (fromUser) 18.dp else 4.dp,
                bottomEnd = if (fromUser) 4.dp else 18.dp,
            ),
            color = if (fromUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shadowElevation = 1.dp,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (fromUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }
    }
}
