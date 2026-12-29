package `in`.dakia.sms.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.PersistableBundle
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.AssuredWorkload
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ElectricBolt
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import `in`.dakia.sms.model.BrandIconType
import `in`.dakia.sms.model.DltInfo
import `in`.dakia.sms.model.DltSuffix
import `in`.dakia.sms.ui.theme.DakiaTheme
import `in`.dakia.sms.ui.theme.MonoSmall
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class SuffixColors(val bg: Color, val fg: Color, val accent: Color)

@Composable
fun suffixColors(suffix: DltSuffix): SuffixColors {
    val c = DakiaTheme.colors
    return when (suffix) {
        DltSuffix.T -> SuffixColors(c.transactionalContainer, c.onTransactionalContainer, c.transactional)
        DltSuffix.S -> SuffixColors(c.serviceContainer, c.onServiceContainer, c.service)
        DltSuffix.G -> SuffixColors(c.govtContainer, c.onGovtContainer, c.govt)
        DltSuffix.P -> SuffixColors(c.promoContainer, c.onPromoContainer, c.promo)
        DltSuffix.NONE -> SuffixColors(c.surfaceContainerHighest, c.onSurface, c.primary)
    }
}

fun iconForBrand(type: BrandIconType): ImageVector = when (type) {
    BrandIconType.BANK -> Icons.Filled.AccountBalance
    BrandIconType.UPI -> Icons.Filled.Payments
    BrandIconType.GOVT -> Icons.Filled.AssuredWorkload
    BrandIconType.DELIVERY -> Icons.Filled.LocalShipping
    BrandIconType.ECOMMERCE -> Icons.Filled.ShoppingBag
    BrandIconType.TELECOM -> Icons.Filled.SimCard
    BrandIconType.TRAVEL -> Icons.Filled.Flight
    BrandIconType.HEALTH -> Icons.Filled.LocalHospital
    BrandIconType.UTILITY -> Icons.Filled.ElectricBolt
    BrandIconType.PROMO -> Icons.Filled.Campaign
    BrandIconType.SHIELD_WARN -> Icons.Filled.Warning
    BrandIconType.PERSON -> Icons.Filled.Shield
}

@Composable
fun SenderAvatar(
    dltInfo: DltInfo,
    size: Dp = 48.dp,
    showCornerBadge: Boolean = false,
    isPinned: Boolean = false,
    hasWarning: Boolean = false
) {
    val c = DakiaTheme.colors
    val sColors = suffixColors(dltInfo.suffix)
    val entity = dltInfo.knownEntity

    val bgColor = when {
        hasWarning -> c.errorContainer
        entity != null -> if (dltInfo.suffix == DltSuffix.NONE) Color(entity.brandColorHex) else sColors.bg
        dltInfo.suffix != DltSuffix.NONE -> sColors.bg
        isPinned -> c.primaryContainer
        else -> c.surfaceContainerHighest
    }
    val fgColor = when {
        hasWarning -> c.onErrorContainer
        entity != null -> if (dltInfo.suffix == DltSuffix.NONE) Color.White else sColors.fg
        dltInfo.suffix != DltSuffix.NONE -> sColors.fg
        isPinned -> c.onPrimaryContainer
        else -> c.onSurface
    }

    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bgColor),
            contentAlignment = Alignment.Center
        ) {
            when {
                hasWarning -> {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "Scam warning",
                        tint = fgColor,
                        modifier = Modifier.size(size * 0.48f)
                    )
                }
                entity != null -> {
                    Icon(
                        imageVector = iconForBrand(entity.iconType),
                        contentDescription = entity.displayName,
                        tint = fgColor,
                        modifier = Modifier.size(size * 0.48f)
                    )
                }
                dltInfo.isDltHeader -> {
                    val initials = dltInfo.entityCode.take(2)
                    Text(
                        text = initials,
                        color = fgColor,
                        fontWeight = FontWeight.Bold,
                        fontSize = (size.value * 0.34f).sp
                    )
                }
                else -> {
                    val parts = dltInfo.displayName.trim().split(" ").filter { it.isNotBlank() }
                    val initials = when {
                        parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
                        parts.size == 1 && parts[0].any { it.isLetter() } -> parts[0].filter { it.isLetter() }.take(2).uppercase()
                        else -> "#"
                    }
                    Text(
                        text = initials,
                        color = fgColor,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = (size.value * 0.34f).sp
                    )
                }
            }
        }

        if (showCornerBadge && !hasWarning) {
            if (dltInfo.suffix != DltSuffix.NONE) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .offset(x = 3.dp, y = 2.dp)
                        .clip(CircleShape)
                        .background(sColors.accent)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = dltInfo.suffix.badgeText,
                        style = MonoSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                        color = when (dltInfo.suffix) {
                            DltSuffix.T -> c.onTransactional
                            DltSuffix.S -> c.onService
                            DltSuffix.G -> c.onGovt
                            DltSuffix.P -> c.onPromo
                            DltSuffix.NONE -> c.onPrimary
                        }
                    )
                }
            } else if (isPinned) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(c.surface)
                        .padding(2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = c.primary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun DltSuffixBadge(suffix: DltSuffix, modifier: Modifier = Modifier) {
    if (suffix == DltSuffix.NONE) return
    val sc = suffixColors(suffix)
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(sc.bg)
            .padding(horizontal = 8.dp, vertical = 2.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = suffix.badgeText,
            style = MonoSmall,
            color = sc.fg
        )
    }
}

@Composable
fun OfflineShieldPill(text: String = "OFFLINE") {
    val c = DakiaTheme.colors
    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(c.surfaceContainerHigh)
            .border(1.dp, c.outlineVariant, CircleShape)
            .padding(horizontal = 8.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Shield,
            contentDescription = null,
            tint = c.secondary,
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = text,
            style = MonoSmall.copy(fontSize = 10.sp),
            color = c.secondary
        )
    }
}

@Composable
fun OtpCopyChip(
    code: String,
    suffix: DltSuffix = DltSuffix.T,
    filledPrimary: Boolean = false,
    labelPrefix: String = "Copy "
) {
    val context = LocalContext.current
    val c = DakiaTheme.colors
    val sc = suffixColors(if (suffix == DltSuffix.NONE) DltSuffix.T else suffix)
    var copied by remember { mutableStateOf(false) }

    LaunchedEffect(copied) {
        if (copied) {
            delay(1600)
            copied = false
        }
    }

    val targetBg = when {
        copied -> c.secondary
        filledPrimary -> c.primary
        else -> sc.bg
    }
    val targetFg = when {
        copied -> c.onSecondary
        filledPrimary -> c.onPrimary
        else -> sc.fg
    }
    val bg by animateColorAsState(targetBg, label = "otpChipBg")
    val fg by animateColorAsState(targetFg, label = "otpChipFg")

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable {
                copySensitiveText(context, "OTP", code)
                copied = true
            }
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
            contentDescription = null,
            tint = fg,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = if (copied) "Copied $code" else "$labelPrefix$code",
            style = if (filledPrimary) MaterialTheme.typography.labelLarge else MonoSmall,
            color = fg
        )
    }
}

fun copySensitiveText(context: Context, label: String, text: String) {
    val cb = context.getSystemService(ClipboardManager::class.java) ?: return
    val clip = ClipData.newPlainText(label, text)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && label == "OTP") {
        clip.description.extras = PersistableBundle().apply {
            putBoolean("android.content.extra.IS_SENSITIVE", true)
        }
    }
    cb.setPrimaryClip(clip)
}

/**
 * Multi-touch pinch-to-zoom modifier that ONLY reacts when 2+ pointers are down,
 * so single-finger vertical scrolling remains untouched and smooth.
 */
fun Modifier.pinchToZoomScale(
    currentScale: Float,
    minScale: Float = 0.8f,
    maxScale: Float = 1.8f,
    onScaleChange: (Float) -> Unit
): Modifier = this.pointerInput(currentScale) {
    var scale = currentScale
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false)
        do {
            val event = awaitPointerEvent()
            if (event.changes.count { it.pressed } >= 2) {
                val zoom = event.calculateZoom()
                if (zoom != 1f) {
                    scale = (scale * zoom).coerceIn(minScale, maxScale)
                    onScaleChange(scale)
                    event.changes.forEach { it.consume() }
                }
            }
        } while (event.changes.any { it.pressed })
    }
}

private val timeFmt = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("h:mm a", Locale.ENGLISH)
}
private val clockFmt = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("hh:mm a", Locale.ENGLISH)
}
private val dayFmt = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("EEE", Locale.ENGLISH)
}
private val dateFmt = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue() = SimpleDateFormat("dd MMM", Locale.ENGLISH)
}

fun formatRelativeTime(millis: Long): String {
    if (millis <= 0L) return ""
    val nowMillis = System.currentTimeMillis()
    val diff = nowMillis - millis
    val nowDay = Calendar.getInstance()
    val targetDay = Calendar.getInstance().apply { timeInMillis = millis }
    return when {
        nowDay.get(Calendar.YEAR) == targetDay.get(Calendar.YEAR) &&
            nowDay.get(Calendar.DAY_OF_YEAR) == targetDay.get(Calendar.DAY_OF_YEAR) ->
            timeFmt.get()?.format(Date(millis)).orEmpty()
        nowDay.get(Calendar.YEAR) == targetDay.get(Calendar.YEAR) &&
            nowDay.get(Calendar.DAY_OF_YEAR) - targetDay.get(Calendar.DAY_OF_YEAR) == 1 -> "Yesterday"
        diff in 0L until (6L * 86_400_000L) ->
            dayFmt.get()?.format(Date(millis)).orEmpty()
        else -> dateFmt.get()?.format(Date(millis)).orEmpty()
    }
}

fun formatClockTime(millis: Long): String =
    clockFmt.get()?.format(Date(millis)).orEmpty()
