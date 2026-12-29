package `in`.dakia.sms.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.dakia.sms.model.AccentPreset
import `in`.dakia.sms.model.AutoDeleteOtpMode
import `in`.dakia.sms.model.LockScreenPrivacyMode
import `in`.dakia.sms.model.PrivacySettings
import `in`.dakia.sms.model.SwipeAction
import `in`.dakia.sms.security.DakiaCrypto
import `in`.dakia.sms.ui.DakiaUiState
import `in`.dakia.sms.ui.components.formatClockTime
import `in`.dakia.sms.ui.theme.DakiaTheme
import `in`.dakia.sms.ui.theme.MonoSmall
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PrivacyZoomScreen(
    state: DakiaUiState,
    onBack: () -> Unit,
    onZoomChange: (Float) -> Unit,
    onUpdateSettings: ((PrivacySettings) -> PrivacySettings) -> Unit,
    onCleanOtpsNow: () -> Unit,
    onRequestDefaultSms: () -> Unit,
    onAddSpamKeyword: (String) -> Unit,
    onRemoveSpamKeyword: (String) -> Unit,
    onUnblockSender: (String) -> Unit,
    onCancelScheduled: (Long) -> Unit,
    onExportBackup: (password: String) -> Unit,
    onImportBackup: (password: String) -> Unit,
    onExportPlainJson: () -> Unit,
    onImportPlainJson: () -> Unit,
    onExportBlocked: () -> Unit,
    onImportBlocked: () -> Unit
) {
    val c = DakiaTheme.colors
    val context = LocalContext.current
    val s = state.settings
    var newKeyword by remember { mutableStateOf("") }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showRestoreDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        // Header matching Stitch PrivacyZoomSettings.html
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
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
            Text("Privacy & Display", style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
        }
        HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            // Zero-Network Vault Status Card
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.surfaceContainer)
                        .border(1.dp, c.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(c.transactionalContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = c.onTransactionalContainer, modifier = Modifier.size(22.dp))
                        }
                        Column {
                            Text("Zero-Network Vault", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                            Text("0 KB sent · No INTERNET permission · AES-256-GCM", style = MonoSmall.copy(fontSize = 11.sp), color = c.transactional)
                        }
                    }
                    Text(
                        text = "Dakia has INTERNET, ACCESS_NETWORK_STATE, and cloud backup stripped from the manifest. All DLT lookups, OTP extraction, and spam checks run 100% on-device.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = c.onSurfaceVariant
                    )
                    if (!state.isDefaultSmsApp) {
                        Button(
                            onClick = onRequestDefaultSms,
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary),
                            shape = CircleShape
                        ) {
                            Text("Set as Default SMS App")
                        }
                    }
                }
            }

            // Pinch-to-Zoom Interactive Preview
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Pinch-to-Zoom Text", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                        Text(String.format(Locale.ENGLISH, "%.1fx", s.zoomScale), style = MonoSmall, color = c.primary)
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(c.surfaceContainerLow)
                            .border(1.dp, c.outlineVariant, RoundedCornerShape(18.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp))
                                .background(c.surfaceContainer)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(topStart = 6.dp, topEnd = 16.dp, bottomEnd = 16.dp, bottomStart = 16.dp))
                                .padding(14.dp)
                        ) {
                            Text(
                                text = "Pinch anywhere inside a thread or inbox to scale SMS text smoothly from 0.8x to 1.8x.",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = (14f * s.zoomScale).sp,
                                    lineHeight = (20f * s.zoomScale).sp
                                ),
                                color = c.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("0.8x", style = MonoSmall, color = c.outline)
                            Slider(
                                value = s.zoomScale,
                                onValueChange = onZoomChange,
                                valueRange = 0.8f..1.8f,
                                steps = 9,
                                modifier = Modifier.weight(1f),
                                colors = SliderDefaults.colors(
                                    thumbColor = c.primary,
                                    activeTrackColor = c.primary,
                                    inactiveTrackColor = c.surfaceContainerHighest
                                )
                            )
                            Text("1.8x", style = MonoSmall, color = c.outline)
                        }
                    }
                }
            }

            // Security & Indian SMS Toggles
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Security & Indian SMS", style = MaterialTheme.typography.titleLarge, color = c.onSurface)

                    ToggleRow(
                        title = "Biometric Vault Lock",
                        description = "Require fingerprint or device PIN to open Dakia.",
                        checked = s.biometricLockEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(biometricLockEnabled = v) } }
                    )
                    ToggleRow(
                        title = "Block Screenshots (FLAG_SECURE)",
                        description = "Prevent screenshots and screen recording of OTPs.",
                        checked = s.blockScreenshots,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(blockScreenshots = v) } }
                    )
                    ToggleRow(
                        title = "Redact OTPs on Lock Screen",
                        description = "Hide OTP digits inside lock-screen notifications.",
                        checked = s.redactOtpOnLockScreen,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(redactOtpOnLockScreen = v) } }
                    )
                    ToggleRow(
                        title = "Auto-Delete OTPs (${s.autoDeleteOtpMode.label})",
                        description = "Clear expired banking & Aadhaar OTPs automatically.",
                        checked = s.autoDeleteOtpMode != AutoDeleteOtpMode.OFF,
                        onCheckedChange = { v ->
                            onUpdateSettings {
                                it.copy(autoDeleteOtpMode = if (v) AutoDeleteOtpMode.HOURS_24 else AutoDeleteOtpMode.OFF)
                            }
                        }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(c.surfaceContainerLow)
                            .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                            .clickable(onClick = onCleanOtpsNow)
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = null, tint = c.transactional, modifier = Modifier.size(18.dp))
                        Text("Clean expired OTPs now", style = MaterialTheme.typography.labelLarge, color = c.transactional)
                    }
                    ToggleRow(
                        title = "Scam & Spoof Warnings",
                        description = "Flag 10-digit numbers pretending to be banks or KYC.",
                        checked = s.scamWarningsEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(scamWarningsEnabled = v) } }
                    )
                    ToggleRow(
                        title = "Mute Promo (-P) Alerts",
                        description = "Deliver -P marketing SMS silently without sound.",
                        checked = s.mutePromoAlerts,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(mutePromoAlerts = v) } }
                    )
                    ToggleRow(
                        title = "Delayed Send (5s Undo)",
                        description = "Hold outgoing SMS for 5 seconds so you can cancel.",
                        checked = s.delayedSendEnabled,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(delayedSendEnabled = v) } }
                    )
                    ToggleRow(
                        title = "AMOLED Pure Black",
                        description = "Use #000000 pixel-off canvas across all screens.",
                        checked = s.amoledPureBlack,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(amoledPureBlack = v) } }
                    )
                    ToggleRow(
                        title = "Block Unknown Numbers",
                        description = "Silence SMS from personal numbers not saved in Contacts.",
                        checked = s.blockUnknownSenders,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(blockUnknownSenders = v) } }
                    )
                    ToggleRow(
                        title = "Send on Enter Key",
                        description = "Use keyboard Enter key to send SMS immediately.",
                        checked = s.sendOnEnter,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(sendOnEnter = v) } }
                    )
                    ToggleRow(
                        title = "Strip Accents (Save SMS)",
                        description = "Fold Latin accents (café → cafe) to stay in 160-char GSM-7 mode.",
                        checked = s.stripAccents,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(stripAccents = v) } }
                    )
                    ToggleRow(
                        title = "SMS Delivery Reports",
                        description = "Track sent & failed status ticks via carrier callbacks.",
                        checked = s.requestDeliveryReports,
                        onCheckedChange = { v -> onUpdateSettings { it.copy(requestDeliveryReports = v) } }
                    )
                }
            }

            // Lock Screen Privacy (3-Mode)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Lock Screen Privacy", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LockScreenPrivacyMode.entries.forEach { mode ->
                            val selected = s.lockScreenMode == mode
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (selected) c.onPrimary else c.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (selected) c.primary else c.surfaceContainer)
                                    .border(1.dp, if (selected) c.primary else c.outlineVariant, CircleShape)
                                    .clickable { onUpdateSettings { it.copy(lockScreenMode = mode) } }
                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                            )
                        }
                    }
                    Text(s.lockScreenMode.description, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                }
            }

            // Accent Color Theme (pure AMOLED)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("AMOLED Accent Color", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        AccentPreset.entries.forEach { preset ->
                            val selected = s.accentPreset == preset
                            val swatch = androidx.compose.ui.graphics.Color(preset.primaryHex)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) c.surfaceContainerHigh else c.surfaceContainerLow)
                                    .border(if (selected) 2.dp else 1.dp, if (selected) swatch else c.outlineVariant, RoundedCornerShape(14.dp))
                                    .clickable { onUpdateSettings { it.copy(accentPreset = preset) } }
                                    .padding(vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Box(modifier = Modifier.size(20.dp).clip(CircleShape).background(swatch))
                                Text(preset.label, style = MonoSmall.copy(fontSize = 10.sp), color = c.onSurface)
                            }
                        }
                    }
                }
            }

            // Customizable Swipe Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Inbox Swipe Actions", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                    Text("Swipe right", style = MaterialTheme.typography.labelSmall, color = c.outline)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SwipeAction.entries.forEach { act ->
                            val sel = s.swipeRightAction == act
                            Text(
                                text = act.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) c.onPrimary else c.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) c.primary else c.surfaceContainer)
                                    .border(1.dp, if (sel) c.primary else c.outlineVariant, CircleShape)
                                    .clickable { onUpdateSettings { it.copy(swipeRightAction = act) } }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                    Text("Swipe left", style = MaterialTheme.typography.labelSmall, color = c.outline)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SwipeAction.entries.forEach { act ->
                            val sel = s.swipeLeftAction == act
                            Text(
                                text = act.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sel) c.onPrimary else c.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (sel) c.primary else c.surfaceContainer)
                                    .border(1.dp, if (sel) c.primary else c.outlineVariant, CircleShape)
                                    .clickable { onUpdateSettings { it.copy(swipeLeftAction = act) } }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Encrypted Local Backup & Restore (.dakia) + Plain JSON & Blocked List
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Offline Backup & Lists", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceContainer)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable { showBackupDialog = true }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = c.primary, modifier = Modifier.size(18.dp))
                            Text("Export .dakia", style = MaterialTheme.typography.labelLarge, color = c.onSurface)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceContainer)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable { showRestoreDialog = true }
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, tint = c.secondary, modifier = Modifier.size(18.dp))
                            Text("Restore .dakia", style = MaterialTheme.typography.labelLarge, color = c.onSurface)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable(onClick = onExportPlainJson)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("Export JSON", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable(onClick = onImportPlainJson)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("Import JSON", style = MaterialTheme.typography.labelLarge, color = c.onSurfaceVariant)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable(onClick = onExportBlocked)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("Export Blocked (.txt)", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        }
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                .clickable(onClick = onImportBlocked)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text("Import Blocked (.txt)", style = MaterialTheme.typography.labelSmall, color = c.onSurfaceVariant)
                        }
                    }
                }
            }

            // Scheduled SMS queue
            if (state.scheduledMessages.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Scheduled Messages (${state.scheduledMessages.size})", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                        state.scheduledMessages.forEach { item ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.surfaceContainer)
                                    .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(Icons.Filled.Schedule, null, tint = c.primary, modifier = Modifier.size(18.dp))
                                    Column {
                                        Text("${item.address} · ${formatClockTime(item.scheduledAtMillis)}", style = MonoSmall, color = c.primary)
                                        Text(item.body, style = MaterialTheme.typography.bodyMedium, color = c.onSurface, maxLines = 1)
                                    }
                                }
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "Cancel",
                                    tint = c.error,
                                    modifier = Modifier.clickable { onCancelScheduled(item.id) }
                                )
                            }
                        }
                    }
                }
            }

            // Spam Keyword Rules
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Spam Keyword Rules", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = newKeyword,
                            onValueChange = { newKeyword = it },
                            placeholder = { Text("Add spam keyword (e.g. lottery)", color = c.outline) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = c.primary,
                                unfocusedBorderColor = c.outlineVariant,
                                focusedTextColor = c.onSurface,
                                unfocusedTextColor = c.onSurface
                            )
                        )
                        Button(
                            onClick = {
                                if (newKeyword.trim().length >= 2) {
                                    onAddSpamKeyword(newKeyword)
                                    newKeyword = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
                        ) { Text("Add") }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.spamKeywords.sorted().forEach { kw ->
                            Row(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(c.surfaceContainerHigh)
                                    .clickable { onRemoveSpamKeyword(kw) }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(kw, style = MonoSmall.copy(fontSize = 11.sp), color = c.onSurfaceVariant, maxLines = 1)
                                Icon(Icons.Filled.Close, null, tint = c.outline, modifier = Modifier.size(12.dp))
                            }
                        }
                    }
                }
            }

            // Blocked senders
            if (state.blockedAddresses.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Blocked Senders (${state.blockedAddresses.size})", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                        state.blockedAddresses.forEach { addr ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(c.surfaceContainerLow)
                                    .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(addr, style = MonoSmall, color = c.error)
                                Text(
                                    "Unblock",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.primary,
                                    modifier = Modifier.clickable { onUnblockSender(addr) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBackupDialog) {
        PassphraseDialog(
            title = "Encrypt Local Backup",
            subtitle = "Choose a passphrase (min ${DakiaCrypto.MIN_PASSPHRASE_LENGTH} chars) to encrypt your settings and SMS using PBKDF2-HMAC-SHA256 + AES-256-GCM.",
            confirmLabel = "Save .dakia File",
            onDismiss = { showBackupDialog = false },
            onConfirm = { pw -> showBackupDialog = false; onExportBackup(pw) }
        )
    }
    if (showRestoreDialog) {
        PassphraseDialog(
            title = "Restore Encrypted Backup",
            subtitle = "Enter the passphrase used when creating your .dakia backup file.",
            confirmLabel = "Choose File",
            onDismiss = { showRestoreDialog = false },
            onConfirm = { pw -> showRestoreDialog = false; onImportBackup(pw) }
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val c = DakiaTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(c.surfaceContainer)
            .border(1.dp, c.outlineVariant, RoundedCornerShape(18.dp))
            .clickable { onCheckedChange(!checked) }
            .padding(16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
            Text(description, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = c.onPrimary,
                checkedTrackColor = c.primary,
                uncheckedThumbColor = c.outline,
                uncheckedTrackColor = c.surfaceContainerHighest,
                uncheckedBorderColor = c.outline
            )
        )
    }
}

@Composable
private fun PassphraseDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val c = DakiaTheme.colors
    var password by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.surfaceContainer,
        title = { Text(title, color = c.onSurface) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    placeholder = { Text("Passphrase", color = c.outline) },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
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
                onClick = { if (password.length >= DakiaCrypto.MIN_PASSPHRASE_LENGTH) onConfirm(password) },
                enabled = password.length >= DakiaCrypto.MIN_PASSPHRASE_LENGTH,
                colors = ButtonDefaults.buttonColors(containerColor = c.primary, contentColor = c.onPrimary)
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.onSurfaceVariant) }
        }
    )
}
