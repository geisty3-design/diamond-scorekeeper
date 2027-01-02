package com.chadgeist.diamondscorekeeper.ui.components

import android.graphics.Paint as NativePaint
import android.graphics.Typeface as NativeTypeface
import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.chadgeist.diamondscorekeeper.domain.SavantZoneCell
import com.chadgeist.diamondscorekeeper.domain.SavantZoneHeatmap
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.Gold500
import com.chadgeist.diamondscorekeeper.ui.theme.Turf700
import com.chadgeist.diamondscorekeeper.ui.theme.Turf800
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import com.chadgeist.diamondscorekeeper.ui.theme.parseHexColor
import com.chadgeist.diamondscorekeeper.util.PlayerPhotoManager
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun rememberHapticTap(): () -> Unit {
    val view = LocalView.current
    return { view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK) }
}

@Composable
fun BentoCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    cornerRadius: Dp = 20.dp,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.72f),
                shape = RoundedCornerShape(cornerRadius),
            ),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
    }
}

@Composable
fun ExpressiveHeroCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 22.dp,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    @Suppress("UNUSED_PARAMETER") useMacroBaseballPhoto: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val slateBrush = Brush.linearGradient(
        colors = listOf(
            Color(0xFF0F172A),
            Color(0xFF1E293B),
        ),
    )
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = Color.White.copy(alpha = 0.12f),
                shape = RoundedCornerShape(cornerRadius),
            ),
        shape = RoundedCornerShape(cornerRadius),
        color = Color(0xFF0F172A),
        shadowElevation = 2.dp,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(slateBrush),
        ) {
            Column(
                modifier = Modifier.padding(contentPadding),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
        }
    }
}

/**
 * Photographic Player Headshot Portrait (MLB/MiLB official CDN headshot or custom Pixel photo)
 * over a studio team-colored rim-lit backdrop with an ESPN/EA-style athlete silhouette fallback.
 */
@Composable
fun PlayerPortraitAvatar(
    playerId: String,
    number: String,
    teamColorHex: String = "#1E293B",
    photoUri: String = "",
    modifier: Modifier = Modifier,
    size: Dp = 54.dp,
    cornerRadius: Dp = 14.dp,
    showNumberPill: Boolean = true,
) {
    val context = LocalContext.current
    val normalizedHex = if (teamColorHex.equals("#183829", ignoreCase = true)) "#1E293B" else teamColorHex
    val base = parseHexColor(normalizedHex, Turf800)
    val lighter = lerp(base, Color.White, 0.22f)
    val darker = lerp(base, Color.Black, 0.48f)
    val model = remember(playerId, photoUri) {
        PlayerPhotoManager.resolveHeadshotModel(playerId, photoUri)
    }
    val shape = RoundedCornerShape(cornerRadius)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.radialGradient(listOf(lighter, base, darker)))
            .border(1.2.dp, Color.White.copy(alpha = 0.24f), shape),
        contentAlignment = Alignment.BottomCenter,
    ) {
        // Studio Athlete Cap & Shoulders Vector Silhouette Backdrop
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = this.size.width
            val h = this.size.height
            val silCol = Color.White.copy(alpha = 0.20f)
            // Shoulders arc
            val shoulders = Path().apply {
                moveTo(w * 0.10f, h)
                quadraticTo(w * 0.16f, h * 0.66f, w * 0.50f, h * 0.66f)
                quadraticTo(w * 0.84f, h * 0.66f, w * 0.90f, h)
                close()
            }
            drawPath(shoulders, color = silCol)
            // Head + Ballcap visor
            drawCircle(color = silCol, radius = w * 0.19f, center = Offset(w * 0.50f, h * 0.41f))
            val visor = Path().apply {
                moveTo(w * 0.31f, h * 0.35f)
                quadraticTo(w * 0.55f, h * 0.25f, w * 0.76f, h * 0.36f)
                lineTo(w * 0.66f, h * 0.40f)
                close()
            }
            drawPath(visor, color = Color.White.copy(alpha = 0.28f))
        }

        if (model != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(model)
                    .crossfade(true)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        if (showNumberPill && number.isNotBlank()) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(2.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Turf950.copy(alpha = 0.86f))
                    .border(0.8.dp, Gold400.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 4.5.dp, vertical = 1.dp),
            ) {
                Text(
                    text = "#${number.trim()}",
                    color = Gold400,
                    fontSize = (size.value * 0.18f).coerceIn(8.5f, 12f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Apple Sports / Statcast-style Radial Telemetry Ring Gauge replacing text-heavy stat paragraphs.
 */
@Composable
fun RadialStatGauge(
    valuePct: Int,
    label: String,
    centerText: String = "$valuePct%",
    accentColor: Color = Gold400,
    size: Dp = 74.dp,
) {
    val clamped = valuePct.coerceIn(0, 100)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize().padding(5.dp)) {
                val stroke = 6.5.dp.toPx()
                drawArc(
                    color = accentColor.copy(alpha = 0.18f),
                    startAngle = -90f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                    size = Size(this.size.width, this.size.height),
                )
                drawArc(
                    color = accentColor,
                    startAngle = -90f,
                    sweepAngle = 360f * (clamped / 100f),
                    useCenter = false,
                    style = Stroke(width = stroke, cap = StrokeCap.Round),
                    size = Size(this.size.width, this.size.height),
                )
            }
            Text(
                text = centerText,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.ExtraBold,
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

/**
 * Broadcast-grade beveled two-tone Team Crest Shield replacing tiny plain dots!
 */
@Composable
fun TeamCrestBadge(
    shortName: String,
    colorHex: String,
    modifier: Modifier = Modifier,
    size: Dp = 38.dp,
) {
    val normalizedHex = if (colorHex.equals("#183829", ignoreCase = true)) "#1E293B" else colorHex
    val base = parseHexColor(normalizedHex, Turf800)
    val lighter = lerp(base, Color.White, 0.16f)
    val darker = lerp(base, Color.Black, 0.28f)
    val code = shortName.trim().uppercase().take(4).ifBlank { "TM" }
    val shape = RoundedCornerShape(size * 0.32f)

    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(Brush.linearGradient(listOf(lighter, base, darker)))
            .border(1.dp, Color.White.copy(alpha = 0.22f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = code,
            color = Color.White,
            fontSize = when {
                code.length >= 4 -> (size.value * 0.26f).sp
                code.length == 3 -> (size.value * 0.30f).sp
                else -> (size.value * 0.34f).sp
            },
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = (-0.3).sp,
            maxLines = 1,
        )
    }
}

/**
 * Broadcast Player Jersey Number Avatar Shield for Matchups & Lineups.
 */
@Composable
fun JerseyAvatarBadge(
    number: String,
    teamColorHex: String = "#1E293B",
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
) {
    val normalizedHex = if (teamColorHex.equals("#183829", ignoreCase = true)) "#1E293B" else teamColorHex
    val base = parseHexColor(normalizedHex, Turf800)
    val darker = lerp(base, Color.Black, 0.28f)
    val numClean = number.trim().ifBlank { "0" }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(Brush.radialGradient(listOf(base, darker)))
            .border(1.2.dp, Color.White.copy(alpha = 0.35f), CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "#$numClean",
            color = Color.White,
            fontSize = (size.value * 0.32f).sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

/**
 * Apple Sports-style vertical flip animated score digit.
 */
@Composable
fun AnimatedScoreNumber(
    score: Int,
    style: TextStyle = MaterialTheme.typography.headlineMedium,
    color: Color = MaterialTheme.colorScheme.onSurface,
) {
    AnimatedContent(
        targetState = score,
        transitionSpec = {
            if (targetState >= initialState) {
                (slideInVertically { h -> h / 2 } + fadeIn()) togetherWith
                    (slideOutVertically { h -> -h / 2 } + fadeOut())
            } else {
                (slideInVertically { h -> -h / 2 } + fadeIn()) togetherWith
                    (slideOutVertically { h -> h / 2 } + fadeOut())
            }
        },
        label = "scoreFlip",
    ) { value ->
        Text(
            text = value.toString(),
            style = style,
            color = color,
            fontWeight = FontWeight.ExtraBold,
        )
    }
}

/**
 * Smooth thumb-zone Material 3 ModalBottomSheet replacing legacy center-screen AlertDialogs.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    trailingHeader: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (trailingHeader != null) {
                    trailingHeader()
                    Spacer(Modifier.width(4.dp))
                }
                IconButton(onClick = onDismiss, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }
            content()
        }
    }
}

/**
 * Native 1-Tap Material 3 Calendar Date Picker replacing raw YYYY-MM-DD text fields!
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DatePickerPillField(
    label: String,
    dateIso: String,
    onDateSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by remember { mutableStateOf(false) }
    val tap = rememberHapticTap()

    val parsedDate = remember(dateIso) {
        runCatching { LocalDate.parse(dateIso) }.getOrElse { LocalDate.now() }
    }
    val friendlyText = remember(parsedDate) {
        parsedDate.format(DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.US))
    }

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                tap()
                showPicker = true
            },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CalendarMonth,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = friendlyText,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }

    if (showPicker) {
        val initialMillis = remember(parsedDate) {
            parsedDate.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate()
                            onDateSelected(picked.toString())
                        }
                        showPicker = false
                    },
                ) {
                    Text("Select", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancel") }
            },
        ) {
            DatePicker(state = pickerState)
        }
    }
}

val PRO_TEAM_COLOR_SWATCHES = listOf(
    "#1D4ED8" to "Sports Royal",
    "#E81828" to "Crimson",
    "#0F172A" to "Carbon Navy",
    "#005A9C" to "Dodger Blue",
    "#27251F" to "Obsidian",
    "#0284C7" to "Sky Blue",
    "#EA580C" to "Blaze Orange",
    "#7C3AED" to "Fastpitch Violet",
    "#059669" to "Emerald",
    "#0D9488" to "Teal",
    "#991B1B" to "Cardinal",
    "#475569" to "Cool Slate",
)

/**
 * Visual Team Color Swatch Picker replacing raw #HEX developer text boxes!
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeamColorSwatchPicker(
    selectedHex: String,
    onSelectHex: (String) -> Unit,
) {
    val tap = rememberHapticTap()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Team Crest Color",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            PRO_TEAM_COLOR_SWATCHES.forEach { (hex, _) ->
                val isSelected = selectedHex.equals(hex, ignoreCase = true)
                val col = parseHexColor(hex)
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(col)
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) Gold400 else Color.White.copy(alpha = 0.25f),
                            shape = CircleShape,
                        )
                        .clickable {
                            tap()
                            onSelectHex(hex)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ExpressiveScreenHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
            ) {
                Text(
                    text = eyebrow.uppercase(),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.5.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text(
                text = title,
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun ModernTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = if (placeholder != null) ({ Text(placeholder) }) else null,
        singleLine = singleLine,
        minLines = minLines,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        shape = RoundedCornerShape(18.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = Color.Transparent,
        ),
        modifier = modifier,
    )
}

@Composable
fun <T> SegmentedPillRow(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tap = rememberHapticTap()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { (key, label) ->
                val isActive = key == selected
                val bg by animateColorAsState(
                    targetValue = if (isActive) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "segBg",
                )
                val fg by animateColorAsState(
                    targetValue = if (isActive) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                    label = "segFg",
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(CircleShape)
                        .background(bg)
                        .clickable {
                            tap()
                            onSelect(key)
                        }
                        .padding(horizontal = 8.dp, vertical = 9.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                        fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun ExpressivePrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val tap = rememberHapticTap()
    Button(
        onClick = {
            tap()
            onClick()
        },
        enabled = enabled,
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor,
        ),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp),
        modifier = modifier.height(46.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(7.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun SmallActionPill(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val tap = rememberHapticTap()
    Surface(
        modifier = modifier
            .clip(CircleShape)
            .clickable(enabled = enabled) {
                tap()
                onClick()
            },
        shape = CircleShape,
        color = if (enabled) containerColor else containerColor.copy(alpha = 0.45f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (enabled) contentColor else contentColor.copy(alpha = 0.45f),
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = if (enabled) contentColor else contentColor.copy(alpha = 0.45f),
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun TonalListTile(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    cornerRadius: Dp = 16.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clip(RoundedCornerShape(cornerRadius)).clickable(onClick = onClick)
                } else Modifier
            ),
        shape = RoundedCornerShape(cornerRadius),
        color = containerColor,
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
            content = content,
        )
    }
}

@Composable
fun StatusCapsule(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onSecondaryContainer,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = CircleShape,
        color = containerColor,
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.5.dp),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
        )
    }
}

private fun savantColorForHeat(heat: Float): Color {
    val h = heat.coerceIn(0f, 1f)
    val coldBlue = Color(0xFF1D4ED8)
    val coolSky = Color(0xFF38BDF8)
    val neutralSlate = Color(0xFF334155)
    val warmCoral = Color(0xFFF97316)
    val hotCrimson = Color(0xFFDC2626)
    return when {
        h < 0.25f -> lerp(coldBlue, coolSky, h / 0.25f)
        h < 0.50f -> lerp(coolSky, neutralSlate, (h - 0.25f) / 0.25f)
        h < 0.75f -> lerp(neutralSlate, warmCoral, (h - 0.50f) / 0.25f)
        else -> lerp(warmCoral, hotCrimson, (h - 0.75f) / 0.25f)
    }
}

/**
 * Baseball Savant–Style 9-Zone Core Strike Zone + 4 Outer Shadow/Chase L-Quadrants + Home-Plate Pentagon.
 */
@Composable
fun SavantZoneHeatmapCard(
    heatmap: SavantZoneHeatmap,
    modifier: Modifier = Modifier,
) {
    val valPaint = remember {
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            textAlign = NativePaint.Align.CENTER
            typeface = NativeTypeface.create(NativeTypeface.SANS_SERIF, NativeTypeface.BOLD)
            textSize = 27f
            color = android.graphics.Color.WHITE
            setShadowLayer(4f, 0f, 1f, android.graphics.Color.argb(190, 0, 0, 0))
        }
    }
    val idxPaint = remember {
        NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
            textAlign = NativePaint.Align.LEFT
            typeface = NativeTypeface.create(NativeTypeface.SANS_SERIF, NativeTypeface.BOLD)
            textSize = 17f
            color = android.graphics.Color.argb(190, 255, 255, 255)
        }
    }

    TonalListTile(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = heatmap.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold,
                )
                if (heatmap.subtitle.isNotBlank()) {
                    Text(
                        text = heatmap.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            StatusCapsule(
                text = heatmap.metricLabel,
                containerColor = Gold400,
                contentColor = Turf950,
            )
        }

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .width(214.dp)
                    .height(238.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(Color(0xFF0F172A))
                    .padding(10.dp),
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height * 0.86f
                    val outL = w * 0.06f
                    val outR = w * 0.94f
                    val outT = h * 0.04f
                    val outB = h * 0.96f
                    val midX = (outL + outR) / 2f
                    val midY = (outT + outB) / 2f

                    val inL = w * 0.22f
                    val inR = w * 0.78f
                    val inT = h * 0.20f
                    val inB = h * 0.80f

                    // 1. Draw 4 Outer L-Shaped Shadow/Chase Quadrants (11=TL, 12=TR, 13=BL, 14=BR)
                    val sMap = heatmap.shadowZones.associateBy { it.zone }
                    fun drawLQuad(zoneNum: Int, x0: Float, y0: Float, x1: Float, y1: Float, labelX: Float, labelY: Float) {
                        val cell = sMap[zoneNum] ?: SavantZoneCell(zoneNum, 0.35f, "—")
                        drawRect(
                            color = savantColorForHeat(cell.heat).copy(alpha = 0.72f),
                            topLeft = Offset(x0, y0),
                            size = Size(x1 - x0, y1 - y0),
                        )
                        drawRect(
                            color = Color.White.copy(alpha = 0.25f),
                            topLeft = Offset(x0, y0),
                            size = Size(x1 - x0, y1 - y0),
                            style = Stroke(width = 1.5f),
                        )
                        val oldSize = valPaint.textSize
                        valPaint.textSize = 21f
                        drawContext.canvas.nativeCanvas.drawText(cell.valueLabel, labelX, labelY, valPaint)
                        valPaint.textSize = oldSize
                    }

                    drawLQuad(11, outL, outT, midX, midY, (outL + inL) * 0.52f + 16f, (outT + inT) * 0.5f + 8f)
                    drawLQuad(12, midX, outT, outR, midY, (inR + outR) * 0.48f - 16f, (outT + inT) * 0.5f + 8f)
                    drawLQuad(13, outL, midY, midX, outB, (outL + inL) * 0.52f + 16f, (inB + outB) * 0.5f + 7f)
                    drawLQuad(14, midX, midY, outR, outB, (inR + outR) * 0.48f - 16f, (inB + outB) * 0.5f + 7f)

                    // 2. Draw 3x3 Core Strike Zone Cells (Zones 1..9) on top of outer quadrants
                    val cellW = (inR - inL) / 3f
                    val cellH = (inB - inT) / 3f
                    val cMap = heatmap.coreZones.associateBy { it.zone }

                    for (z in 1..9) {
                        val col = (z - 1) % 3
                        val row = (z - 1) / 3
                        val left = inL + col * cellW
                        val top = inT + row * cellH
                        val cell = cMap[z] ?: SavantZoneCell(z, 0.5f, "—")

                        drawRect(
                            color = savantColorForHeat(cell.heat),
                            topLeft = Offset(left, top),
                            size = Size(cellW, cellH),
                        )
                        drawRect(
                            color = Color.White.copy(alpha = 0.72f),
                            topLeft = Offset(left, top),
                            size = Size(cellW, cellH),
                            style = Stroke(width = 1.8f),
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            z.toString(),
                            left + 5f,
                            top + 15f,
                            idxPaint,
                        )
                        drawContext.canvas.nativeCanvas.drawText(
                            cell.valueLabel,
                            left + cellW * 0.5f,
                            top + cellH * 0.64f,
                            valPaint,
                        )
                    }

                    // Crisp white Strike Zone outer frame
                    drawRect(
                        color = Color.White,
                        topLeft = Offset(inL, inT),
                        size = Size(inR - inL, inB - inT),
                        style = Stroke(width = 3.2f),
                    )

                    // 3. Home-Plate Pentagon below strike zone (Catcher's perspective)
                    val plateTop = size.height * 0.88f
                    val plateMid = size.height * 0.93f
                    val plateTip = size.height * 0.99f
                    val pHalf = (inR - inL) * 0.34f
                    val platePath = Path().apply {
                        moveTo(midX - pHalf, plateTop)
                        lineTo(midX + pHalf, plateTop)
                        lineTo(midX + pHalf, plateMid)
                        lineTo(midX, plateTip)
                        lineTo(midX - pHalf, plateMid)
                        close()
                    }
                    drawPath(platePath, Color.White.copy(alpha = 0.92f))
                }
            }

            // Legend & Hot/Cold Callout Column
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = "SAVANT SCALE",
                    style = MaterialTheme.typography.labelSmall,
                    color = Gold400,
                    fontWeight = FontWeight.ExtraBold,
                )
                listOf(
                    1.0f to "🔥 Elite / Hot Zone",
                    0.75f to "🟠 Damage / Advantage",
                    0.50f to "⚪ League Neutral",
                    0.22f to "🔵 Cold / Pitcher Win",
                    0.0f to "❄️ Ice / Whiff Zone",
                ).forEach { (hv, lbl) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(savantColorForHeat(hv)),
                        )
                        Text(
                            text = lbl,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                val realCells = heatmap.coreZones.filter { it.valueLabel != "—" }
                val hottest = realCells.maxByOrNull { it.heat }
                val coldest = realCells.minByOrNull { it.heat }
                if (hottest != null && coldest != null) {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Best: Z${hottest.zone} (${hottest.valueLabel})\nAttack: Z${coldest.zone} (${coldest.valueLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
