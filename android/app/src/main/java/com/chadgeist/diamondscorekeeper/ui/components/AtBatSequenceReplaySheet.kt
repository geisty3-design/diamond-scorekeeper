package com.chadgeist.diamondscorekeeper.ui.components

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.AtBatPitchStep
import com.chadgeist.diamondscorekeeper.domain.CompletedAtBatSequence
import com.chadgeist.diamondscorekeeper.ui.theme.BallEmerald
import com.chadgeist.diamondscorekeeper.ui.theme.Gold400
import com.chadgeist.diamondscorekeeper.ui.theme.OutCrimson
import com.chadgeist.diamondscorekeeper.ui.theme.ProSapphire
import com.chadgeist.diamondscorekeeper.ui.theme.StrikeAmber
import com.chadgeist.diamondscorekeeper.ui.theme.Turf100
import com.chadgeist.diamondscorekeeper.ui.theme.Turf900
import com.chadgeist.diamondscorekeeper.ui.theme.Turf950
import java.io.File
import java.io.FileOutputStream

/**
 * v17.0.0: Numbered Pitch-by-Pitch At-Bat Sequence Replay Sheet (`① -> ② -> ③ -> ④`)
 * + Native Broadcast `.PNG` Share Card Exporter.
 */
@Composable
fun AtBatSequenceReplaySheet(
    sequence: CompletedAtBatSequence,
    onToast: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    ProBottomSheet(
        title = "At-Bat Pitch Sequence (${sequence.steps.size} P)",
        subtitle = "${sequence.inningHalfLabel} • #${sequence.batterNumber} ${sequence.batterName} (${sequence.batterHand}) vs. ${sequence.pitcherName} (${sequence.pitcherHand}HP)",
        onDismiss = onDismiss,
    ) {
        // 1. Outcome Summary Banner
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = Turf950,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${sequence.awayShort} @ ${sequence.homeShort}  •  ${sequence.inningHalfLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = Gold400,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        text = sequence.resultSummary,
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                StatusCapsule(
                    text = sequence.resultNotation,
                    containerColor = Gold400,
                    contentColor = Turf950,
                )
            }
        }

        // 2. Numbered Strike-Zone & Chase Tunnel Canvas (1 -> 2 -> 3 -> 4)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(235.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Turf900),
            contentAlignment = Alignment.Center,
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val outerLeft = w * 0.17f
                val outerTop = h * 0.10f
                val outerW = w * 0.66f
                val outerH = h * 0.74f

                val zoneLeft = w * 0.28f
                val zoneTop = h * 0.20f
                val zoneW = w * 0.44f
                val zoneH = h * 0.54f

                // Outer Chase Boundary
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.18f),
                    topLeft = Offset(outerLeft, outerTop),
                    size = Size(outerW, outerH),
                    cornerRadius = CornerRadius(18f, 18f),
                    style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))),
                )

                // Rulebook 3x3 Strike Zone
                drawRect(
                    color = Color.White.copy(alpha = 0.08f),
                    topLeft = Offset(zoneLeft, zoneTop),
                    size = Size(zoneW, zoneH),
                )
                drawRect(
                    color = Color.White.copy(alpha = 0.85f),
                    topLeft = Offset(zoneLeft, zoneTop),
                    size = Size(zoneW, zoneH),
                    style = Stroke(width = 3.2f),
                )
                for (i in 1..2) {
                    val gx = zoneLeft + (zoneW / 3f) * i
                    val gy = zoneTop + (zoneH / 3f) * i
                    drawLine(Color.White.copy(alpha = 0.28f), Offset(gx, zoneTop), Offset(gx, zoneTop + zoneH), 1.5f)
                    drawLine(Color.White.copy(alpha = 0.28f), Offset(zoneLeft, gy), Offset(zoneLeft + zoneW, gy), 1.5f)
                }

                // Home Plate Pentagon at Bottom
                val plateY = h * 0.90f
                val platePath = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.42f, plateY - 8f)
                    lineTo(w * 0.58f, plateY - 8f)
                    lineTo(w * 0.58f, plateY)
                    lineTo(w * 0.50f, plateY + 9f)
                    lineTo(w * 0.42f, plateY)
                    close()
                }
                drawPath(platePath, color = Color.White.copy(alpha = 0.82f))

                val coords = sequence.steps.mapIndexed { idx, step ->
                    computePitchPlotOffset(
                        step = step,
                        idx = idx,
                        zoneLeft = zoneLeft,
                        zoneTop = zoneTop,
                        zoneW = zoneW,
                        zoneH = zoneH,
                        outerLeft = outerLeft,
                        outerTop = outerTop,
                        outerW = outerW,
                        outerH = outerH,
                    )
                }

                // Draw directional sequence tunnel line 1 -> 2 -> 3 -> 4
                for (i in 0 until coords.size - 1) {
                    drawLine(
                        color = Gold400.copy(alpha = 0.55f),
                        start = coords[i],
                        end = coords[i + 1],
                        strokeWidth = 3f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f, 7f)),
                    )
                }

                val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                    textAlign = Paint.Align.CENTER
                    textSize = 26f
                }

                sequence.steps.forEachIndexed { idx, step ->
                    val pt = coords[idx]
                    val fillCol = colorForStepOutcome(step.outcomeColorType)
                    drawCircle(color = Color.Black.copy(alpha = 0.45f), radius = 21f, center = Offset(pt.x, pt.y + 2f))
                    drawCircle(color = fillCol, radius = 19f, center = pt)
                    drawCircle(color = Color.White, radius = 19f, center = pt, style = Stroke(width = 2.4f))
                    numPaint.color = if (step.outcomeColorType in setOf("hit", "foul", "ball")) {
                        android.graphics.Color.rgb(7, 22, 16)
                    } else {
                        android.graphics.Color.WHITE
                    }
                    drawContext.canvas.nativeCanvas.drawText(
                        step.pitchNum.toString(),
                        pt.x,
                        pt.y + 9f,
                        numPaint,
                    )
                }
            }
        }

        // 3. Chronological Pitch-by-Pitch Story List
        sequence.steps.forEach { step ->
            val badgeCol = colorForStepOutcome(step.outcomeColorType)
            val fgCol = if (step.outcomeColorType in setOf("hit", "foul", "ball")) Turf950 else Color.White
            TonalListTile {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(badgeCol),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = step.pitchNum.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = fgCol,
                                fontWeight = FontWeight.Black,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = step.callLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val meta = buildList {
                                add("Count ${step.countBefore}")
                                if (step.pitchType.isNotBlank()) add(step.pitchType)
                                if (step.velocityMph > 0) add("${step.velocityMph} MPH")
                                if (step.pitchZone in 1..13) {
                                    add(if (step.pitchZone <= 9) "Zone ${step.pitchZone}" else "Chase ${step.pitchZone}")
                                }
                            }.joinToString(" • ")
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        ExpressivePrimaryButton(
            text = "Share At-Bat Sequence Card (.PNG)",
            icon = Icons.Rounded.Share,
            containerColor = Gold400,
            contentColor = Turf950,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                AtBatSequencePngExporter.shareSequenceCardPng(context, sequence)
                    .onFailure { onToast("Export error: ${it.message}") }
            },
        )
    }
}

private fun colorForStepOutcome(type: String): Color = when (type) {
    "ball" -> BallEmerald
    "foul" -> Gold400
    "hit" -> Gold400
    "out" -> OutCrimson
    else -> StrikeAmber
}

private fun computePitchPlotOffset(
    step: AtBatPitchStep,
    idx: Int,
    zoneLeft: Float,
    zoneTop: Float,
    zoneW: Float,
    zoneH: Float,
    outerLeft: Float,
    outerTop: Float,
    outerW: Float,
    outerH: Float,
): Offset {
    val jitterX = ((idx % 3) - 1) * 14f
    val jitterY = (((idx / 3) % 3) - 1) * 12f
    return when (step.pitchZone) {
        in 1..9 -> {
            val z = step.pitchZone - 1
            val col = z % 3
            val row = z / 3
            Offset(
                x = zoneLeft + zoneW * ((col + 0.5f) / 3f) + jitterX * 0.6f,
                y = zoneTop + zoneH * ((row + 0.5f) / 3f) + jitterY * 0.6f,
            )
        }
        10 -> Offset(outerLeft + outerW * 0.22f + jitterX * 0.5f, outerTop + outerH * 0.12f)
        11 -> Offset(outerLeft + outerW * 0.78f + jitterX * 0.5f, outerTop + outerH * 0.12f)
        12 -> Offset(outerLeft + outerW * 0.22f + jitterX * 0.5f, outerTop + outerH * 0.88f)
        13 -> Offset(outerLeft + outerW * 0.78f + jitterX * 0.5f, outerTop + outerH * 0.88f)
        else -> {
            // Uncharted zone: place balls outside the border and strikes/in-play inside the 3x3 box cleanly
            if (step.outcomeColorType == "ball") {
                val sideX = if (idx % 2 == 0) outerLeft + 22f else outerLeft + outerW - 22f
                val sideY = outerTop + outerH * (0.25f + (idx % 4) * 0.17f)
                Offset(sideX, sideY)
            } else {
                val slot = idx % 9
                val col = slot % 3
                val row = slot / 3
                Offset(
                    x = zoneLeft + zoneW * ((col + 0.5f) / 3f),
                    y = zoneTop + zoneH * ((row + 0.5f) / 3f),
                )
            }
        }
    }
}

object AtBatSequencePngExporter {

    fun shareSequenceCardPng(
        context: Context,
        seq: CompletedAtBatSequence,
    ): Result<File> = runCatching {
        val width = 920
        val height = (620 + seq.steps.size.coerceAtMost(10) * 46).coerceAtLeast(720)
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(bmp)

        c.drawColor(android.graphics.Color.rgb(7, 22, 16))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // Header Card
        paint.color = android.graphics.Color.rgb(17, 44, 32)
        c.drawRoundRect(RectF(28f, 24f, width - 28f, 146f), 24f, 24f, paint)

        val gold = android.graphics.Color.rgb(243, 190, 88)
        val emerald = android.graphics.Color.rgb(34, 197, 94)
        val crimson = android.graphics.Color.rgb(239, 68, 68)
        val amber = android.graphics.Color.rgb(245, 158, 11)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 28f
            color = android.graphics.Color.WHITE
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textSize = 18f
            color = gold
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            textSize = 18f
            color = android.graphics.Color.rgb(215, 242, 228)
        }

        c.drawText("DIAMOND SCOREKEEPER  •  ${seq.awayShort} @ ${seq.homeShort} (${seq.inningHalfLabel})", 50f, 62f, subPaint)
        c.drawText("#${seq.batterNumber} ${seq.batterName} vs. ${seq.pitcherName}", 50f, 98f, titlePaint)
        c.drawText("Result: ${seq.resultSummary}", 50f, 128f, bodyPaint)

        // Strike Zone Box on Left Half
        val zLeft = 90f
        val zTop = 205f
        val zW = 280f
        val zH = 330f
        val oLeft = 48f
        val oTop = 172f
        val oW = 364f
        val oH = 396f

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = android.graphics.Color.argb(70, 255, 255, 255)
        c.drawRoundRect(RectF(oLeft, oTop, oLeft + oW, oTop + oH), 18f, 18f, paint)

        paint.strokeWidth = 4f
        paint.color = android.graphics.Color.WHITE
        c.drawRect(RectF(zLeft, zTop, zLeft + zW, zTop + zH), paint)

        paint.strokeWidth = 1.5f
        paint.color = android.graphics.Color.argb(85, 255, 255, 255)
        for (i in 1..2) {
            c.drawLine(zLeft + (zW / 3f) * i, zTop, zLeft + (zW / 3f) * i, zTop + zH, paint)
            c.drawLine(zLeft, zTop + (zH / 3f) * i, zLeft + zW, zTop + (zH / 3f) * i, paint)
        }

        val pts = seq.steps.mapIndexed { idx, step ->
            computePitchPlotOffset(step, idx, zLeft, zTop, zW, zH, oLeft, oTop, oW, oH)
        }
        paint.strokeWidth = 3f
        paint.color = android.graphics.Color.argb(150, 243, 190, 88)
        for (i in 0 until pts.size - 1) {
            c.drawLine(pts[i].x, pts[i].y, pts[i + 1].x, pts[i + 1].y, paint)
        }

        val numPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
            textSize = 20f
        }
        seq.steps.forEachIndexed { idx, step ->
            val pt = pts[idx]
            paint.style = Paint.Style.FILL
            paint.color = when (step.outcomeColorType) {
                "ball" -> emerald
                "hit", "foul" -> gold
                "out" -> crimson
                else -> amber
            }
            c.drawCircle(pt.x, pt.y, 18f, paint)
            numPaint.color = if (step.outcomeColorType in setOf("ball", "hit", "foul")) {
                android.graphics.Color.rgb(7, 22, 16)
            } else {
                android.graphics.Color.WHITE
            }
            c.drawText(step.pitchNum.toString(), pt.x, pt.y + 7f, numPaint)
        }

        // Chronological List on Right Half
        var ry = 205f
        seq.steps.take(10).forEach { step ->
            val meta = buildList {
                add("(${step.countBefore})")
                add(step.callLabel)
                if (step.pitchType.isNotBlank()) add(step.pitchType)
                if (step.velocityMph > 0) add("${step.velocityMph} MPH")
            }.joinToString(" ")
            c.drawText("#${step.pitchNum}  $meta".take(42), 445f, ry, bodyPaint)
            ry += 44f
        }

        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "Diamond_AtBat_${seq.batterName.replace(Regex("[^A-Za-z0-9]"), "")}_${seq.playEvIndex}.png")
        FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        file
    }.onSuccess { file ->
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val share = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(share, "Share At-Bat Pitch Sequence (.PNG)"))
    }
}
