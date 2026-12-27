package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min

/**
 * Resolves real MLB/MiLB studio headshots automatically from MLB's CDN and persists custom
 * youth/travel player camera or gallery portraits offline on the Pixel 10 Pro XL.
 */
object PlayerPhotoManager {

    private val SEED_MLB_PERSON_IDS = mapOf(
        // Philadelphia Phillies starter seed IDs
        "phi_12" to 656941, // Kyle Schwarber
        "phi_7" to 607208,  // Trea Turner
        "phi_3" to 547180,  // Bryce Harper
        "phi_28" to 664761, // Alec Bohm
        "phi_5" to 681082,  // Bryson Stott
        "phi_10" to 592663, // J.T. Realmuto
        "phi_8" to 592206,  // Nick Castellanos
        "phi_16" to 669016, // Brandon Marsh
        "phi_18" to 679032, // Johan Rojas
        "phi_45" to 554430, // Zack Wheeler
        "phi_27" to 605400, // Aaron Nola
        "phi_61" to 650911, // Cristopher Sanchez
        "phi_55" to 624133, // Ranger Suarez
        "phi_59" to 661395, // Jhoan Duran
        "phi_25" to 621381, // Matt Strahm
        // Pittsburgh Pirates starter seed IDs
        "pit_15" to 665833, // Oneil Cruz
        "pit_10" to 668804, // Bryan Reynolds
        "pit_22" to 457705, // Andrew McCutchen
        "pit_32" to 663698, // Joey Bart
        "pit_13" to 663647, // Ke'Bryan Hayes
        "pit_39" to 693304, // Nick Gonzales
        "pit_48" to 687462, // Spencer Horwitz
        "pit_7" to 643396,  // Isiah Kiner-Falefa
        "pit_29" to 669261, // Jack Suwinski
        "pit_30" to 694973, // Paul Skenes
        "pit_23" to 656605, // Mitch Keller
        "pit_37" to 683003, // Jared Jones
        "pit_51" to 670280, // David Bednar
        // Lehigh Valley IronPigs starter seed IDs
        "lhv_2" to 702222,  // Justin Crawford
        "lhv_9" to 805799,  // Aidan Miller
        "lhv_11" to 596117, // Garrett Stubbs
        "lhv_35" to 691725, // Andrew Painter
        "lhv_47" to 690953, // Mick Abel
    )

    fun resolveHeadshotModel(playerId: String, customPhotoUri: String = ""): Any? {
        if (customPhotoUri.isNotBlank()) {
            return when {
                customPhotoUri.startsWith("/") -> File(customPhotoUri).takeIf { it.exists() }
                customPhotoUri.startsWith("http") -> customPhotoUri
                else -> Uri.parse(customPhotoUri)
            }
        }
        val mlbPersonId = when {
            playerId.startsWith("mlb_pl_") -> playerId.removePrefix("mlb_pl_").toIntOrNull()
            else -> SEED_MLB_PERSON_IDS[playerId]
        }
        return if (mlbPersonId != null && mlbPersonId > 0) {
            "https://img.mlbstatic.com/mlb-photos/image/upload/d_people:generic:headshot:67:current.png/w_240,q_auto:best/v1/people/$mlbPersonId/headshot/67/current"
        } else {
            null
        }
    }

    fun persistGalleryPhoto(context: Context, playerId: String, uri: Uri): String? = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        saveSquarePortrait(context, playerId, raw)
    }.getOrNull()

    fun persistCameraBitmap(context: Context, playerId: String, bitmap: Bitmap): String? = runCatching {
        saveSquarePortrait(context, playerId, bitmap)
    }.getOrNull()

    private fun saveSquarePortrait(context: Context, playerId: String, src: Bitmap): String {
        val edge = min(src.width, src.height).coerceAtLeast(1)
        val xOff = (src.width - edge) / 2
        val yOff = ((src.height - edge) / 4).coerceAtLeast(0) // Favor upper-third head/shoulders framing
        val cropped = Bitmap.createBitmap(src, xOff, yOff.coerceAtMost(src.height - edge), edge, edge)
        val scaled = Bitmap.createScaledBitmap(cropped, 420, 420, true)

        val dir = File(context.filesDir, "player_photos").apply { mkdirs() }
        val safeId = playerId.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "pl" }
        val outFile = File(dir, "portrait_${safeId}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        return outFile.absolutePath
    }

    /**
     * v21.0.0 Wave 4: Persists a real gallery photo locally into `filesDir/scrapbook_photos`
     * (preserving landscape/portrait aspect ratio up to 1280px) so Game & Ballpark Passport
     * scrapbook attachments work 100% offline forever without cloud accounts or URI expiry!
     */
    fun persistScrapbookPhoto(context: Context, ownerKey: String, uri: Uri): String? = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            ?: return null
        val maxDim = 1280f
        val longest = kotlin.math.max(raw.width, raw.height).coerceAtLeast(1)
        val scale = if (longest > maxDim) maxDim / longest.toFloat() else 1f
        val targetW = (raw.width * scale).toInt().coerceAtLeast(1)
        val targetH = (raw.height * scale).toInt().coerceAtLeast(1)
        val scaled = if (scale < 1f) Bitmap.createScaledBitmap(raw, targetW, targetH, true) else raw

        val dir = File(context.filesDir, "scrapbook_photos").apply { mkdirs() }
        val safeKey = ownerKey.filter { it.isLetterOrDigit() || it == '_' }.take(24).ifBlank { "game" }
        val outFile = File(dir, "scrap_${safeKey}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(outFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 88, out)
        }
        outFile.absolutePath
    }.getOrNull()
}
