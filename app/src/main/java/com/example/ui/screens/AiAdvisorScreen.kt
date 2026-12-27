package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.core.*
import com.example.data.FinovaAiTools
import com.example.ui.components.*
import com.example.ui.theme.FinovaColors
import com.example.ui.theme.FinovaDesign
import com.example.ui.theme.FinovaEmeraldBrand
import com.example.ui.theme.FinovaForest
import com.example.ui.theme.FinovaWhite
import com.example.ui.theme.MoneyTextStyle
import com.example.viewmodel.AiAdvisorState

@Composable
fun FinovaAiOverlayScreen(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    extraDebtMonthly: Double,
    onExtraDebtChange: (Double) -> Unit,
    aiState: AiAdvisorState,
    aiToolStatus: String?,
    aiConfig: AiConfigState,
    chatMessages: List<AiChatUiMessage>,
    isMinimized: Boolean,
    onToggleMinimize: () -> Unit,
    onSendMessage: (String) -> Unit,
    onConfirmAction: (String, String) -> Unit,
    onCancelAction: (String, String) -> Unit,
    onOpenSettings: () -> Unit,
    onClearHistory: () -> Unit,
    onClose: () -> Unit,
    pendingSyncCount: Int = 0
) {
    val isEn = data.profile.language == "en"
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    val context = LocalContext.current
    var isExpanded by remember { mutableStateOf(false) }
    var promptText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    val voiceController = remember(context) { FinovaVoiceController(context) }
    val voiceState by voiceController.state.collectAsState()
    DisposableEffect(voiceController) { onDispose { voiceController.destroy() } }
    LaunchedEffect(voiceState.partialText) {
        if (voiceState.partialText.isNotBlank() && voiceState.isListening) {
            promptText = voiceState.partialText
        }
    }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening(data.profile.language.ifBlank { "es" }) { promptText = it }
        }
    }

    val isBusy = aiState is AiAdvisorState.Loading || aiState is AiAdvisorState.Streaming
    val streamingText = (aiState as? AiAdvisorState.Streaming)?.partial

    LaunchedEffect(chatMessages.size, streamingText?.length, isBusy, isMinimized) {
        if (!isMinimized && (chatMessages.isNotEmpty() || isBusy)) {
            val extra = if (isBusy) 1 else 0
            val target = (chatMessages.size + extra - 1).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    BackHandler {
        if (isMinimized) onClose() else onToggleMinimize()
    }

    // Subtle glassmorphic minimized pill preserving history
    if (isMinimized) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 92.dp),
            contentAlignment = Alignment.BottomEnd
        ) {
            Surface(
                onClick = onToggleMinimize,
                shape = RoundedCornerShape(50.dp),
                color = (if (design.isDark) Color(0xD91A2220) else Color(0xEBFFFFFF)),
                border = BorderStroke(1.dp, design.accent.copy(alpha = 0.28f)),
                shadowElevation = 6.dp,
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ai_minimized_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        Icons.Rounded.AutoAwesome,
                        contentDescription = "FINOVA AI",
                        tint = design.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (isBusy) "..." else "FINOVA AI",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(
                                if (isBusy) colors.warning else colors.positive,
                                CircleShape
                            )
                    )
                }
            }
        }
        return
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (design.isDark) 0.36f else 0.16f))
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
            .padding(bottom = 78.dp),
        contentAlignment = Alignment.BottomEnd
    ) {
        val windowWidth = (maxWidth * if (maxWidth >= 520.dp) 0.72f else 0.84f)
            .coerceIn(272.dp, 400.dp)
        val windowHeightFraction = if (isExpanded) 0.90f else 0.60f
        val windowHeight = (maxHeight * windowHeightFraction)
            .coerceIn(320.dp, 620.dp)

        val glassBg = if (design.isDark) Color(0xE8161E1C) else Color(0xF0FCFBF9)
        val glassBorder = if (design.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f)

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = glassBg,
            border = BorderStroke(1.dp, glassBorder),
            shadowElevation = 12.dp,
            modifier = Modifier
                .width(windowWidth)
                .height(windowHeight)
                .testTag("ai_floating_window")
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Minimal Header: icon + name + status dot + minimize + close ONLY
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 4.dp, top = 6.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .background(design.accent.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = design.accent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Text(
                        text = "FINOVA AI",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val dotColor = when (aiState) {
                        is AiAdvisorState.Loading, is AiAdvisorState.Streaming -> colors.warning
                        is AiAdvisorState.Error -> colors.negative
                        AiAdvisorState.Idle -> colors.positive
                    }
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .background(dotColor, CircleShape)
                    )
                    Spacer(Modifier.weight(1f))
                    IconButton(
                        onClick = { isExpanded = !isExpanded },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("ai_window_expand_btn")
                    ) {
                        Icon(
                            if (isExpanded) Icons.Rounded.CloseFullscreen else Icons.Rounded.OpenInFull,
                            contentDescription = if (isExpanded) "Compactar" else "Expandir",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleMinimize,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("ai_window_minimize_btn")
                    ) {
                        Icon(
                            Icons.Rounded.Remove,
                            contentDescription = if (isEn) "Minimize" else "Minimizar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(40.dp)
                            .testTag("ai_overlay_back_btn")
                    ) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = if (isEn) "Close" else "Cerrar",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                HorizontalDivider(color = glassBorder)

                // Compact conversation stream
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (chatMessages.isEmpty() && !isBusy) {
                        item(key = "floating_empty") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 10.dp, horizontal = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = if (isEn) "How can I help with your finances?" else "¿En qué te ayudo hoy?",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                val emptyPrompts = if (isEn) {
                                    buildList {
                                        if (pendingSyncCount > 0) add("Pending detections ($pendingSyncCount)")
                                        add("My balance")
                                        add("Spending this month")
                                        add("Analyze my debts")
                                    }
                                } else {
                                    buildList {
                                        if (pendingSyncCount > 0) add("Movimientos pendientes ($pendingSyncCount)")
                                        add("Mi balance")
                                        add("¿Cuánto gasté este mes?")
                                        add("Analiza mis deudas")
                                    }
                                }
                                emptyPrompts.forEach { q ->
                                    val cleanPrompt = q.substringBefore(" (")
                                    Surface(
                                        onClick = { if (!isBusy) onSendMessage(cleanPrompt) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(1.dp, glassBorder),
                                        modifier = Modifier
                                            .defaultMinSize(minHeight = 40.dp)
                                            .minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = q,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    items(chatMessages, key = { it.id }) { msg ->
                        AiChatBubble(
                            message = msg,
                            isEn = isEn,
                            onConfirmAction = { actionId -> onConfirmAction(msg.id, actionId) },
                            onCancelAction = { actionId -> onCancelAction(msg.id, actionId) }
                        )
                    }

                    if (aiState is AiAdvisorState.Streaming && aiState.partial.isNotBlank()) {
                        item(key = "floating_stream") {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.widthIn(max = windowWidth * 0.9f)
                            ) {
                                Text(
                                    text = aiState.partial,
                                    style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                )
                            }
                        }
                    } else if (aiState is AiAdvisorState.Loading) {
                        item(key = "floating_loading") {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = design.accent
                                )
                                Text(
                                    text = aiToolStatus ?: if (isEn) "Thinking..." else "Respondiendo...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (aiState is AiAdvisorState.Error && chatMessages.lastOrNull()?.contentKind != "ERROR") {
                        item(key = "floating_err") {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = colors.negativeContainer
                            ) {
                                Text(
                                    text = aiState.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.negative,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }
                }

                // Contextual quick suggestion chips while talking to FINOVA AI
                val floatingSuggestions = remember(isEn, chatMessages.size, chatMessages.lastOrNull()?.id, pendingSyncCount) {
                    buildAiQuickSuggestions(
                        isEn = isEn,
                        chatMessages = chatMessages,
                        pendingSyncCount = pendingSyncCount
                    )
                }
                AnimatedVisibility(visible = chatMessages.isNotEmpty() && !isBusy) {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 2.dp, bottom = 0.dp)
                            .testTag("ai_floating_suggestions_row"),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(floatingSuggestions, key = { it }) { chip ->
                            val cleanPrompt = chip.substringBefore(" (")
                            Surface(
                                onClick = {
                                    if (!isBusy) onSendMessage(cleanPrompt)
                                },
                                shape = RoundedCornerShape(50.dp),
                                color = if (design.isDark) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, design.accent.copy(alpha = 0.22f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 32.dp)
                                    .testTag("ai_floating_suggestion_chip")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = design.accent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Text(
                                        text = chip,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.5.sp),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Compact floating rounded input bar
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = if (design.isDark) 0.65f else 0.72f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        androidx.compose.foundation.text.BasicTextField(
                            value = promptText,
                            onValueChange = { promptText = it },
                            maxLines = 3,
                            textStyle = MaterialTheme.typography.bodySmall.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 13.sp
                            ),
                            cursorBrush = androidx.compose.ui.graphics.SolidColor(design.accent),
                            modifier = Modifier
                                .weight(1f)
                                .padding(vertical = 10.dp)
                                .testTag("ai_floating_input"),
                            decorationBox = { inner ->
                                if (promptText.isEmpty()) {
                                    Text(
                                        text = if (voiceState.isListening) {
                                            if (isEn) "Listening..." else "Escuchando..."
                                        } else {
                                            if (isEn) "Message..." else "Escribe..."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (voiceState.isListening) colors.negative
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                inner()
                            }
                        )
                        IconButton(
                            onClick = {
                                if (voiceState.isListening) {
                                    voiceController.stopListening()
                                } else {
                                    val ok = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (ok) {
                                        voiceController.startListening(data.profile.language.ifBlank { "es" }) {
                                            promptText = it
                                        }
                                    } else {
                                        micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                    }
                                }
                            },
                            modifier = Modifier
                                .size(40.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_floating_voice_btn")
                        ) {
                            Icon(
                                if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = if (isEn) "Voice" else "Voz",
                                tint = if (voiceState.isListening) colors.negative else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        FilledIconButton(
                            onClick = {
                                if (promptText.isNotBlank() && !isBusy) {
                                    onSendMessage(promptText)
                                    promptText = ""
                                }
                            },
                            enabled = !isBusy && promptText.isNotBlank(),
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = design.accent,
                                contentColor = design.onAccent,
                                disabledContainerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)
                            ),
                            modifier = Modifier
                                .size(38.dp)
                                .minimumInteractiveComponentSize()
                                .testTag("ai_floating_send_btn")
                        ) {
                            Icon(
                                Icons.AutoMirrored.Rounded.Send,
                                contentDescription = if (isEn) "Send" else "Enviar",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiAdvisorScreen(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    extraDebtMonthly: Double,
    onExtraDebtChange: (Double) -> Unit,
    aiState: AiAdvisorState,
    aiToolStatus: String? = null,
    aiConfig: AiConfigState = AiConfigState(),
    chatMessages: List<AiChatUiMessage> = emptyList(),
    onAskAdvisor: (String) -> Unit,
    onConfirmAction: (String, String) -> Unit = { _, _ -> },
    onCancelAction: (String, String) -> Unit = { _, _ -> },
    onOpenSettings: () -> Unit = {},
    bottomClearance: androidx.compose.ui.unit.Dp = 104.dp,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val isEn = s.isEnglish
    val cur = data.profile.primaryCurrency.ifBlank { "DOP" }
    val masked = data.profile.hideBalances
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    val context = LocalContext.current

    var subMode by remember { mutableStateOf(0) } // 0 = Chat FINOVA AI, 1 = Diagnóstico y Optimizador
    var promptText by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    // On-device Spanish/English voice input controller
    val voiceController = remember(context) { FinovaVoiceController(context) }
    val voiceState by voiceController.state.collectAsState()
    DisposableEffect(voiceController) {
        onDispose { voiceController.destroy() }
    }
    LaunchedEffect(voiceState.partialText) {
        if (voiceState.partialText.isNotBlank() && voiceState.isListening) {
            promptText = voiceState.partialText
        }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceController.startListening(data.profile.language.ifBlank { "es" }) { transcript ->
                promptText = transcript
            }
        }
    }

    val isBusy = aiState is AiAdvisorState.Loading || aiState is AiAdvisorState.Streaming

    LaunchedEffect(chatMessages.size, isBusy) {
        if (subMode == 0 && (chatMessages.isNotEmpty() || isBusy)) {
            val target = (chatMessages.size + 1).coerceAtLeast(0)
            runCatching { listState.animateScrollToItem(target) }
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Mode switcher: FINOVA AI Chat vs Calculated Optimizer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScrollablePillTabs(
                tabs = listOf(
                    s.t("Asistente AI", "AI Assistant"),
                    s.t("Diagnóstico", "Diagnostics")
                ),
                selectedIndex = subMode,
                onSelect = { subMode = it },
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onOpenSettings,
                modifier = Modifier
                    .size(48.dp)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f), CircleShape)
                    .testTag("ai_settings_chip_btn")
            ) {
                Icon(
                    Icons.Rounded.Tune,
                    contentDescription = s.t("Ajustes IA", "AI settings"),
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (subMode == 1) {
            DiagnosticsAndOptimizerSection(
                data = data,
                report = report,
                cur = cur,
                masked = masked,
                extraDebtMonthly = extraDebtMonthly,
                onExtraDebtChange = onExtraDebtChange,
                bottomClearance = bottomClearance,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (chatMessages.isEmpty()) {
                    item {
                        FinovaHeroSurface(
                            baseColor = design.heroPrimarySurface,
                            highlightColor = FinovaEmeraldBrand,
                            cornerRadius = 26.dp,
                            contentPadding = PaddingValues(20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .background(FinovaWhite, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = FinovaForest
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "FINOVA AI",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = s.t(
                                            "Conectado a tus cuentas reales. Pide consultas o prepara movimientos con confirmación segura.",
                                            "Connected to your real accounts. Ask questions or prepare confirmed actions."
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = Color.White.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.VerifiedUser,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "${aiConfig.selectedModel.labelEs} · Firebase AI Logic",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                items(chatMessages, key = { it.id }) { msg ->
                    AiChatBubble(
                        message = msg,
                        isEn = isEn,
                        onConfirmAction = { actionId -> onConfirmAction(msg.id, actionId) },
                        onCancelAction = { actionId -> onCancelAction(msg.id, actionId) }
                    )
                }

                if (aiState is AiAdvisorState.Streaming && aiState.partial.isNotBlank()) {
                    item(key = "ai_streaming") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(0.9f)
                        ) {
                            Text(
                                text = aiState.partial,
                                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 20.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else if (aiState is AiAdvisorState.Loading) {
                    item(key = "ai_loading") {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth(0.88f)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = design.accent
                                )
                                Text(
                                    text = aiToolStatus ?: s.t("Analizando tus finanzas reales...", "Analyzing your real finances..."),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (aiState is AiAdvisorState.Error && chatMessages.lastOrNull()?.contentKind != "ERROR") {
                    item(key = "ai_error") {
                        FinovaCard(containerColor = colors.negativeContainer) {
                            Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = colors.negative)
                        }
                    }
                }
            }

            // Contextual quick suggestions
            val suggestions = remember(isEn, chatMessages.size, chatMessages.lastOrNull()?.id) {
                buildAiQuickSuggestions(
                    isEn = isEn,
                    chatMessages = chatMessages,
                    pendingSyncCount = 0
                )
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(suggestions, key = { it }) { chip ->
                    val cleanPrompt = chip.substringBefore(" (")
                    SuggestionChip(
                        onClick = { if (!isBusy) onAskAdvisor(cleanPrompt) },
                        label = { Text(chip, style = MaterialTheme.typography.labelMedium, maxLines = 1) },
                        modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                    )
                }
            }

            // Voice status / error feedback
            AnimatedVisibility(visible = voiceState.isListening || voiceState.error != null) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (voiceState.isListening) {
                        Icon(
                            Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = colors.negative,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = s.t("Escuchando en español...", "Listening..."),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.negative,
                            modifier = Modifier.weight(1f)
                        )
                    } else if (voiceState.error != null) {
                        Text(
                            text = voiceState.error.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.negative,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { voiceController.clearError() }) {
                            Text(s.t("OK", "OK"))
                        }
                    }
                }
            }

            // Input bar with Mic + Send
            Surface(
                color = design.navSurfaceColor,
                shadowElevation = 4.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .padding(bottom = bottomClearance),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = promptText,
                        onValueChange = { promptText = it },
                        placeholder = {
                            Text(
                                s.t("Escribe o habla con FINOVA AI...", "Type or talk to FINOVA AI..."),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        maxLines = 3,
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_prompt_input")
                    )
                    FilledTonalIconButton(
                        onClick = {
                            if (voiceState.isListening) {
                                voiceController.stopListening()
                            } else {
                                val hasPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasPerm) {
                                    voiceController.startListening(data.profile.language.ifBlank { "es" }) { transcript ->
                                        promptText = transcript
                                    }
                                } else {
                                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = if (voiceState.isListening) colors.negativeContainer else MaterialTheme.colorScheme.surfaceVariant,
                            contentColor = if (voiceState.isListening) colors.negative else MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_voice_button")
                    ) {
                        Icon(
                            if (voiceState.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (voiceState.isListening) s.t("Detener voz", "Stop voice")
                            else s.t("Hablar", "Voice input")
                        )
                    }
                    FilledIconButton(
                        onClick = {
                            if (promptText.isNotBlank() && !isBusy) {
                                onAskAdvisor(promptText)
                                promptText = ""
                            }
                        },
                        enabled = !isBusy && promptText.isNotBlank(),
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = design.accent,
                            contentColor = design.onAccent
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("ai_send_button")
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = s.t("Enviar", "Send")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AiChatBubble(
    message: AiChatUiMessage,
    isEn: Boolean,
    onConfirmAction: (String) -> Unit,
    onCancelAction: (String) -> Unit
) {
    val colors = FinovaColors.current
    val design = FinovaDesign.current

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (message.isUser) Alignment.End else Alignment.Start,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (message.isUser) 20.dp else 6.dp,
                bottomEnd = if (message.isUser) 6.dp else 20.dp
            ),
            color = if (message.isUser) design.accent else MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = if (message.isUser) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 330.dp)
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
                if (!message.isUser) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Text(
                            text = "FINOVA AI",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = design.accent
                        )
                        val (badgeText, badgeBg, badgeFg) = when (message.contentKind) {
                            "RECOMMENDATION" -> Triple(
                                if (isEn) "Recommendation" else "Recomendación",
                                colors.infoContainer, colors.info
                            )
                            "ESTIMATE" -> Triple(
                                if (isEn) "Estimate" else "Estimación",
                                colors.warningContainer, colors.warning
                            )
                            "ERROR" -> Triple(
                                if (isEn) "Error" else "Error",
                                colors.negativeContainer, colors.negative
                            )
                            else -> Triple(
                                if (isEn) "Real data" else "Dato real",
                                colors.positiveContainer, colors.positive
                            )
                        }
                        Surface(color = badgeBg, shape = RoundedCornerShape(50.dp)) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = badgeFg,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (message.isUser) design.onAccent else MaterialTheme.colorScheme.onSurface
                )
                if (!message.isUser && message.toolsUsed.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(message.toolsUsed) { tool ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(50.dp)
                            ) {
                                Text(
                                    text = FinovaAiTools.toolDisplayLabel(tool, isEn),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        message.pendingActions.forEach { action ->
            PendingAiActionCard(
                action = action,
                isEn = isEn,
                onConfirm = { onConfirmAction(action.id) },
                onCancel = { onCancelAction(action.id) }
            )
        }
    }
}

@Composable
private fun PendingAiActionCard(
    action: PendingAiAction,
    isEn: Boolean,
    onConfirm: () -> Unit,
    onCancel: () -> Unit
) {
    val colors = FinovaColors.current
    val design = FinovaDesign.current
    val isSensitive = action.riskLevel == AiRiskLevel.CONFIRM_TWICE
    val borderColor = when (action.status) {
        PendingActionStatus.EXECUTED -> colors.positive
        PendingActionStatus.CANCELLED -> MaterialTheme.colorScheme.outlineVariant
        PendingActionStatus.FAILED -> colors.negative
        PendingActionStatus.AWAITING_SECOND_CONFIRM -> colors.negative
        PendingActionStatus.PENDING -> if (isSensitive) colors.warning else design.accent
    }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.2.dp, borderColor.copy(alpha = 0.65f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_action_card_${action.type.name.lowercase()}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (isSensitive) Icons.Rounded.WarningAmber else Icons.Rounded.TaskAlt,
                        contentDescription = null,
                        tint = borderColor,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = action.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (action.subtitle.isNotBlank()) {
                            Text(
                                text = action.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                val statusText = when (action.status) {
                    PendingActionStatus.PENDING -> if (isEn) "Pending" else "Pendiente"
                    PendingActionStatus.AWAITING_SECOND_CONFIRM -> if (isEn) "2nd confirm" else "2da conf."
                    PendingActionStatus.EXECUTED -> if (isEn) "Executed" else "Ejecutada"
                    PendingActionStatus.CANCELLED -> if (isEn) "Cancelled" else "Cancelada"
                    PendingActionStatus.FAILED -> if (isEn) "Error" else "Error"
                }
                Surface(
                    color = borderColor.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelSmall,
                        color = borderColor,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            if (action.summaryRows.isNotEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        action.summaryRows.forEach { (k, v) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = k,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = v,
                                    style = MoneyTextStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            if (!action.warningText.isNullOrBlank()) {
                Text(
                    text = action.warningText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isSensitive) colors.negative else colors.warning
                )
            }

            when (action.status) {
                PendingActionStatus.PENDING,
                PendingActionStatus.AWAITING_SECOND_CONFIRM -> {
                    val isSecondStep = action.status == PendingActionStatus.AWAITING_SECOND_CONFIRM
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onCancel,
                            shape = RoundedCornerShape(50.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_action_cancel_btn")
                        ) {
                            Text(if (isEn) "Cancel" else "Cancelar")
                        }
                        Button(
                            onClick = onConfirm,
                            shape = RoundedCornerShape(50.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSecondStep || isSensitive) colors.negative else design.accent,
                                contentColor = Color.White
                            ),
                            modifier = Modifier
                                .weight(1.2f)
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("ai_action_confirm_btn")
                        ) {
                            Text(
                                text = when {
                                    isSecondStep -> if (isEn) "Confirm finally" else "Confirmar definitivamente"
                                    isSensitive -> if (isEn) "Continue (1/2)" else "Continuar (1/2)"
                                    else -> if (isEn) "Confirm" else "Confirmar"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                else -> {
                    if (!action.resultMessage.isNullOrBlank()) {
                        Text(
                            text = action.resultMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = borderColor,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsAndOptimizerSection(
    data: FinovaDataSnapshot,
    report: FinancialHealthReport,
    cur: String,
    masked: Boolean,
    extraDebtMonthly: Double,
    onExtraDebtChange: (Double) -> Unit,
    bottomClearance: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier
) {
    val s = LocalFinovaStrings.current
    val colors = FinovaColors.current

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            FinovaCard {
                Text(s.t("Diagnóstico calculado", "Calculated Diagnostics"), style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                DiagnosticRow(
                    s.t("Ingresos comprometidos", "Committed income"),
                    "${String.format("%.1f%%", report.committedIncomePercent)}",
                    if (report.committedIncomePercent > 60) colors.negative else colors.positive
                )
                DiagnosticRow(
                    s.t("Deuda / Ingreso (DTI)", "Debt / Income (DTI)"),
                    "${String.format("%.1f%%", report.debtToIncomePercent)}",
                    if (report.debtToIncomePercent > 35) colors.warning else colors.positive
                )
                DiagnosticRow(
                    s.t("Cobertura de liquidez", "Liquidity runway"),
                    "${String.format("%.1f meses", report.liquidityRunwayMonths)}",
                    if (report.liquidityRunwayMonths < 3) colors.warning else colors.positive
                )
                DiagnosticRow(
                    s.t("Ahorro mensual sugerido (20%)", "Suggested monthly savings (20%)"),
                    CurrencyHelper.format(report.recommendedMonthlySavings, cur, masked),
                    colors.info
                )
                if (report.unusualExpenses.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Surface(color = colors.warningContainer, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            s.t(
                                "Gasto inusual detectado: ${report.unusualExpenses.first().description} (${CurrencyHelper.format(report.unusualExpenses.first().amount, report.unusualExpenses.first().currency, masked)})",
                                "Unusual expense detected: ${report.unusualExpenses.first().description}"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        if (data.loans.any { it.loanStatus() == LoanStatus.ACTIVE }) {
            item {
                FinovaCard {
                    Text(s.t("Optimizador de Deudas: Avalancha vs Bola de Nieve", "Debt Optimizer: Avalanche vs Snowball"), style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        s.t(
                            "Aporte mensual adicional: ${CurrencyHelper.format(extraDebtMonthly, cur, masked)}",
                            "Extra monthly payment: ${CurrencyHelper.format(extraDebtMonthly, cur, masked)}"
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.positive
                    )
                    Slider(
                        value = extraDebtMonthly.toFloat().coerceIn(0f, 30000f),
                        onValueChange = { onExtraDebtChange((it / 500f).toInt() * 500.0) },
                        valueRange = 0f..30000f
                    )
                    Spacer(Modifier.height(6.dp))
                    MultiLineDebtChart(
                        avalancheCurve = report.avalancheResult.balanceCurve,
                        snowballCurve = report.snowballResult.balanceCurve
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StrategyMiniBox(
                            title = "Avalancha",
                            months = "${report.avalancheResult.totalMonths} meses",
                            saved = CurrencyHelper.formatCompact(report.avalancheResult.interestSavedVsBaseline, cur, masked),
                            accent = colors.positive,
                            modifier = Modifier.weight(1f)
                        )
                        StrategyMiniBox(
                            title = "Bola de Nieve",
                            months = "${report.snowballResult.totalMonths} meses",
                            saved = CurrencyHelper.formatCompact(report.snowballResult.interestSavedVsBaseline, cur, masked),
                            accent = colors.info,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (report.avalancheResult.payoffOrder.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "${s.t("Orden sugerido (Avalancha)", "Suggested order (Avalanche)")}: ${report.avalancheResult.payoffOrder.joinToString(" → ")}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(bottomClearance)) }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        MoneyText(value, color = valueColor, fontSize = 13.sp)
    }
}

@Composable
private fun StrategyMiniBox(title: String, months: String, saved: String, accent: Color, modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = accent.copy(alpha = 0.12f)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
            Text(months, style = MaterialTheme.typography.titleSmall)
            Text("Ahorro int.: $saved", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

internal fun buildAiQuickSuggestions(
    isEn: Boolean,
    chatMessages: List<AiChatUiMessage>,
    pendingSyncCount: Int
): List<String> {
    val lastText = chatMessages.lastOrNull()?.text.orEmpty().lowercase()
    val pendingLabel = if (pendingSyncCount > 0) {
        if (isEn) "Pending detections ($pendingSyncCount)" else "Movimientos pendientes ($pendingSyncCount)"
    } else null

    val contextual = when {
        listOf("deuda", "préstamo", "prestamo", "avalancha", "debt", "loan").any { it in lastText } -> {
            if (isEn) listOf(
                "Avalanche payoff plan",
                "My balance",
                "Upcoming bills",
                "How much did I spend?"
            ) else listOf(
                "Plan avalancha de deudas",
                "Mi balance",
                "Mis pagos pendientes",
                "¿Cuánto gasté este mes?"
            )
        }
        listOf("gast", "ingreso", "flujo", "ahorro", "spend", "expense", "income", "cashflow").any { it in lastText } -> {
            if (isEn) listOf(
                "Recent transactions",
                "Add RD$2,500 electricity",
                "Analyze my debts",
                "My subscriptions"
            ) else listOf(
                "Últimos movimientos",
                "Registra RD$2,500 de luz",
                "Analiza mis deudas",
                "Mis suscripciones"
            )
        }
        listOf("pendiente", "revisión", "revision", "banco", "pending", "detection").any { it in lastText } -> {
            if (isEn) listOf(
                "My balance",
                "Recent transactions",
                "How much did I spend?",
                "Upcoming bills"
            ) else listOf(
                "Mi balance",
                "Últimos movimientos",
                "¿Cuánto gasté este mes?",
                "Mis pagos pendientes"
            )
        }
        listOf("balance", "saldo", "patrimonio", "net worth").any { it in lastText } -> {
            if (isEn) listOf(
                "How much did I spend?",
                "My debts",
                "Recent transactions",
                "My subscriptions"
            ) else listOf(
                "¿Cuánto gasté este mes?",
                "¿Cuánto debo?",
                "Últimos movimientos",
                "Mis suscripciones"
            )
        }
        else -> {
            if (isEn) listOf(
                "My balance",
                "How much did I spend?",
                "Add RD$2,500 electricity",
                "Upcoming bills",
                "Analyze my debts"
            ) else listOf(
                "Mi balance",
                "¿Cuánto gasté este mes?",
                "Registra RD$2,500 de luz",
                "Mis pagos pendientes",
                "Analiza mis deudas"
            )
        }
    }

    return buildList {
        if (pendingLabel != null) add(pendingLabel)
        addAll(contextual)
    }.distinct().take(5)
}

