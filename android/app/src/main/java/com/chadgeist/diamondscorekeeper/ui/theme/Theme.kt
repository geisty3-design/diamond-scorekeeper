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

// Ballpark Turf & Stadium Expressive Tonal Palette (Paired with Geist Command Center)
val Turf950 = Color(0xFF071912)
val Turf900 = Color(0xFF0E291E)
val Turf800 = Color(0xFF163D2C)
val Turf700 = Color(0xFF1F563E)
val Turf500 = Color(0xFF2E855E)
val Turf100 = Color(0xFFD7F2E4)

val Gold700 = Color(0xFF8A6014)
val Gold600 = Color(0xFFB47E1B)
val Gold500 = Color(0xFFD99B26)
val Gold400 = Color(0xFFF3BE58)
val Gold100 = Color(0xFFFEF3D6)

val ClayDirt = Color(0xFFB87947)
val ClayDirtDark = Color(0xFF8D5830)
val StrikeAmber = Color(0xFFF59E0B)
val BallEmerald = Color(0xFF22C55E)
val OutCrimson = Color(0xFFEF4444)
val ProSapphire = Color(0xFF2563EB)

// Light Tonal Surface Hierarchy
val CanvasLight = Color(0xFFF3F6F4)
val ContainerLowestLight = Color(0xFFFFFFFF)
val ContainerLowLight = Color(0xFFFFFFFF)
val ContainerLight = Color(0xFFEAF0ED)
val ContainerHighLight = Color(0xFFE0E8E4)
val ContainerHighestLight = Color(0xFFD5E0DA)
val InkLight = Color(0xFF101C17)
val InkMutedLight = Color(0xFF475A51)
val OutlineLight = Color(0xFFC4D2CA)

// Dark OLED Tonal Surface Hierarchy (Pixel 10 Pro XL)
val SlateCanvasDark = Color(0xFF09100E)
val SlateCardDark = Color(0xFF111B18)
val SlateContainerDark = Color(0xFF172320)
val SlateMutedDark = Color(0xFF1E2D29)
val SlateHighestDark = Color(0xFF263934)
val InkDark = Color(0xFFECF4F0)
val InkMutedDark = Color(0xFF98AFA6)
val OutlineDark = Color(0xFF2B3F39)

private val LightColors = lightColorScheme(
    primary = Turf800,
    onPrimary = Color.White,
    primaryContainer = Turf100,
    onPrimaryContainer = Turf950,
    secondary = Gold600,
    onSecondary = Color.White,
    secondaryContainer = Gold100,
    onSecondaryContainer = Turf950,
    tertiary = Color(0xFF1D4ED8),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDBEAFE),
    onTertiaryContainer = Color(0xFF1E3A8A),
    background = CanvasLight,
    onBackground = InkLight,
    surface = CanvasLight,
    onSurface = InkLight,
    surfaceVariant = ContainerHighLight,
    onSurfaceVariant = InkMutedLight,
    surfaceContainerLowest = ContainerLowestLight,
    surfaceContainerLow = ContainerLowLight,
    surfaceContainer = ContainerLight,
    surfaceContainerHigh = ContainerHighLight,
    surfaceContainerHighest = ContainerHighestLight,
    outline = OutlineLight,
    outlineVariant = OutlineLight.copy(alpha = 0.55f),
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
)

private val DarkColors = darkColorScheme(
    primary = Gold400,
    onPrimary = Turf950,
    primaryContainer = Turf700,
    onPrimaryContainer = Turf100,
    secondary = Color(0xFF6EE7B7),
    onSecondary = Turf950,
    secondaryContainer = Color(0xFF1E372D),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF0F295C),
    tertiaryContainer = Color(0xFF1E3A8A),
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = SlateCanvasDark,
    onBackground = InkDark,
    surface = SlateCanvasDark,
    onSurface = InkDark,
    surfaceVariant = SlateMutedDark,
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color(0xFF060B0A),
    surfaceContainerLow = SlateCardDark,
    surfaceContainer = SlateContainerDark,
    surfaceContainerHigh = SlateMutedDark,
    surfaceContainerHighest = SlateHighestDark,
    outline = OutlineDark,
    outlineVariant = OutlineDark.copy(alpha = 0.6f),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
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
    extraSmall = RoundedCornerShape(12.dp),
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(22.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

fun parseHexColor(hex: String, fallback: Color = Turf800): Color {
    return runCatching {
        Color(android.graphics.Color.parseColor(if (hex.startsWith("#")) hex else "#$hex"))
    }.getOrDefault(fallback)
}

private val NoonBleacherColors = lightColorScheme(
    primary = Color(0xFF062819),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1FAE5),
    onPrimaryContainer = Color(0xFF02140B),
    secondary = Color(0xFF92400E),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFEF08A),
    onSecondaryContainer = Color(0xFF1C1002),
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
    primary = Gold400,
    onPrimary = Color.Black,
    primaryContainer = Color(0xFF0E261C),
    onPrimaryContainer = Turf100,
    secondary = BallEmerald,
    onSecondary = Color.Black,
    secondaryContainer = Color(0xFF0A1F16),
    onSecondaryContainer = Turf100,
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF0C1D3D),
    onTertiaryContainer = Color(0xFFDBEAFE),
    background = Color.Black,
    onBackground = InkDark,
    surface = Color.Black,
    onSurface = InkDark,
    surfaceVariant = Color(0xFF0A1210),
    onSurfaceVariant = InkMutedDark,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF050A08),
    surfaceContainer = Color(0xFF09110E),
    surfaceContainerHigh = Color(0xFF0F1A16),
    surfaceContainerHighest = Color(0xFF15241F),
    outline = Color(0xFF1F302B),
    outlineVariant = Color(0xFF14211D),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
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
