package `in`.dakia.sms.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.dakia.sms.dlt.OtpAndScamEngine
import `in`.dakia.sms.model.SmsMessageItem
import `in`.dakia.sms.ui.DakiaUiState
import `in`.dakia.sms.ui.components.OtpCopyChip
import `in`.dakia.sms.ui.components.SenderAvatar
import `in`.dakia.sms.ui.components.copySensitiveText
import `in`.dakia.sms.ui.components.formatClockTime
import `in`.dakia.sms.ui.components.pinchToZoomScale
import `in`.dakia.sms.ui.theme.DakiaTheme
import `in`.dakia.sms.ui.theme.MonoLarge
import `in`.dakia.sms.ui.theme.MonoSmall
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MessageThreadScreen(
    state: DakiaUiState,
    onBack: () -> Unit,
    onOpenLookup: (String) -> Unit,
    onZoomChange: (Float) -> Unit,
    onSelectSim: (Int) -> Unit,
    onSendSms: (address: String, body: String, simSlot: Int) -> Unit,
    onCancelPendingSend: () -> Unit,
    onScheduleSms: (address: String, body: String, simSlot: Int, triggerAtMillis: Long) -> Unit,
    onDeleteMessage: (Long) -> Unit,
    onForwardMessage: (String) -> Unit,
    onLoadDraft: (String) -> String,
    onSaveDraft: (String, String) -> Unit,
    onConsumePrefillDraft: () -> Unit,
    onStatus: (String) -> Unit
) {
    val c = DakiaTheme.colors
    val context = LocalContext.current
    val thread = state.activeThread ?: return
    var draft by remember(thread.address) {
        mutableStateOf(state.prefillDraft ?: onLoadDraft(thread.address))
    }
    var showAttachMenu by remember { mutableStateOf(false) }
    var pendingUrlCheck by remember { mutableStateOf<Pair<String, List<String>>?>(null) }
    var infoDialogMessage by remember { mutableStateOf<SmsMessageItem?>(null) }
    var forwardText by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    LaunchedEffect(state.prefillDraft) {
        if (!state.prefillDraft.isNullOrBlank()) {
            draft = state.prefillDraft
            onConsumePrefillDraft()
        }
    }

    LaunchedEffect(draft, thread.address) {
        // Debounce Keystore AES-256-GCM draft writes so typing stays silky smooth
        kotlinx.coroutines.delay(300)
        onSaveDraft(thread.address, draft)
    }

    val latestOtpMsg = remember(state.activeMessages) {
        state.activeMessages.lastOrNull { it.isIncoming && it.otpCode != null }
    }
    val hasScam = remember(state.activeMessages) {
        state.activeMessages.any { it.scam.isFlagged }
    }

    LaunchedEffect(state.activeMessages.size) {
        if (state.activeMessages.isNotEmpty()) {
            listState.scrollToItem(state.activeMessages.lastIndex)
        }
    }

    val zoom = state.settings.zoomScale

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        // Contextual Thread Header matching Stitch MessageThread.html
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(c.surfaceContainer)
                    .border(1.dp, c.outlineVariant, CircleShape)
                    .clickable(onClick = onBack),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = c.onSurface, modifier = Modifier.size(18.dp))
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable { onOpenLookup(thread.address) },
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SenderAvatar(dltInfo = thread.dltInfo, size = 38.dp, hasWarning = hasScam)
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = thread.dltInfo.displayName,
                            style = MaterialTheme.typography.titleMedium,
                            color = c.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (thread.dltInfo.isVerified && !hasScam) {
                            Icon(
                                imageVector = Icons.Filled.Verified,
                                contentDescription = "Verified",
                                tint = c.transactional,
                                modifier = Modifier.size(15.dp)
                            )
                        } else if (hasScam) {
                            Icon(
                                imageVector = Icons.Filled.Warning,
                                contentDescription = "Scam Warning",
                                tint = c.error,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(thread.address)
                            thread.dltInfo.principalEntity?.let { pe ->
                                append(" · ")
                                append(`in`.dakia.sms.dlt.TraiDirectory.formatEntityName(pe))
                            }
                        },
                        style = MonoSmall.copy(fontSize = 11.sp),
                        color = if (hasScam) c.error else c.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Call dialer button (ACTION_DIAL — zero extra CALL_PHONE permission!)
            if (thread.dltInfo.isPersonalNumber) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(c.surfaceContainer)
                        .border(1.dp, c.outlineVariant, CircleShape)
                        .clickable {
                            val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(thread.address)}"))
                            runCatching { context.startActivity(dial) }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Call, contentDescription = "Call sender", tint = c.transactional, modifier = Modifier.size(16.dp))
                }
            }

            // Pinch-to-Zoom Live Scale Control (- 1.0x +)
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.surfaceContainer)
                    .border(1.dp, c.outlineVariant, CircleShape)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onZoomChange(zoom - 0.1f) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Remove, contentDescription = "Zoom out", tint = c.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
                Text(
                    text = String.format(Locale.ENGLISH, "%.1fx", zoom),
                    style = MonoSmall.copy(fontSize = 11.sp),
                    color = c.primary
                )
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .clickable { onZoomChange(zoom + 0.1f) },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Zoom in", tint = c.onSurfaceVariant, modifier = Modifier.size(15.dp))
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)

        // Smart OTP Extraction Banner matching Stitch MessageThread.html
        if (latestOtpMsg?.otpCode != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(c.surfaceContainerHigh)
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "LATEST OTP · ${(latestOtpMsg.otpPurpose ?: "VERIFICATION").uppercase()}",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.transactional
                    )
                    Text(
                        text = latestOtpMsg.otpCode,
                        style = MonoLarge,
                        color = c.onSurface
                    )
                }
                OtpCopyChip(
                    code = latestOtpMsg.otpCode,
                    filledPrimary = true,
                    labelPrefix = "Copy OTP "
                )
            }
        }

        // Scam / Impersonation Warning Banner
        if (hasScam && state.settings.scamWarningsEnabled) {
            val reasons = state.activeMessages.flatMap { it.scam.reasons }.distinct().take(2)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(c.errorContainer)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Filled.Warning, contentDescription = null, tint = c.onErrorContainer, modifier = Modifier.size(18.dp))
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text("Offline Scam Alert", style = MaterialTheme.typography.titleMedium, color = c.onErrorContainer)
                    reasons.forEach { reason ->
                        Text("• $reason", style = MaterialTheme.typography.bodyMedium, color = c.onErrorContainer)
                    }
                }
            }
        }

        // Delayed Send Undo Bar
        AnimatedVisibility(visible = state.pendingSend != null) {
            state.pendingSend?.let { ps ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.primaryContainer)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Sending via SIM ${ps.simSlot + 1} in ${ps.secondsLeft}s…",
                        style = MaterialTheme.typography.labelLarge,
                        color = c.onPrimaryContainer
                    )
                    TextButton(onClick = onCancelPendingSend) {
                        Text("UNDO", color = c.onPrimaryContainer, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Message Stream (Pinch-to-Zoom enabled!)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .pinchToZoomScale(zoom, onScaleChange = onZoomChange),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "vault_chip") {
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Today · 100% Offline Vault",
                        style = MonoSmall,
                        color = c.outline,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(c.surfaceContainerLow)
                            .border(1.dp, c.outlineVariant, CircleShape)
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }

            items(state.activeMessages, key = { it.id }) { msg ->
                MessageBubble(
                    msg = msg,
                    zoomScale = zoom,
                    suffix = thread.dltInfo.suffix,
                    simName = state.sims.firstOrNull { it.slotIndex == msg.simSlot }?.shortLabel ?: "SIM ${msg.simSlot + 1}",
                    onCopyText = {
                        copySensitiveText(context, "SMS", msg.body)
                        onStatus("Message copied")
                    },
                    onShareText = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, msg.body)
                        }
                        runCatching { context.startActivity(Intent.createChooser(shareIntent, "Share SMS")) }
                    },
                    onForward = { forwardText = msg.body },
                    onShowInfo = { infoDialogMessage = msg },
                    onDelete = { onDeleteMessage(msg.id) },
                    onLinkTap = { url ->
                        pendingUrlCheck = url to OtpAndScamEngine.analyzeUrl(url)
                    }
                )
            }
        }

        HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)

        // Bottom Composer Bar matching Stitch MessageThread.html (with GSM-7 / Unicode segment counter & Multi-SIM switcher)
        val previewDraft = remember(draft, state.settings.stripAccents) {
            if (state.settings.stripAccents) OtpAndScamEngine.stripLatinAccents(draft) else draft
        }
        val segInfo = remember(previewDraft) { OtpAndScamEngine.calculateSmsSegments(previewDraft) }
        val activeSim = state.sims.firstOrNull { it.slotIndex == state.selectedSimSlot }
        val simTint = if (state.selectedSimSlot == 1) c.transactional else c.primary

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
        ) {
            // Large, thumb-friendly Dual-SIM selector bar (always visible & clear!)
            if (state.sims.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Send via",
                        style = MaterialTheme.typography.labelSmall,
                        color = c.outline
                    )
                    state.sims.forEach { sim ->
                        val selected = state.selectedSimSlot == sim.slotIndex
                        val tint = if (sim.slotIndex == 1) c.transactional else c.primary
                        Row(
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) tint.copy(alpha = 0.20f) else c.surfaceContainer)
                                .border(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) tint else c.outlineVariant,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectSim(sim.slotIndex) }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.SimCard,
                                contentDescription = sim.shortLabel,
                                tint = if (selected) tint else c.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = sim.shortLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) tint else c.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, top = 2.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
            Box {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(c.surfaceContainer)
                        .border(1.dp, c.outlineVariant, CircleShape)
                        .clickable { showAttachMenu = true },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Schedule or quick reply", tint = c.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
                DropdownMenu(
                    expanded = showAttachMenu,
                    onDismissRequest = { showAttachMenu = false },
                    containerColor = c.surfaceContainerHigh
                ) {
                    fun schedulePreset(label: String, triggerMillis: Long) {
                        showAttachMenu = false
                        if (draft.isNotBlank()) {
                            onScheduleSms(thread.address, draft.trim(), state.selectedSimSlot, triggerMillis)
                            draft = ""
                        } else {
                            onStatus("Type a message first to schedule ($label)")
                        }
                    }
                    val tonight8pm = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 20); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                        if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
                    }.timeInMillis
                    val tomorrow9am = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, 1)
                        set(Calendar.HOUR_OF_DAY, 9); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0)
                    }.timeInMillis

                    DropdownMenuItem(
                        text = { Text("Schedule in 10 mins", color = c.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.Schedule, null, tint = c.primary) },
                        onClick = { schedulePreset("10m", System.currentTimeMillis() + 10 * 60_000L) }
                    )
                    DropdownMenuItem(
                        text = { Text("Schedule in 1 hour", color = c.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.Schedule, null, tint = c.service) },
                        onClick = { schedulePreset("1h", System.currentTimeMillis() + 60 * 60_000L) }
                    )
                    DropdownMenuItem(
                        text = { Text("Schedule tonight 8:00 PM", color = c.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.Schedule, null, tint = c.govt) },
                        onClick = { schedulePreset("8 PM", tonight8pm) }
                    )
                    DropdownMenuItem(
                        text = { Text("Schedule tomorrow 9:00 AM", color = c.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.Schedule, null, tint = c.transactional) },
                        onClick = { schedulePreset("9 AM", tomorrow9am) }
                    )
                    DropdownMenuItem(
                        text = { Text("Custom date & time…", color = c.onSurface) },
                        leadingIcon = { Icon(Icons.Filled.DateRange, null, tint = c.primary) },
                        onClick = {
                            showAttachMenu = false
                            if (draft.isBlank()) {
                                onStatus("Type a message first to schedule it")
                            } else {
                                val cal = Calendar.getInstance()
                                val textToSchedule = draft.trim()
                                DatePickerDialog(
                                    context,
                                    { _, year, month, day ->
                                        TimePickerDialog(
                                            context,
                                            { _, hour, minute ->
                                                val chosen = Calendar.getInstance().apply {
                                                    set(year, month, day, hour, minute, 0)
                                                }.timeInMillis
                                                if (chosen > System.currentTimeMillis() + 30_000L) {
                                                    onScheduleSms(thread.address, textToSchedule, state.selectedSimSlot, chosen)
                                                    draft = ""
                                                } else {
                                                    onStatus("Pick a future date & time")
                                                }
                                            },
                                            cal.get(Calendar.HOUR_OF_DAY),
                                            (cal.get(Calendar.MINUTE) + 5) % 60,
                                            false
                                        ).show()
                                    },
                                    cal.get(Calendar.YEAR),
                                    cal.get(Calendar.MONTH),
                                    cal.get(Calendar.DAY_OF_MONTH)
                                ).show()
                            }
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Quick reply: STOP PROMO", color = c.onSurface) },
                        onClick = { showAttachMenu = false; draft = "STOP PROMO" }
                    )
                    DropdownMenuItem(
                        text = { Text("Quick reply: OK, thanks!", color = c.onSurface) },
                        onClick = { showAttachMenu = false; draft = "OK, thanks!" }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(999.dp))
                    .background(c.surfaceContainer)
                    .border(1.dp, c.outlineVariant, RoundedCornerShape(999.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    if (draft.isEmpty()) {
                        Text(
                            text = "SMS · ${activeSim?.shortLabel ?: "SIM ${state.selectedSimSlot + 1}"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.outline
                        )
                    }
                    BasicTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = c.onSurface),
                        cursorBrush = SolidColor(c.primary),
                        keyboardOptions = KeyboardOptions(
                            imeAction = if (state.settings.sendOnEnter) ImeAction.Send else ImeAction.Default
                        ),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (state.settings.sendOnEnter && draft.isNotBlank()) {
                                    val toSend = draft.trim()
                                    draft = ""
                                    onSaveDraft(thread.address, "")
                                    onSendSms(thread.address, toSend, state.selectedSimSlot)
                                }
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 4
                    )
                }

                // Clean GSM-7 / Unicode segment counter inside text box (SIM picker now has its own roomy bar above)
                if (segInfo.segments > 0) {
                    Text(
                        text = "${segInfo.remaining}/${segInfo.segments}${if (segInfo.isUnicode) "U" else ""}",
                        style = MonoSmall.copy(fontSize = 11.sp),
                        color = simTint,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(simTint.copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(if (draft.isNotBlank()) c.primary else c.surfaceContainerHigh)
                    .clickable(enabled = draft.isNotBlank()) {
                        val toSend = draft.trim()
                        draft = ""
                        onSaveDraft(thread.address, "")
                        onSendSms(thread.address, toSend, state.selectedSimSlot)
                    },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Send",
                    tint = if (draft.isNotBlank()) c.onPrimary else c.outline,
                    modifier = Modifier.size(19.dp)
                )
            }
            }
        }
    }

    // In-app Forward SMS Dialog (100% inside Dakia)
    forwardText?.let { textToForward ->
        var targetNum by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { forwardText = null },
            containerColor = c.surfaceContainer,
            title = { Text("Forward SMS", color = c.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = textToForward,
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                    androidx.compose.material3.OutlinedTextField(
                        value = targetNum,
                        onValueChange = { targetNum = it },
                        placeholder = { Text("Recipient phone number", color = c.outline) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = c.primary,
                            unfocusedBorderColor = c.outlineVariant,
                            focusedTextColor = c.onSurface,
                            unfocusedTextColor = c.onSurface
                        )
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (targetNum.isNotBlank()) {
                            onSendSms(targetNum.trim(), textToForward, state.selectedSimSlot)
                            forwardText = null
                        }
                    },
                    enabled = targetNum.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                ) { Text("Forward") }
            },
            dismissButton = {
                TextButton(onClick = { forwardText = null }) { Text("Cancel", color = c.onSurfaceVariant) }
            }
        )
    }

    // Message Info Dialog
    infoDialogMessage?.let { msg ->
        val fullTime = SimpleDateFormat("dd MMM yyyy, hh:mm:ss a", Locale.ENGLISH).format(Date(msg.timestamp))
        val seg = OtpAndScamEngine.calculateSmsSegments(msg.body)
        val simName = state.sims.firstOrNull { it.slotIndex == msg.simSlot }?.shortLabel ?: "SIM ${msg.simSlot + 1}"
        AlertDialog(
            onDismissRequest = { infoDialogMessage = null },
            containerColor = c.surfaceContainer,
            title = { Text("Message Details", color = c.onSurface) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Sender: ${msg.address}", style = MonoSmall, color = c.primary)
                    thread.dltInfo.principalEntity?.let { pe ->
                        Text("TRAI Entity: $pe", style = MaterialTheme.typography.bodyMedium, color = c.onSurface)
                    }
                    if (thread.dltInfo.operatorCode != "-") {
                        Text("Origin: ${thread.dltInfo.operatorCode} · ${thread.dltInfo.operatorName}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        Text("Circle: ${thread.dltInfo.circleCode} · ${thread.dltInfo.circleName}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    }
                    Text("Direction: ${if (msg.isIncoming) "Received" else "Sent"}", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text("Time: $fullTime", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text("SIM: $simName", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text("Length: ${seg.charCount} chars · ${seg.segments} segment(s) (${if (seg.isUnicode) "Unicode" else "GSM-7"})", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                    Text("Scam Risk: ${msg.scam.riskLevel.name}", style = MonoSmall, color = if (msg.scam.isFlagged) c.error else c.transactional)
                    if (msg.scam.reasons.isNotEmpty()) {
                        msg.scam.reasons.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium, color = c.error) }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { infoDialogMessage = null }) { Text("Close", color = c.primary) }
            }
        )
    }

    // Link Safety Confirmation Dialog (Zero silent phishing clicks + strict http/https scheme validation)
    pendingUrlCheck?.let { (url, reasons) ->
        val safeUrl = OtpAndScamEngine.toSafeWebUrl(url)
        AlertDialog(
            onDismissRequest = { pendingUrlCheck = null },
            containerColor = c.surfaceContainer,
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (reasons.isNotEmpty() || safeUrl == null) Icons.Filled.Warning else Icons.Filled.Link,
                        contentDescription = null,
                        tint = if (reasons.isNotEmpty() || safeUrl == null) c.error else c.primary
                    )
                    Text(
                        text = if (safeUrl == null) "Blocked Unsafe Link" else if (reasons.isNotEmpty()) "Suspicious Link Warning" else "Open Link?",
                        color = c.onSurface
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(url, style = MonoSmall, color = if (reasons.isNotEmpty() || safeUrl == null) c.error else c.primary)
                    if (safeUrl == null) {
                        Text(
                            "This link uses a non-web scheme that could trigger unintended actions on your phone. Dakia blocked opening it.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant
                        )
                    } else if (reasons.isNotEmpty()) {
                        reasons.forEach { r ->
                            Text("• $r", style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                        }
                    } else {
                        Text(
                            "Dakia is offline and won't fetch previews. Only open links from senders you trust.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = c.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                if (safeUrl != null) {
                    Button(
                        onClick = {
                            pendingUrlCheck = null
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(safeUrl)).apply {
                                addCategory(Intent.CATEGORY_BROWSABLE)
                            }
                            runCatching { context.startActivity(intent) }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (reasons.isNotEmpty()) c.errorContainer else c.primary,
                            contentColor = if (reasons.isNotEmpty()) c.onErrorContainer else c.onPrimary
                        )
                    ) { Text(if (reasons.isNotEmpty()) "Open Anyway" else "Open") }
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingUrlCheck = null }) {
                    Text("Cancel", color = c.onSurfaceVariant)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubble(
    msg: SmsMessageItem,
    zoomScale: Float,
    suffix: `in`.dakia.sms.model.DltSuffix,
    simName: String,
    onCopyText: () -> Unit,
    onShareText: () -> Unit,
    onForward: () -> Unit,
    onShowInfo: () -> Unit,
    onDelete: () -> Unit,
    onLinkTap: (String) -> Unit
) {
    val c = DakiaTheme.colors
    var menuOpen by remember { mutableStateOf(false) }
    val scaledSize = (14f * zoomScale).sp
    val scaledLine = (20f * zoomScale).sp

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = if (msg.isIncoming) Alignment.Start else Alignment.End,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        val bubbleShape = if (msg.isIncoming) {
            RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
        } else {
            RoundedCornerShape(topStart = 16.dp, topEnd = 6.dp, bottomEnd = 16.dp, bottomStart = 16.dp)
        }
        val bg = when {
            !msg.isIncoming -> c.primaryContainer
            msg.scam.isFlagged -> c.errorContainer.copy(alpha = 0.35f)
            else -> c.surfaceContainer
        }
        val borderColor = if (msg.scam.isFlagged) c.error.copy(alpha = 0.6f) else c.outlineVariant
        val textColor = if (msg.isIncoming) c.onSurface else c.onPrimaryContainer

        Box {
            Column(
                modifier = Modifier
                    .widthIn(max = 310.dp)
                    .clip(bubbleShape)
                    .background(bg)
                    .then(if (msg.isIncoming) Modifier.border(1.dp, borderColor, bubbleShape) else Modifier)
                    .combinedClickable(onClick = {}, onLongClick = { menuOpen = true })
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = msg.body,
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = scaledSize, lineHeight = scaledLine),
                    color = textColor
                )

                // Financial highlight footer pill (tap-to-copy amount!)
                if (msg.isIncoming && msg.financial != null && (msg.financial.amount != null || msg.financial.accountHint != null)) {
                    val finContext = LocalContext.current
                    HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(enabled = msg.financial.amount != null) {
                                msg.financial.amount?.let { amt ->
                                    copySensitiveText(finContext, "Amount", amt)
                                    android.widget.Toast.makeText(finContext, "Copied $amt", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        msg.financial.amount?.let {
                            Text(it, style = MonoSmall, color = c.transactional)
                        }
                        if (msg.financial.amount != null && msg.financial.accountHint != null) {
                            Text("·", color = c.outline)
                        }
                        msg.financial.accountHint?.let {
                            Text(it, style = MonoSmall, color = c.outline)
                        }
                        msg.financial.amount?.let {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy amount", tint = c.outline, modifier = Modifier.size(12.dp))
                        }
                    }
                }

                // Inline Copy OTP chip
                if (msg.isIncoming && msg.otpCode != null) {
                    OtpCopyChip(code = msg.otpCode, suffix = suffix)
                }

                // Smart inline copy/call chips for phone numbers, UPI IDs, emails, PNRs, orders & promo codes
                val smartEntities = remember(msg.body) { OtpAndScamEngine.extractSmartEntities(msg.body) }
                if (msg.isIncoming && smartEntities.isNotEmpty()) {
                    val ctx = LocalContext.current
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        smartEntities.forEach { entity ->
                            when (entity.type) {
                                OtpAndScamEngine.SmartEntityType.PHONE -> {
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(c.surfaceContainerHigh)
                                            .border(1.dp, c.outlineVariant, CircleShape)
                                            .clickable {
                                                copySensitiveText(ctx, "Phone", entity.value)
                                                android.widget.Toast.makeText(ctx, "Copied ${entity.value}", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = c.primary, modifier = Modifier.size(12.dp))
                                        Text(entity.label, style = MonoSmall.copy(fontSize = 11.sp), color = c.primary)
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(c.transactionalContainer)
                                            .clickable {
                                                val dial = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(entity.value)}"))
                                                runCatching { ctx.startActivity(dial) }
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.Call, contentDescription = null, tint = c.onTransactionalContainer, modifier = Modifier.size(12.dp))
                                        Text("Call", style = MonoSmall.copy(fontSize = 11.sp), color = c.onTransactionalContainer)
                                    }
                                }
                                else -> {
                                    val chipTint = when (entity.type) {
                                        OtpAndScamEngine.SmartEntityType.UPI -> c.transactional
                                        OtpAndScamEngine.SmartEntityType.COUPON -> c.promo
                                        OtpAndScamEngine.SmartEntityType.REFERENCE -> c.govt
                                        else -> c.service
                                    }
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(c.surfaceContainerHigh)
                                            .border(1.dp, c.outlineVariant, CircleShape)
                                            .clickable {
                                                copySensitiveText(ctx, entity.label, entity.value)
                                                android.widget.Toast.makeText(ctx, "Copied ${entity.label}: ${entity.value}", android.widget.Toast.LENGTH_SHORT).show()
                                            }
                                            .padding(horizontal = 9.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = chipTint, modifier = Modifier.size(12.dp))
                                        Text(
                                            text = "${entity.label}: ${entity.value}",
                                            style = MonoSmall.copy(fontSize = 11.sp),
                                            color = chipTint,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Safe-checked link chips
                if (msg.isIncoming && msg.links.isNotEmpty()) {
                    msg.links.forEach { link ->
                        val suspicious = msg.scam.suspiciousLinks.any { it.url == link }
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (suspicious) c.errorContainer else c.surfaceContainerHigh)
                                .clickable { onLinkTap(link) }
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = if (suspicious) Icons.Filled.Warning else Icons.Filled.Link,
                                contentDescription = null,
                                tint = if (suspicious) c.onErrorContainer else c.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (suspicious) "Unsafe: $link" else link,
                                style = MonoSmall.copy(fontSize = 11.sp),
                                color = if (suspicious) c.onErrorContainer else c.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = menuOpen,
                onDismissRequest = { menuOpen = false },
                containerColor = c.surfaceContainerHigh
            ) {
                DropdownMenuItem(
                    text = { Text("Copy text", color = c.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.ContentCopy, null, tint = c.primary) },
                    onClick = { menuOpen = false; onCopyText() }
                )
                DropdownMenuItem(
                    text = { Text("Share", color = c.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.Share, null, tint = c.onSurfaceVariant) },
                    onClick = { menuOpen = false; onShareText() }
                )
                DropdownMenuItem(
                    text = { Text("Forward", color = c.onSurface) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.Forward, null, tint = c.primary) },
                    onClick = { menuOpen = false; onForward() }
                )
                DropdownMenuItem(
                    text = { Text("Message info", color = c.onSurface) },
                    leadingIcon = { Icon(Icons.Filled.Info, null, tint = c.govt) },
                    onClick = { menuOpen = false; onShowInfo() }
                )
                DropdownMenuItem(
                    text = { Text("Delete message", color = c.error) },
                    leadingIcon = { Icon(Icons.Filled.Delete, null, tint = c.error) },
                    onClick = { menuOpen = false; onDelete() }
                )
            }
        }

        val simTint = if (msg.simSlot == 1) c.transactional else c.primary
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Text(
                text = formatClockTime(msg.timestamp),
                style = MonoSmall.copy(fontSize = 11.sp),
                color = c.outline
            )
            Text("·", color = c.outline)
            Text(
                text = simName,
                style = MonoSmall.copy(fontSize = 10.sp),
                color = simTint
            )
            if (!msg.isIncoming) {
                Icon(
                    imageVector = when (msg.deliveryStatus) {
                        -1 -> Icons.Filled.ErrorOutline
                        2 -> Icons.Filled.DoneAll
                        else -> Icons.Filled.Check
                    },
                    contentDescription = null,
                    tint = if (msg.deliveryStatus == -1) c.error else c.primary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }
    }
}
