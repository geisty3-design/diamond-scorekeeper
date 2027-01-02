package com.chadgeist.diamondscorekeeper.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Clean Modern Pro-Sports Carbon-Slate & Electric Royal/Sky Palette (Zero Green/Gold Swamp)
val Turf950 = Color(0xFF0A0F1A)
val Turf900 = Color(0xFF0F172A)
val Turf800 = Color(0xFF1E293B)
val Turf700 = Color(0xFF334155)
val Turf500 = Color(0xFF2563EB)
val Turf100 = Color(0xFFE2E8F0)

val Gold700 = Color(0xFF1E40AF)
val Gold600 = Color(0xFF1D4ED8)
val Gold500 = Color(0xFF38BDF8)
val Gold400 = Color(0xFF38BDF8)
val Gold100 = Color(0xFFDBEAFE)

val ClayDirt = Color(0xFFC2855A)
val ClayDirtDark = Color(0xFF8C5B38)
val StrikeAmber = Color(0xFFF59E0B)
val BallEmerald = Color(0xFF10B981)
val OutCrimson = Color(0xFFEF4444)
val ProSapphire = Color(0xFF2563EB)

// Daytime Light Surface Hierarchy (Crisp White Cards on Cool Sports Slate Canvas)
val CanvasLight = Color(0xFFF5F7FA)
val ContainerLowestLight = Color(0xFFFFFFFF)
val ContainerLowLight = Color(0xFFFFFFFF)
val ContainerLight = Color(0xFFF1F5F9)
val ContainerHighLight = Color(0xFFE2E8F0)
val ContainerHighestLight = Color(0xFFCBD5E1)
val InkLight = Color(0xFF0F172A)
val InkMutedLight = Color(0xFF475569)
val OutlineLight = Color(0xFFE2E8F0)

// Night Carbon-Black OLED Surface Hierarchy (Pixel 10 Pro XL)
val SlateCanvasDark = Color(0xFF090D16)
val SlateCardDark = Color(0xFF111827)
val SlateContainerDark = Color(0xFF162032)
val SlateMutedDark = Color(0xFF1E293B)
val SlateHighestDark = Color(0xFF283548)
val InkDark = Color(0xFFF8FAFC)
val InkMutedDark = Color(0xFF94A3B8)
val OutlineDark = Color(0xFF1E293B)

private val LightColors = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF0F172A),
    secondary = Color(0xFF0F172A),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE2E8F0),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE0F2FE),
    onTertiaryContainer = Color(0xFF0C4A6E),
    background = CanvasLight,
    onBackground = InkLight,
    surface = ContainerLowestLight,
    onSurface = InkLight,
    surfaceVariant = ContainerHighLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = ContainerLowestLight,
    surfaceContainerLow = ContainerLowLight,
    surfaceContainer = ContainerLight,
    surfaceContainerHigh = ContainerHighLight,
    surfaceContainerHighest = ContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight.copy(alpha = 0.7f),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF0A0F1A),
    secondaryContainer = Color(0xFF1E293B),
    onSecondaryContainer = Color(0xFFE2E8F0),
    tertiary = Color(0xFF34D399),
    onTertiary = Color(0xFF06291D),
    tertiaryContainer = Color(0xFF064E3B),
    onTertiaryContainer = Color(0xFFD1FAE5),
    background = SlateCanvasDark,
    onBackground = InkDark,
    surface = SlateCanvasDark,
    onSurface = InkDark,
    surfaceVariant = SlateMutedDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color(0xFF05080F),
    surfaceContainerLow = SlateCardDark,
    surfaceContainer = SlateContainerDark,
    surfaceContainerHigh = SlateMutedDark,
    surfaceContainerHighest = SlateHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.75f),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

private val DiamondTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.8).sp,
    ),
    headlineLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.ExtraBold,
        fontSize = 27.sp,
        lineHeight = 33.sp,
        letterSpacing = (-0.6).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 23.sp,
        lineHeight = 29.sp,
        letterSpacing = (-0.5).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.25).sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 19.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 15.sp,
        letterSpacing = 0.35.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.5.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

private val DiamondShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

fun parseHexColor(hex: String, fallback: Color = Color(0xFF1E293B)): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
    }.getOrDefault(fallback)
}

private val NoonBleacherColors = lightColorScheme(
    primary = Color(0xFF0F172A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF090D16),
    secondary = Color(0xFF1D4ED8),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0F2FE),
    onSecondaryContainer = Color(0xFF090D16),
    tertiary = Color(0xFF1E3A8A),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFBFDBFE),
    onTertiaryContainer = Color(0xFF0B1739),
    background = Color.White,
    onBackground = Color.Black,
    surface = Color.White,
    onSurface = Color.Black,
    surfaceVariant = Color(0xFFE2E8F0),
    onSurfaceVariant = Color(0xFF0F172A),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = Color(0xFFF1F5F9),
    surfaceContainerHigh = Color(0xFFE2E8F0),
    surfaceContainerHighest = Color(0xFFCBD5E1),
    outline = Color(0xFF0F172A),
    outlineVariant = Color(0xFF334155),
    error = Color(0xFF991B1B),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF450A0A),
)

private val TripleHeaderBatterySaverColors = darkColorScheme(
    primary = Color(0xFF38BDF8),
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF0F172A),
    onPrimaryContainer = Color(0xFFE2E8F0),
    secondary = BallEmerald,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF06291D),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF0C1D3D),
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = Color.Black,
    onBackground = InkDark,
    surface = Color.Black,
    onSurface = InkDark,
    surfaceVariant = Color(0xFF0D131F),
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF080C14),
    surfaceContainer = Color(0xFF0E1522),
    surfaceContainerHigh = Color(0xFF151F30),
    surfaceContainerHighest = Color(0xFF1E293B),
    outline = Color(0xFF1E293B),
    outlineVariant = Color(0xFF141D2B),
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = Color(0xFF7F1D1D),
    onErrorContainer = Color(0xFFFEE2E2),
)

@Composable
fun DiamondScorekeeperTheme(
    themeMode: String = "system",
    dynamicColor: Boolean = false,
    batterySaverMode: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    if (batterySaverMode && themeMode != "bleacher") {
        MaterialTheme(
            colorScheme = TripleHeaderBatterySaverColors,
            typography = DiamondTypography,
            shapes = DiamondShapes,
            content = content,
        )
        return
    }
    if (themeMode == "bleacher") {
        MaterialTheme(
            colorScheme = NoonBleacherColors,
            typography = DiamondTypography,
            shapes = DiamondShapes,
            content = content,
        )
        return
    }
    val useDark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (useDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        useDark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(
        colorScheme = colorScheme,
        typography = DiamondTypography,
        shapes = DiamondShapes,
        content = content,
    )
}
