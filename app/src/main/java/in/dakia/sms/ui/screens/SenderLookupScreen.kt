package `in`.dakia.sms.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.dakia.sms.dlt.DltDecoder
import `in`.dakia.sms.dlt.TraiDirectory
import `in`.dakia.sms.model.DltSuffix
import `in`.dakia.sms.model.SmsCategory
import `in`.dakia.sms.ui.DakiaUiState
import `in`.dakia.sms.ui.components.DltSuffixBadge
import `in`.dakia.sms.ui.components.SenderAvatar
import `in`.dakia.sms.ui.components.suffixColors
import `in`.dakia.sms.ui.theme.DakiaTheme
import `in`.dakia.sms.ui.theme.MonoSmall

@Composable
fun SenderLookupScreen(
    initialHeader: String?,
    state: DakiaUiState,
    onBack: () -> Unit,
    onMoveToCategory: (String, SmsCategory) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit
) {
    val c = DakiaTheme.colors
    var query by remember(initialHeader) {
        mutableStateOf(initialHeader?.takeIf { it.isNotBlank() } ?: "JD-HDFCBK-T")
    }
    var showCategoryMenu by remember { mutableStateOf(false) }

    val traiVersion by TraiDirectory.loadedVersion.collectAsState()
    val decoded = remember(query, traiVersion) { DltDecoder.decode(query.ifBlank { "JD-HDFCBK-T" }) }
    val isBlocked = state.blockedAddresses.contains(decoded.rawAddress.uppercase().trim())
    val sc = suffixColors(decoded.suffix)

    var matchingEntities by remember { mutableStateOf(DltDecoder.KNOWN_ENTITIES.take(25)) }
    LaunchedEffect(query, traiVersion) {
        if (query.isNotBlank()) delay(100)
        val searchKey = if (decoded.isDltHeader) decoded.entityCode else query
        matchingEntities = withContext(Dispatchers.Default) {
            DltDecoder.searchEntities(searchKey).take(25)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
    ) {
        // Header matching Stitch SenderLookup.html
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.surface)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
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
                Text("Sender Lookup", style = MaterialTheme.typography.headlineMedium, color = c.onSurface)
            }
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(c.surfaceContainer)
                    .border(1.dp, c.outlineVariant, CircleShape)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Filled.Storage, contentDescription = null, tint = c.secondary, modifier = Modifier.size(12.dp))
                Text(
                    text = if (traiVersion > 0) "TRAI DB · $traiVersion" else "LOCAL DB",
                    style = MonoSmall.copy(fontSize = 10.sp),
                    color = c.secondary
                )
            }
        }
        HorizontalDivider(thickness = 1.dp, color = c.outlineVariant)

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // Search DLT Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(999.dp))
                            .background(c.surfaceContainer)
                            .border(1.dp, c.outlineVariant, RoundedCornerShape(999.dp))
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = c.outline, modifier = Modifier.size(20.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text("Enter header (e.g. VM-UIDAI-G)", style = MonoSmall, color = c.outline)
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = { query = it.uppercase() },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                                    color = c.onSurface
                                ),
                                cursorBrush = SolidColor(c.primary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text(
                            text = "Try -G",
                            style = MaterialTheme.typography.labelSmall,
                            color = c.primary,
                            modifier = Modifier.clickable { query = "VM-UIDAI-G" }
                        )
                    }

                    // Quick try chips (including numeric TRAI header 80008!)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("JD-HDFCBK-T", "AX-ZOMATO-S", "VM-UIDAI-G", "AD-MYNTRA-P", "80008").forEach { sample ->
                            val chipLabel = if (sample.all { it.isDigit() }) "#$sample" else sample.takeLast(2)
                            Text(
                                text = chipLabel,
                                style = MonoSmall,
                                color = if (query == sample) c.onPrimary else c.onSurfaceVariant,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(if (query == sample) c.primary else c.surfaceContainerLow)
                                    .border(1.dp, c.outlineVariant, CircleShape)
                                    .clickable { query = sample }
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Decoded Sender Dossier Card matching Stitch SenderLookup.html
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(c.surfaceContainer)
                        .border(1.dp, c.outlineVariant, RoundedCornerShape(20.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SenderAvatar(
                            dltInfo = decoded,
                            size = 56.dp,
                            hasWarning = isBlocked
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = decoded.displayName,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = c.onSurface
                                )
                                if (decoded.isVerified) {
                                    Icon(
                                        imageVector = Icons.Filled.Verified,
                                        contentDescription = "Verified",
                                        tint = sc.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else if (decoded.isPersonalNumber) {
                                    Icon(
                                        imageVector = Icons.Filled.Warning,
                                        contentDescription = "Unverified personal number",
                                        tint = c.service,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${decoded.rawAddress} · ${decoded.knownEntity?.note ?: if (decoded.isPersonalNumber) "Unverified Mobile" else "Offline Lookup"}",
                                style = MonoSmall,
                                color = c.onSurfaceVariant
                            )
                        }
                    }

                    // Official TRAI TCCCPR 2018 Principal Entity ("Who") & Purpose ("What")
                    if (decoded.principalEntity != null || decoded.isDltHeader) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp))
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (decoded.principalEntity != null) {
                                    "WHO · TRAI Registered Principal Entity"
                                } else {
                                    "WHO · Sender Header Record"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = c.outline
                            )
                            Text(
                                text = decoded.principalEntity ?: decoded.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                color = c.onSurface
                            )
                            Text(
                                text = if (decoded.suffix != DltSuffix.NONE) {
                                    "WHAT · ${decoded.suffix.label} (${decoded.suffix.badgeText}): ${decoded.suffix.description}"
                                } else {
                                    "WHAT · ${decoded.effectiveCategory.displayName} message header"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = c.onSurfaceVariant
                            )
                        }
                    }

                    // 4-Part TRAI DLT Anatomy Grid (Table A Operator + Table B Service Area)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnatomyTile(
                                label = "Operator (Table A)",
                                value = if (decoded.operatorCode != "-") "${decoded.operatorCode} · ${decoded.operatorName}" else decoded.operatorName,
                                valueColor = c.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            AnatomyTile(
                                label = "Service Area (Table B)",
                                value = if (decoded.circleCode != "-") "${decoded.circleCode} · ${decoded.circleName}" else decoded.circleName,
                                valueColor = c.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AnatomyTile(
                                label = "Entity Header",
                                value = decoded.entityCode,
                                valueColor = c.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            AnatomyTile(
                                label = "Category Suffix",
                                value = if (decoded.suffix != DltSuffix.NONE) "${decoded.suffix.badgeText} · ${decoded.suffix.label}" else "None",
                                valueColor = sc.accent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Action Buttons
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(CircleShape)
                                    .background(c.surfaceContainerHigh)
                                    .border(1.dp, c.outlineVariant, CircleShape)
                                    .clickable { showCategoryMenu = true }
                                    .padding(vertical = 10.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = c.onSurface, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "  Move to ${decoded.effectiveCategory.displayName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = c.onSurface
                                )
                            }
                            DropdownMenu(
                                expanded = showCategoryMenu,
                                onDismissRequest = { showCategoryMenu = false },
                                containerColor = c.surfaceContainerHigh
                            ) {
                                listOf(
                                    SmsCategory.FINANCE,
                                    SmsCategory.GOVT,
                                    SmsCategory.PERSONAL,
                                    SmsCategory.PROMO,
                                    SmsCategory.SPAM
                                ).forEach { cat ->
                                    DropdownMenuItem(
                                        text = { Text(cat.displayName, color = c.onSurface) },
                                        onClick = {
                                            showCategoryMenu = false
                                            onMoveToCategory(decoded.rawAddress, cat)
                                        }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (isBlocked) c.surfaceContainerHigh else c.errorContainer)
                                .clickable { onToggleBlock(decoded.rawAddress, !isBlocked) }
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = if (isBlocked) c.onSurface else c.onErrorContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isBlocked) "Unblock" else "Block",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isBlocked) c.onSurface else c.onErrorContainer
                            )
                        }
                    }
                }
            }

            // Complete TRAI DLT Suffix Guide
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Indian SMS Suffix Guide", style = MaterialTheme.typography.titleLarge, color = c.onSurface)
                    listOf(DltSuffix.T, DltSuffix.S, DltSuffix.G, DltSuffix.P).forEach { sfx ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(c.surfaceContainerLow)
                                .border(1.dp, c.outlineVariant, RoundedCornerShape(16.dp))
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text("${sfx.label} (${sfx.badgeText})", style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                                Text(sfx.description, style = MaterialTheme.typography.bodyMedium, color = c.onSurfaceVariant)
                            }
                            DltSuffixBadge(suffix = sfx)
                        }
                    }
                }
            }

            // Offline Verified Entity Directory
            item {
                val totalDb = if (TraiDirectory.isLoaded) "${TraiDirectory.size} TRAI headers" else "${DltDecoder.KNOWN_ENTITIES.size} curated senders"
                Text(
                    text = "Offline Entity Directory ($totalDb)",
                    style = MaterialTheme.typography.titleLarge,
                    color = c.onSurface
                )
            }
            items(matchingEntities, key = { it.code }) { entity ->
                val sampleHeader = when {
                    entity.code.all { it.isDigit() } -> entity.code
                    entity.defaultSuffix == DltSuffix.G -> "VM-${entity.code}-G"
                    entity.defaultSuffix == DltSuffix.P -> "AD-${entity.code}-P"
                    entity.defaultSuffix == DltSuffix.S -> "AX-${entity.code}-S"
                    else -> "JD-${entity.code}-T"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(c.surfaceContainerLow)
                        .border(1.dp, c.outlineVariant, RoundedCornerShape(14.dp))
                        .clickable { query = sampleHeader }
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(entity.displayName, style = MaterialTheme.typography.titleMedium, color = c.onSurface)
                        Text(entity.code, style = MonoSmall, color = c.outline)
                    }
                    DltSuffixBadge(suffix = entity.defaultSuffix)
                }
            }
        }
    }
}

@Composable
private fun AnatomyTile(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    val c = DakiaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(c.surfaceContainerLow)
            .border(1.dp, c.outlineVariant, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = c.outline)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace),
            color = valueColor,
            maxLines = 2
        )
    }
}
