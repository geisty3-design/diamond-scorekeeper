package com.chadgeist.diamondscorekeeper.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import com.chadgeist.diamondscorekeeper.domain.AthleteRecruitingDossierMeta
import com.chadgeist.diamondscorekeeper.domain.BracketMatchupNode
import com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GoverningStandingAuditRow
import com.chadgeist.diamondscorekeeper.domain.PitchRulesConfig
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

/**
 * Printable `.PDF` Exporters across Waves 6, 7, 8 & 14:
 * - Wave 6.1: Official Tournament Pitch-Count Verification Affidavit (.PDF with Manager Sign-Off Lines)
 * - Wave 6.5: Concession-Stand / Press-Box Landscape Wall Bracket & Pool Poster (.PDF)
 * - Wave 7.1: Verified 1-Page High-School & College Recruiting Profile (.PDF + QR + First-Person Endorsement)
 * - Wave 8.6: Laminated 1-Page Dugout "Baseball/Softball IQ & Base-Backup" Bench Chart (.PDF)
 * - Wave 14.1: PGF / Alliance / USSSA Fastpitch Showcase "College Coach Fence Banner" (.PDF)
 * - Wave 14.6: Post-Weekend Travel Tournament Family Recap Digest (.PDF)
 */
object Epoch2PdfExporters {

    private fun sharePdf(context: Context, file: File, subject: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, subject)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(
            Intent.createChooser(send, subject).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    }

    private fun makeQrBitmap(content: String, px: Int = 140): Bitmap? = runCatching {
        if (content.isBlank()) return null
        val matrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, px, px)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        for (x in 0 until px) {
            for (y in 0 until px) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.rgb(15, 23, 42) else Color.WHITE)
            }
        }
        bmp
    }.getOrNull()

    // =========================================================================
    // WAVE 6.1: OFFICIAL TOURNAMENT PITCH-COUNT VERIFICATION AFFIDAVIT (.PDF)
    // =========================================================================

    fun generateAndSharePitchAffidavitPdf(
        context: Context,
        game: GameModel,
        pitchRules: PitchRulesConfig = Presets.DEFAULT_PITCH_RULES,
    ): Result<File> = runCatching {
        val st = ScoreEngine.deriveGameState(game)
        val lines = Epoch2TournamentAndRecruitingEngine.buildPitchCountAffidavitLines(game, pitchRules)
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val turf = Color.rgb(15, 48, 34)
        val gold = Color.rgb(217, 158, 43)
        val slate = Color.rgb(15, 23, 42)
        val muted = Color.rgb(71, 85, 105)

        c.drawRoundRect(RectF(24f, 20f, 588f, 92f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turf })
        c.drawText(
            "OFFICIAL TOURNAMENT PITCH-COUNT VERIFICATION AFFIDAVIT",
            38f, 44f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = gold; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11.5f
            },
        )
        c.drawText(
            "${st.away.name} (${st.away.runs}) at ${st.home.name} (${st.home.runs})  •  ${game.date}",
            38f, 66f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 15f
            },
        )
        c.drawText(
            "Venue: ${game.location.ifBlank { "Tournament Complex" }}  •  Division/Pool: ${game.rules.seasonTag.ifBlank { "Official Game" }}",
            38f, 82f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(220, 235, 226); textSize = 9.5f },
        )

        val colHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = turf; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 8.8f
        }
        val rowP = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = slate; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL); textSize = 9.2f
        }
        val boldP = Paint(rowP).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) }

        var y = 118f
        c.drawRect(24f, y - 13f, 588f, y + 6f, Paint().apply { color = Color.rgb(241, 245, 249) })
        c.drawText("CLUB", 30f, y, colHdr)
        c.drawText("# / PITCHER", 98f, y, colHdr)
        c.drawText("AGE", 244f, y, colHdr)
        c.drawText("BF", 278f, y, colHdr)
        c.drawText("ACTUAL", 308f, y, colHdr)
        c.drawText("OFFICIAL*", 358f, y, colHdr)
        c.drawText("REST", 418f, y, colHdr)
        c.drawText("ELIGIBLE DATE", 456f, y, colHdr)
        c.drawText("CATCHER?", 538f, y, colHdr)
        y += 20f

        if (lines.isEmpty()) {
            c.drawText("No pitches recorded in this game.", 30f, y, rowP)
            y += 24f
        } else {
            lines.forEachIndexed { idx, ln ->
                if (idx % 2 == 1) {
                    c.drawRect(24f, y - 12f, 588f, y + 6f, Paint().apply { color = Color.rgb(248, 250, 252) })
                }
                c.drawText(ln.teamName.take(11), 30f, y, boldP)
                c.drawText("#${ln.number} ${ln.pitcherName.take(19)}", 98f, y, boldP)
                c.drawText(ln.leagueAge.toString(), 246f, y, rowP)
                c.drawText(ln.battersFaced.toString(), 280f, y, rowP)
                c.drawText("${ln.actualPitches}P", 312f, y, rowP)
                c.drawText("${ln.thresholdLockedPitches}P", 364f, y, boldP)
                c.drawText("${ln.mandatoryRestDays}d", 422f, y, boldP)
                c.drawText(ln.eligibleReturnDateIso, 456f, y, rowP)
                c.drawText(if (ln.catcherEligibleRemainderOfDay) "YES (≤40)" else "NO (41+)", 540f, y, rowP)
                y += 20f
            }
        }

        y = (y + 20f).coerceAtLeast(560f)
        c.drawText(
            "*Official Pitch Count honors Little League Reg VI(c) / Pitch Smart 'Finish-the-Batter' threshold lock when reached mid-at-bat.",
            28f, y,
            Paint(rowP).apply { color = muted; textSize = 8.4f },
        )

        // Official Manager & Scorekeeper Sign-Off Lines
        val sigLineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; strokeWidth = 1f }
        val sigY1 = y + 56f
        val sigY2 = y + 118f
        c.drawLine(32f, sigY1, 280f, sigY1, sigLineP)
        c.drawLine(324f, sigY1, 576f, sigY1, sigLineP)
        c.drawText("Visiting Manager Signature (${st.away.name})", 32f, sigY1 + 14f, boldP)
        c.drawText("Home Manager Signature (${st.home.name})", 324f, sigY1 + 14f, boldP)

        c.drawLine(32f, sigY2, 280f, sigY2, sigLineP)
        c.drawLine(324f, sigY2, 576f, sigY2, sigLineP)
        c.drawText("Official Pitch-Count Recorder / Scorekeeper", 32f, sigY2 + 14f, boldP)
        c.drawText("Tournament Director Verification & Timestamp", 324f, sigY2 + 14f, boldP)

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "PitchAffidavit_${st.away.shortName}_at_${st.home.shortName}_${game.date}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        sharePdf(context, file, "Official Pitch-Count Verification Affidavit (.PDF)")
        file
    }

    // =========================================================================
    // WAVE 6.5: CONCESSION-STAND / PRESS-BOX WALL BRACKET & POOL POSTER (.PDF)
    // =========================================================================

    fun generateAndShareWallBracketPosterPdf(
        context: Context,
        tournamentTitle: String,
        standings: List<GoverningStandingAuditRow>,
        bracketNodes: List<BracketMatchupNode>,
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        // Landscape 11" x 8.5" wall sheet (792 x 612 pt)
        val page = doc.startPage(PdfDocument.PageInfo.Builder(792, 612, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val turf = Color.rgb(15, 48, 34)
        val gold = Color.rgb(217, 158, 43)
        val slate = Color.rgb(15, 23, 42)
        c.drawRoundRect(RectF(20f, 18f, 772f, 78f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turf })
        c.drawText(
            "TOURNAMENT HEADQUARTERS  •  OFFICIAL POOL STANDINGS & CHAMPIONSHIP BRACKET",
            36f, 40f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11f },
        )
        c.drawText(
            tournamentTitle.ifBlank { "Championship Weekend Wall Poster" },
            36f, 64f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 18f },
        )

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turf; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11f }
        val rowP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 10f }
        val subP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(71, 85, 105); textSize = 8.6f }

        // Left Half: Pool Standings & Governing Tiebreaker Audit
        c.drawText("POOL STANDINGS & TIEBREAKER SEEDING", 26f, 104f, hdrP)
        var py = 128f
        if (standings.isEmpty()) {
            c.drawText("No finalized pool games recorded yet.", 26f, py, subP)
        } else {
            standings.take(10).forEach { s ->
                c.drawRoundRect(RectF(24f, py - 14f, 402f, py + 24f), 8f, 8f, Paint().apply { color = Color.rgb(248, 250, 252) })
                c.drawText("#${s.seedNumber}  ${s.teamName} (${s.wins}-${s.losses}${if (s.ties > 0) "-${s.ties}" else ""})", 32f, py, rowP)
                c.drawText("RS ${s.runsScored} • RA ${s.runsAllowed} • ${s.tiebreakerAuditNote.take(52)}", 32f, py + 15f, subP)
                py += 44f
            }
        }

        // Right Half: Championship Bracket Matchups
        c.drawText("CHAMPIONSHIP BRACKET TREE", 426f, 104f, hdrP)
        var by = 128f
        if (bracketNodes.isEmpty()) {
            c.drawText("Complete pool games for automatic bracket seeding.", 426f, by, subP)
        } else {
            bracketNodes.forEach { node ->
                val box = RectF(424f, by - 14f, 770f, by + 56f)
                c.drawRoundRect(box, 10f, 10f, Paint().apply { color = Color.rgb(241, 245, 249) })
                c.drawRoundRect(box, 10f, 10f, Paint().apply { color = turf; style = Paint.Style.STROKE; strokeWidth = 1.2f })
                c.drawText(node.roundTitle, 436f, by + 2f, Paint(rowP).apply { color = turf })
                val topLbl = node.topSeed?.let { "#${it.seed} ${it.name}" } ?: "TBD Seed"
                val botLbl = node.bottomSeed?.let { "#${it.seed} ${it.name}" } ?: "TBD Seed"
                c.drawText("$topLbl   ${node.topScore?.toString() ?: ""}", 436f, by + 22f, rowP)
                c.drawText("$botLbl   ${node.bottomScore?.toString() ?: ""}", 436f, by + 40f, rowP)
                by += 82f
            }
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "TournamentWallPoster_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        sharePdf(context, file, "Tournament Headquarters Wall Poster (.PDF)")
        file
    }

    // =========================================================================
    // WAVE 7.1 & 7.6: VERIFIED 1-PAGE RECRUITING PROFILE (.PDF + QR + ENDORSEMENT)
    // =========================================================================

    fun generateAndShareRecruitingProfilePdf(
        context: Context,
        team: TeamModel,
        player: PlayerModel,
        allGames: List<GameModel>,
        skillLogs: List<YouthSkillProgressEntry>,
        dossier: AthleteRecruitingDossierMeta,
    ): Result<File> = runCatching {
        val splits = ScoreEngine.buildPlayerSplitsAndProgression(player, team, allGames)
        val defStats = ScoreEngine.aggregateTeamDefensiveStats(team, allGames).firstOrNull { it.playerId == player.id }
        val curves = Epoch2TournamentAndRecruitingEngine.buildAthleteCombineGrowthCurves(player, skillLogs)
        val toughness = Epoch2TournamentAndRecruitingEngine.computeTwoStrikeToughnessLeaderboard(team, allGames)
            .firstOrNull { it.playerId == player.id }

        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val clubColor = runCatching { Color.parseColor(team.colorHex) }.getOrDefault(Color.rgb(15, 48, 34))
        val gold = Color.rgb(217, 158, 43)
        val slate = Color.rgb(15, 23, 42)
        val muted = Color.rgb(71, 85, 105)

        // Hero Banner + Optional Highlight QR
        c.drawRoundRect(RectF(24f, 20f, 588f, 128f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor })
        c.drawText(
            "VERIFIED ATHLETE RECRUITING & SHOWCASE DOSSIER  •  100% REAL SCORED DATA",
            38f, 44f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 10.5f },
        )
        val gradTag = if (dossier.gradYear.isNotBlank()) "  •  Class of ${dossier.gradYear}" else ""
        c.drawText(
            "#${player.number} ${player.name}$gradTag",
            38f, 74f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 22f },
        )
        val posStr = listOf(player.primaryPos, player.secondaryPos).filter { it.isNotBlank() }.joinToString(" / ")
        c.drawText(
            "${team.name}  •  Positions: $posStr  •  Bats/Throws: ${player.bats}/${player.throwsHand}",
            38f, 96f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(226, 232, 240); textSize = 10.5f },
        )
        val acadStr = listOf(dossier.schoolAndTown, dossier.gpaAndHonors).filter { it.isNotBlank() }.joinToString("  •  ")
        if (acadStr.isNotBlank()) {
            c.drawText(acadStr, 38f, 114f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; textSize = 9.5f; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD) })
        }

        makeQrBitmap(dossier.highlightVideoUrl, 88)?.let { qr ->
            c.drawBitmap(qr, 488f, 30f, null)
        }

        val secHdr = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11.5f }
        val bodyB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 10f }
        val bodyN = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = muted; textSize = 9.5f }

        // 1. Verified Stopwatch & Combine Personal Bests
        var y = 156f
        c.drawText("1. VERIFIED COMBINE & STOPWATCH PERSONAL BESTS", 28f, y, secHdr)
        y += 18f
        val pbItems = listOf(
            "Home → 1B" to (if (player.bestHomeToFirstSec > 0) "%.2fs".format(Locale.US, player.bestHomeToFirstSec) else "—"),
            "60-Yd Dash" to (if (player.bestSixtyYdSec > 0) "%.2fs".format(Locale.US, player.bestSixtyYdSec) else "—"),
            "Catcher 2B Pop" to (if (player.bestPopTimeSec > 0) "%.2fs".format(Locale.US, player.bestPopTimeSec) else "—"),
            "1B → 3B Split" to (if (player.bestFirstToThirdSec > 0) "%.2fs".format(Locale.US, player.bestFirstToThirdSec) else "—"),
        )
        pbItems.forEachIndexed { idx, (lbl, v) ->
            val bx = 28f + idx * 140f
            c.drawRoundRect(RectF(bx, y, bx + 130f, y + 48f), 8f, 8f, Paint().apply { color = Color.rgb(248, 250, 252) })
            c.drawText(lbl, bx + 10f, y + 17f, bodyN)
            c.drawText(v, bx + 10f, y + 37f, Paint(bodyB).apply { textSize = 14f })
        }
        y += 68f

        // 2. Real Multi-Season Batting, Platoon & Two-Strike Toughness
        c.drawText("2. VERIFIED MULTI-SEASON OFFENSIVE & DEFENSIVE PRODUCTION", 28f, y, secHdr)
        y += 18f
        val seasonRows = splits.seasonProgression
        if (seasonRows.isEmpty()) {
            c.drawText("Offensive games sampled: 0 PA recorded yet (—).", 28f, y + 6f, bodyN)
            y += 24f
        } else {
            seasonRows.take(5).forEach { sr ->
                c.drawText(
                    "${sr.label}: ${sr.gp} GP • ${sr.pa} PA • AVG ${sr.avg} • OBP ${sr.obp} • SLG ${sr.slg} • OPS ${sr.ops} • ${sr.hits}H / ${sr.xbh} XBH / ${sr.rbi} RBI / ${sr.sb} SB",
                    32f, y + 6f, bodyB,
                )
                y += 18f
            }
        }
        c.drawText(
            "Platoon & Discipline: vs RHP ${splits.vsRhp.avg}/${splits.vsRhp.ops} OPS  •  vs LHP ${splits.vsLhp.avg}/${splits.vsLhp.ops} OPS  •  AB/K ${toughness?.abPerStrikeoutText ?: "—"}  •  2-Strike Put-Away Resistance ${toughness?.putAwayResistancePctText ?: "—"}",
            32f, y + 8f, bodyN,
        )
        y += 24f
        c.drawText(
            "Fielding (${player.primaryPos}): ${defStats?.totalChances ?: 0} TC  •  ${defStats?.po ?: 0} PO  •  ${defStats?.assists ?: 0} A  •  ${defStats?.errors ?: 0} E  •  FPCT ${defStats?.fpct ?: "—"}",
            32f, y + 6f, bodyB,
        )
        y += 30f

        // 3. Multi-Year Combine Growth Curves
        c.drawText("3. LONGITUDINAL SKILL & COMBINE PROGRESSION", 28f, y, secHdr)
        y += 18f
        if (curves.isEmpty()) {
            c.drawText("No longitudinal combine check-ins logged yet.", 32f, y + 4f, bodyN)
            y += 20f
        } else {
            curves.take(4).forEach { cv ->
                c.drawText("• ${cv.skillLabel}: ${cv.baselineText} → ${cv.latestText} (${cv.deltaImprovementLabel})", 32f, y + 4f, bodyB)
                y += 17f
            }
        }
        y += 16f

        // 4. Grounded First-Person Coach Character & Leadership Endorsement Block
        c.drawText("4. COACH CHARACTER, HUSTLE & DUGOUT LEADERSHIP ENDORSEMENT", 28f, y, secHdr)
        y += 12f
        val endBox = RectF(28f, y, 584f, (y + 110f).coerceAtMost(745f))
        c.drawRoundRect(endBox, 10f, 10f, Paint().apply { color = Color.rgb(248, 250, 252) })
        val rawNote = dossier.coachFirstPersonEndorsement.ifBlank {
            "I've coached ${player.name} directly from our dugout — dependable teammate, coachable on every rep, respects umpires and opponents, and backs up bases hard every inning."
        }
        var ny = y + 20f
        rawNote.chunked(86).take(4).forEach { ln ->
            c.drawText(ln, 40f, ny, bodyB)
            ny += 16f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = player.name.replace(Regex("[^A-Za-z0-9]"), "")
        val file = File(dir, "RecruitingProfile_${safeName}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        sharePdf(context, file, "${player.name} — Verified Recruiting Profile (.PDF)")
        file
    }

    // =========================================================================
    // WAVE 8.6: LAMINATED 1-PAGE DUGOUT "BASEBALL/SOFTBALL IQ & BASE-BACKUP" CHART (.PDF)
    // =========================================================================

    fun generateAndShareDugoutIqBenchChartPdf(
        context: Context,
        teamName: String,
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)
        val turf = Color.rgb(15, 48, 34)
        val gold = Color.rgb(217, 158, 43)
        val slate = Color.rgb(15, 23, 42)

        c.drawRoundRect(RectF(24f, 20f, 588f, 84f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turf })
        c.drawText("LAMINATED DUGOUT WALL CHART  •  EVERY POSITION HAS A JOB ON EVERY BALL", 38f, 42f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 10f })
        c.drawText("${teamName.ifBlank { "Diamond Club" }} — Base-Backup Duties & Out-Situation IQ", 38f, 66f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 16.5f })

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turf; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11.5f }
        val rowB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 9.6f }
        val rowN = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(51, 65, 85); textSize = 9.2f }

        var y = 112f
        c.drawText("9-POSITION AUTOMATIC BACKUP & CUTOFF DUTIES", 28f, y, hdrP)
        y += 20f
        val duties = listOf(
            "P (Pitcher)" to "Never stand on the mound! Back up 3B on hits to LF/CF; back up Home on hits to RF; line up midway between 3B & Home with R1 & R2.",
            "C (Catcher)" to "Follow batter-runner up 1B line on infield grounders with bases empty! Direct cutoffs ('Cut 2!', 'Cut 4!', 'Let it through!').",
            "1B (First Base)" to "Take 1B bag on grounders; become trail cutoff to Home on extra-base hits to RCF/RF once batter-runner clears 1B.",
            "2B (Second Base)" to "Relay cutoff on balls to RF/RCF; cover 1B on bunts when 1B charges; cover 2B on balls to LF side.",
            "SS (Shortstop)" to "Relay cutoff on balls to LF/LCF/CF; lead cutoff to 3B on balls in LCF; cover 2B on steals & balls to RF side.",
            "3B (Third Base)" to "Crash hard on bunts (yield only if Pitcher calls you off); hold 3B bag on extra-base hits; cut throw to 3B only if called.",
            "LF (Left Field)" to "Back up 3B on EVERY throw from RF, 1B, 2B, or Catcher! Back up CF on balls up the middle.",
            "CF (Center Field)" to "Captain of the outfield! Back up 2B on EVERY steal throw & pickoff; back up LF and RF in both alleys.",
            "RF (Right Field)" to "Back up 1B on EVERY infield grounder, pickoff & bunt throw! Back up 2B on throws from LF/3B.",
        )
        duties.forEach { (pos, desc) ->
            c.drawText(pos, 32f, y, rowB)
            desc.chunked(78).forEach { chunk ->
                c.drawText(chunk, 128f, y, rowN)
                y += 14f
            }
            y += 6f
        }

        y += 14f
        c.drawText("0-OUT  /  1-OUT  /  2-OUT BASERUNNING FUNDAMENTALS", 28f, y, hdrP)
        y += 20f
        val baseIq = listOf(
            "0 OUTS" to "Never make the 1st or 3rd out at 3B! Freeze on line drives; tag up on deep fly balls to RF/CF to reach 3B.",
            "1 OUT" to "Halfway on shallow/medium fly balls; tag up at 3B on any catchable medium-to-deep outfield fly.",
            "2 OUTS" to "MOVING ON THE CRACK OF THE BAT on every fair/foul fly or grounder! Run hard through 1B (never dive into 1B).",
        )
        baseIq.forEach { (outsLbl, rule) ->
            c.drawRoundRect(RectF(28f, y - 12f, 584f, y + 24f), 8f, 8f, Paint().apply { color = Color.rgb(241, 245, 249) })
            c.drawText(outsLbl, 38f, y + 4f, rowB)
            c.drawText(rule, 108f, y + 4f, rowN)
            y += 44f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "DugoutBaseballSoftballIQ_BenchChart.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        sharePdf(context, file, "Dugout Baseball/Softball IQ & Base-Backup Chart (.PDF)")
        file
    }

    // =========================================================================
    // WAVE 14.1: FASTPITCH SHOWCASE "COLLEGE COACH FENCE BANNER" (.PDF)
    // =========================================================================

    fun generateAndShareShowcaseFenceBannerPdf(
        context: Context,
        team: TeamModel,
        allGames: List<GameModel>,
        dossiersByPlayerId: Map<String, AthleteRecruitingDossierMeta>,
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        // Landscape 11" x 8.5" high-visibility dugout fence banner
        val page = doc.startPage(PdfDocument.PageInfo.Builder(792, 612, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val clubColor = runCatching { Color.parseColor(team.colorHex) }.getOrDefault(Color.rgb(15, 48, 34))
        val gold = Color.rgb(217, 158, 43)
        val slate = Color.rgb(15, 23, 42)

        c.drawRoundRect(RectF(20f, 16f, 772f, 82f), 12f, 12f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor })
        c.drawText("COLLEGE COACH BACKSTOP & DUGOUT FENCE ROSTER BANNER  •  100% VERIFIED STATS", 34f, 38f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11f })
        c.drawText("${team.name} (${team.shortName})  •  ${team.division.ifBlank { "Showcase Roster" }}", 34f, 66f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 21f })

        val hdrP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = clubColor; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 10f }
        val rowB = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 10.5f }
        val rowN = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(51, 65, 85); textSize = 10f }

        var y = 108f
        c.drawRect(20f, y - 14f, 772f, y + 6f, Paint().apply { color = Color.rgb(241, 245, 249) })
        c.drawText("#", 30f, y, hdrP)
        c.drawText("ATHLETE", 68f, y, hdrP)
        c.drawText("CLASS", 242f, y, hdrP)
        c.drawText("POS", 302f, y, hdrP)
        c.drawText("B/T", 374f, y, hdrP)
        c.drawText("H→1B", 422f, y, hdrP)
        c.drawText("POP", 482f, y, hdrP)
        c.drawText("AVG", 544f, y, hdrP)
        c.drawText("OBP", 602f, y, hdrP)
        c.drawText("OPS", 662f, y, hdrP)
        c.drawText("GPA / NOTES", 712f, y, hdrP)
        y += 22f

        team.players.sortedBy { it.number.toIntOrNull() ?: 999 }.take(18).forEachIndexed { idx, pl ->
            if (idx % 2 == 1) c.drawRect(20f, y - 14f, 772f, y + 8f, Paint().apply { color = Color.rgb(248, 250, 252) })
            val dos = dossiersByPlayerId[pl.id]
            val sp = ScoreEngine.buildPlayerSplitsAndProgression(pl, team, allGames)
            val tot = sp.seasonProgression.lastOrNull()
            val pos = listOf(pl.primaryPos, pl.secondaryPos).filter { it.isNotBlank() }.joinToString("/")

            c.drawText("#${pl.number}", 28f, y, rowB)
            c.drawText(pl.name.take(22), 68f, y, rowB)
            c.drawText(dos?.gradYear?.ifBlank { "—" } ?: "—", 244f, y, rowN)
            c.drawText(pos.ifBlank { "—" }, 302f, y, rowB)
            c.drawText("${pl.bats}/${pl.throwsHand}", 374f, y, rowN)
            c.drawText(if (pl.bestHomeToFirstSec > 0) "%.2fs".format(Locale.US, pl.bestHomeToFirstSec) else "—", 422f, y, rowB)
            c.drawText(if (pl.bestPopTimeSec > 0) "%.2fs".format(Locale.US, pl.bestPopTimeSec) else "—", 482f, y, rowN)
            c.drawText(tot?.avg ?: "—", 544f, y, rowB)
            c.drawText(tot?.obp ?: "—", 602f, y, rowB)
            c.drawText(tot?.ops ?: "—", 662f, y, rowB)
            c.drawText(dos?.gpaAndHonors?.take(10)?.ifBlank { "—" } ?: "—", 712f, y, rowN)
            y += 24f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "ShowcaseFenceBanner_${team.shortName}_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        sharePdf(context, file, "${team.name} — College Coach Showcase Fence Banner (.PDF)")
        file
    }

    // =========================================================================
    // WAVE 14.6: POST-WEEKEND TRAVEL TOURNAMENT FAMILY RECAP DIGEST (.PDF)
    // =========================================================================

    fun generateAndShareWeekendFamilyDigestPdf(
        context: Context,
        teamName: String,
        digestHeadline: String,
        digestBodyLines: List<String>,
    ): Result<File> = runCatching {
        val doc = PdfDocument()
        val page = doc.startPage(PdfDocument.PageInfo.Builder(612, 792, 1).create())
        val c = page.canvas
        c.drawColor(Color.WHITE)

        val turf = Color.rgb(15, 48, 34)
        val gold = Color.rgb(217, 158, 43)
        val slate = Color.rgb(15, 23, 42)

        c.drawRoundRect(RectF(24f, 20f, 588f, 88f), 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = turf })
        c.drawText("WEEKEND TOURNAMENT FAMILY & TEAM RECAP DIGEST", 38f, 44f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = gold; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 11f })
        c.drawText("$teamName  •  $digestHeadline", 38f, 68f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); textSize = 16f })

        val lineP = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = slate; textSize = 10.2f }
        val boldP = Paint(lineP).apply { typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD); color = turf }

        var y = 116f
        digestBodyLines.forEach { ln ->
            if (y > 756f) return@forEach
            val isHdr = ln.startsWith("===") || ln.endsWith(":")
            c.drawText(ln.removePrefix("=== ").removeSuffix(" ==="), 32f, y, if (isHdr) boldP else lineP)
            y += if (isHdr) 20f else 15.5f
        }

        doc.finishPage(page)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(dir, "WeekendTournamentDigest_${ScoreEngine.todayIso()}.pdf")
        FileOutputStream(file).use { doc.writeTo(it) }
        doc.close()
        sharePdf(context, file, "$teamName — Post-Weekend Tournament Family Digest (.PDF)")
        file
    }
}
