package `in`.dakia.sms.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import `in`.dakia.sms.model.AccentPreset

@Immutable
data class DakiaColors(
    val primary: Color = Color(0xFFADC6FF),
    val onPrimary: Color = Color(0xFF002E6A),
    val primaryContainer: Color = Color(0xFF4D8EFF),
    val onPrimaryContainer: Color = Color(0xFF001C46),

    val secondary: Color = Color(0xFF4EDEA3),
    val onSecondary: Color = Color(0xFF003824),
    val secondaryContainer: Color = Color(0xFF005236),
    val onSecondaryContainer: Color = Color(0xFF6FFBBE),

    val error: Color = Color(0xFFFFB4AB),
    val onError: Color = Color(0xFF690005),
    val errorContainer: Color = Color(0xFF93000A),
    val onErrorContainer: Color = Color(0xFFFFDAD6),

    val background: Color = Color(0xFF000000),
    val surface: Color = Color(0xFF000000),
    val surfaceContainerLowest: Color = Color(0xFF080A0D),
    val surfaceContainerLow: Color = Color(0xFF0D0F12),
    val surfaceContainer: Color = Color(0xFF14171C),
    val surfaceContainerHigh: Color = Color(0xFF1C2026),
    val surfaceContainerHighest: Color = Color(0xFF262B33),
    val onSurface: Color = Color(0xFFE8EAED),
    val onSurfaceVariant: Color = Color(0xFFB8C0CC),
    val outline: Color = Color(0xFF8C94A4),
    val outlineVariant: Color = Color(0xFF262B33),

    // TRAI DLT semantic roles from Stitch DESIGN.md
    val transactional: Color = Color(0xFF4EDEA3),
    val onTransactional: Color = Color(0xFF003824),
    val transactionalContainer: Color = Color(0xFF005236),
    val onTransactionalContainer: Color = Color(0xFF6FFBBE),

    val service: Color = Color(0xFFFFB95F),
    val onService: Color = Color(0xFF472A00),
    val serviceContainer: Color = Color(0xFF653E00),
    val onServiceContainer: Color = Color(0xFFFFDDB8),

    val govt: Color = Color(0xFF7BD0FF),
    val onGovt: Color = Color(0xFF00354A),
    val govtContainer: Color = Color(0xFF004C69),
    val onGovtContainer: Color = Color(0xFFC4E7FF),

    val promo: Color = Color(0xFFDDB7FF),
    val onPromo: Color = Color(0xFF490080),
    val promoContainer: Color = Color(0xFF6900B3),
    val onPromoContainer: Color = Color(0xFFF0DBFF)
)

val LocalDakiaColors = staticCompositionLocalOf { DakiaColors() }

object DakiaTheme {
    val colors: DakiaColors
        @Composable get() = LocalDakiaColors.current
}

val DakiaTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.25).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.1).sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 23.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.1.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.25.sp
    )
)

val MonoLarge = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Bold,
    fontSize = 20.sp,
    lineHeight = 26.sp,
    letterSpacing = 1.5.sp,
    fontFeatureSettings = "tnum"
)

val MonoSmall = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.SemiBold,
    fontSize = 12.sp,
    lineHeight = 14.sp,
    letterSpacing = 0.4.sp,
    fontFeatureSettings = "tnum"
)

@Composable
fun DakiaAppTheme(
    amoledPureBlack: Boolean = true,
    accentPreset: AccentPreset = AccentPreset.COBALT,
    content: @Composable () -> Unit
) {
    val accentPrimary = Color(accentPreset.primaryHex)
    val accentOnPrimary = Color(accentPreset.onPrimaryHex)
    val accentContainer = Color(accentPreset.containerHex)
    val accentOnContainer = Color(accentPreset.onContainerHex)

    val palette = if (amoledPureBlack) {
        DakiaColors(
            primary = accentPrimary,
            onPrimary = accentOnPrimary,
            primaryContainer = accentContainer,
            onPrimaryContainer = accentOnContainer
        )
    } else {
        DakiaColors(
            primary = accentPrimary,
            onPrimary = accentOnPrimary,
            primaryContainer = accentContainer,
            onPrimaryContainer = accentOnContainer,
            background = Color(0xFF0D0F12),
            surface = Color(0xFF0D0F12),
            surfaceContainerLowest = Color(0xFF101318),
            surfaceContainerLow = Color(0xFF14171C),
            surfaceContainer = Color(0xFF1A1E24),
            surfaceContainerHigh = Color(0xFF22272F),
            surfaceContainerHighest = Color(0xFF2B313B)
        )
    }

    val m3Scheme = darkColorScheme(
        primary = palette.primary,
        onPrimary = palette.onPrimary,
        primaryContainer = palette.primaryContainer,
        onPrimaryContainer = palette.onPrimaryContainer,
        secondary = palette.secondary,
        onSecondary = palette.onSecondary,
        secondaryContainer = palette.secondaryContainer,
        onSecondaryContainer = palette.onSecondaryContainer,
        error = palette.error,
        onError = palette.onError,
        errorContainer = palette.errorContainer,
        onErrorContainer = palette.onErrorContainer,
        background = palette.background,
        onBackground = palette.onSurface,
        surface = palette.surface,
        onSurface = palette.onSurface,
        surfaceVariant = palette.surfaceContainerHighest,
        onSurfaceVariant = palette.onSurfaceVariant,
        outline = palette.outline,
        outlineVariant = palette.outlineVariant
    )

    CompositionLocalProvider(LocalDakiaColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = DakiaTypography,
            content = content
        )
    }
}
