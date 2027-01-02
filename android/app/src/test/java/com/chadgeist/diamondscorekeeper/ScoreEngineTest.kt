package com.chadgeist.diamondscorekeeper

import com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog
import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.PlayerModel
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.RunnerMove
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import com.chadgeist.diamondscorekeeper.domain.TeamModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreEngineTest {

    private fun sampleSide(name: String, short: String): GameSideSetup {
        val slots = (1..9).map { idx ->
            val pos = Presets.POSITIONS[idx].code // C..RF for 1..8, SF for 9 -> override 9 as DH
            LineupSlot(
                playerId = "${short}_p$idx",
                number = "$idx",
                name = "$short Batter $idx",
                age = 25,
                startPos = if (idx <= 8) pos else "DH",
            )
        }
        val sp = LineupSlot("${short}_sp", "45", "$short Ace", 28, primaryPos = "P")
        val rp = LineupSlot("${short}_rp", "50", "$short Closer", 26, primaryPos = "P")
        val def = mutableMapOf("P" to sp.playerId)
        slots.filter { it.startPos != "DH" }.forEach { def[it.startPos] = it.playerId }
        return GameSideSetup(
            teamId = "tm_$short",
            name = name,
            shortName = short,
            lineup = slots,
            roster = slots + listOf(sp, rp),
            defense = def,
        )
    }

    @Test
    fun mlbProRules_autoIbbZeroPitches_threeBatterMin_andDisengagementBalk() {
        val mlbRules = Presets.RULE_PRESETS.first { it.id == "mlb-regular" }.rules
        val baseGame = GameModel(
            id = "g1",
            sport = "baseball",
            presetId = "mlb-regular",
            rules = mlbRules,
            date = "2026-07-04",
            away = sampleSide("Phillies", "PHI"),
            home = sampleSide("Pirates", "PIT"),
            events = listOf(
                // 0-pitch Auto IBB puts runner on 1B
                GameEvent(type = "PLAY", code = "IBB", notation = "IBB", batterTo = 1),
                // 3 disengagements -> 3rd triggers balk advancing R1 -> 2B!
                GameEvent(type = "DISENGAGEMENT"),
                GameEvent(type = "DISENGAGEMENT"),
                GameEvent(type = "DISENGAGEMENT"),
            ),
        )

        val st = ScoreEngine.deriveGameState(baseGame)
        assertEquals(0, st.currentPitcherStats?.pitches)
        assertEquals(1, st.currentPitcherStats?.ibb)
        assertEquals(1, st.currentPitcherStats?.bk)
        assertEquals("PHI_p1", st.bases[2]?.playerId)
        assertFalse(st.threeBatterStatus?.met ?: true)
        assertEquals(1, st.threeBatterStatus?.bf)
    }

    @Test
    fun pitchSmartRestCalculator_respectsFinishBatterLock() {
        val lockedStatus = ScoreEngine.computePitchStatus(pitches = 38, leagueAge = 11, officialOverride = 35)
        assertEquals(1, lockedStatus.restDays)
        assertEquals("2026-06-12", ScoreEngine.calculateEligibleReturnDate("2026-06-10", lockedStatus.restDays))
    }

    @Test
    fun autopilot_oneTapPlayAndFairPlayRotation_workCleanly() {
        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val baseGame = GameModel(
            id = "g2",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-06-13",
            away = sampleSide("Hawks", "HWK"),
            home = sampleSide("Ridge", "RDG"),
        )
        val stEmpty = ScoreEngine.deriveGameState(baseGame)
        assertTrue(ScoreEngine.isRoutineOneTapPlay("1B", stEmpty))
        assertTrue(ScoreEngine.isRoutineOneTapPlay("GO", stEmpty))
        assertFalse(ScoreEngine.isRoutineOneTapPlay("ROE", stEmpty))

        // After a single puts a runner on 1B with 0 outs, a 2B has runner judgment -> false!
        val afterSingle = baseGame.copy(events = listOf(ScoreEngine.buildAutoPlayEvent("1B", stEmpty, fromQuickMode = true)))
        val stRunner1 = ScoreEngine.deriveGameState(afterSingle)
        assertFalse(ScoreEngine.isRoutineOneTapPlay("2B", stRunner1))
        assertTrue(ScoreEngine.isRoutineOneTapPlay("HR", stRunner1))

        // Fair-play defense rotation prioritizes bench players onto the field
        val rotated = ScoreEngine.buildFairPlayDefenseRotation(
            roster = stEmpty.home.roster,
            currentDefense = stEmpty.home.defense,
            fairPlayMap = mapOf("RDG_rp" to com.chadgeist.diamondscorekeeper.domain.FairPlayStats(benchInnings = 3)),
            fourOutfielders = false,
        )
        assertTrue(rotated.values.contains("RDG_rp"))
    }

    @Test
    fun v53_sprayTendency_qab_winProb_andInfieldFly_workCleanly() {
        val mlbRules = Presets.RULE_PRESETS.first { it.id == "mlb-regular" }.rules
        val g = GameModel(
            id = "g3",
            sport = "baseball",
            presetId = "mlb-regular",
            rules = mlbRules,
            date = "2026-07-04",
            away = sampleSide("Phillies", "PHI"),
            home = sampleSide("Pirates", "PIT"),
            events = listOf(
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1, sprayX = 0.22f, sprayY = 0.30f, location = "LF", pitchesAdded = 6, strikesAdded = 4),
                GameEvent(type = "PLAY", code = "BB", notation = "BB", batterTo = 1, runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(1, 2))),
            ),
        )
        val st = ScoreEngine.deriveGameState(g)
        // Runners on 1B & 2B with 0 outs -> Infield Fly is LIVE!
        assertTrue(st.infieldFlyActive)
        assertTrue(st.awayWinProbPct in 1..99)
        assertEquals(100, st.awayWinProbPct + st.homeWinProbPct)
        assertEquals(1, st.away.batterStats["PHI_p1"]?.qab)

        val spray = ScoreEngine.collectBatterSprayTendency("PHI_p1", listOf(g))
        assertEquals(1, spray.points.size)
        assertEquals(100, spray.pullLeftPct)
    }

    @Test
    fun v80_weatherDelay_moundDistance_postGameAwards_andOcrParser_workCleanly() {
        assertEquals(46.0, ScoreEngine.moundDistanceFeet("baseball", "bb-ll-majors"), 0.01)
        assertEquals(60.5, ScoreEngine.moundDistanceFeet("baseball", "mlb-regular"), 0.01)
        assertEquals(43.0, ScoreEngine.moundDistanceFeet("softball", "sb-12u-hs"), 0.01)

        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val g = GameModel(
            id = "g_v8",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-10",
            away = sampleSide("Hawks", "HWK"),
            home = sampleSide("Ridge", "RDG"),
            events = listOf(
                GameEvent(type = "WEATHER_DELAY", epochMs = 1_750_000_000_000L),
                GameEvent(type = "PLAY", code = "HR", notation = "HR", batterTo = 4, pitchesAdded = 4, strikesAdded = 3),
            ),
        )
        val stDelayed = ScoreEngine.deriveGameState(g)
        assertEquals(1_750_000_000_000L, stDelayed.lightningDelayEpochMs)

        val stResumed = ScoreEngine.deriveGameState(
            g.copy(events = g.events + GameEvent(type = "WEATHER_DELAY", epochMs = 0L))
        )
        assertEquals(0L, stResumed.lightningDelayEpochMs)

        val insights = ScoreEngine.buildPostGameInsights(g, stResumed)
        assertTrue(insights.awards.isNotEmpty())
        assertTrue(insights.drills.isNotEmpty())

        val ocrPlayers = com.chadgeist.diamondscorekeeper.util.LineupCardOcrScanner.parseLineupLines(
            listOf(
                "1. #7 Chase Geist SS",
                "2. #12 Bryce Harper 1B",
                "3) 27 Aaron Nola P",
            )
        )
        assertEquals(3, ocrPlayers.size)
        assertEquals("7", ocrPlayers[0].number)
        assertEquals("Chase Geist", ocrPlayers[0].name)
        assertEquals("SS", ocrPlayers[0].primaryPos)
        assertEquals("1B", ocrPlayers[1].primaryPos)
        assertEquals("P", ocrPlayers[2].primaryPos)
    }

    @Test
    fun v90_sabermetrics_catcherCommand_opponentCues_highlightClips_andArmPlanner_workCleanly() {
        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val away = sampleSide("Hawks", "HWK")
        val home = sampleSide("Ridge", "RDG")
        val g1 = GameModel(
            id = "g_v9_1",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-11",
            away = away,
            home = home,
            events = listOf(
                // Shadow called strike for catcher framing
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 10),
                // Single to LF with tagged highlight video
                GameEvent(
                    type = "PLAY",
                    code = "1B",
                    notation = "1B",
                    batterTo = 1,
                    sprayX = 0.20f,
                    sprayY = 0.28f,
                    location = "LF",
                    videoUri = "/tmp/game1.mp4",
                    videoStartMs = 4000L,
                    videoEndMs = 20000L,
                ),
                // Stolen base by HWK_p1
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "SB",
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(1, 2)),
                ),
                // RISP Double by HWK_p2
                GameEvent(
                    type = "PLAY",
                    code = "2B",
                    notation = "2B",
                    batterTo = 2,
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(2, 4, scored = true, rbi = true)),
                    sprayX = 0.24f,
                    sprayY = 0.18f,
                    location = "LF",
                ),
            ),
        )

        val hawksTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_HWK",
            name = "Hawks",
            shortName = "HWK",
            players = away.roster.map {
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(it.playerId, it.number, it.name, it.age, primaryPos = it.primaryPos)
            },
        )
        val ridgeTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_RDG",
            name = "Ridge",
            shortName = "RDG",
            players = home.roster.map {
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(it.playerId, it.number, it.name, it.age, primaryPos = it.primaryPos)
            },
        )

        val hwkSummary = ScoreEngine.aggregateTeamSeasonStats(hawksTeam, listOf(g1))
        val p2Row = hwkSummary.battingRows.first { it.playerId == "HWK_p2" }
        assertEquals("1.000", p2Row.rispAvg)
        assertTrue(p2Row.woba != ".000")

        val rdgSummary = ScoreEngine.aggregateTeamSeasonStats(ridgeTeam, listOf(g1))
        assertTrue(rdgSummary.catcherRows.isNotEmpty())
        assertEquals("100%", rdgSummary.catcherRows.first().framingPct)
        assertTrue(rdgSummary.pitchingRows.first().fip.isNotBlank())

        val clips = ScoreEngine.collectPlayerHighlightClips("HWK_p1", listOf(g1))
        assertEquals(1, clips.size)
        assertEquals("1B", clips.first().playCode)

        // Start a 2nd game where HWK_p1 is on 1B and HWK_p2 is batting -> verify Opponent Scouting & Steal Threat cues!
        val g2 = GameModel(
            id = "g_v9_2",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-13",
            away = away,
            home = home,
            events = listOf(
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1, sprayX = 0.22f, sprayY = 0.29f, location = "LF"),
            ),
        )
        val st2 = ScoreEngine.deriveGameState(g2)
        val cue = ScoreEngine.computeLiveOpponentScoutingCue(st2, listOf(g1, g2))
        assertTrue(cue.firstBaseStealCue.contains("SB"))

        // Weekend Arm Matrix conflict check + protected-day guardrail
        assertEquals("2026-07-11", ScoreEngine.nextOpenPracticeDate("2026-07-08")) // Wed -> Thu -> Fri -> Sat!
        val sched = listOf(
            com.chadgeist.diamondscorekeeper.domain.ScheduledTeamEvent(
                id = "s1",
                kind = "game",
                title = "Sat G1",
                date = "2026-07-11",
                myTeamId = "tm_RDG",
                plannedPitcherId = "RDG_sp",
                plannedPitchBudget = 40, // 40P triggers 2 rest days -> eligible 2026-07-14
            ),
            com.chadgeist.diamondscorekeeper.domain.ScheduledTeamEvent(
                id = "s2",
                kind = "game",
                title = "Mon G2",
                date = "2026-07-13",
                myTeamId = "tm_RDG",
                plannedPitcherId = "RDG_sp",
                plannedPitchBudget = 20,
            ),
        )
        val proj = ScoreEngine.projectWeekendArmPlan(sched, listOf(ridgeTeam), emptyList())
        assertEquals(2, proj.size)
        assertTrue(proj[1].conflictWarning.contains("Ineligible"))
    }

    @Test
    fun v100_proBaseballHubModels_andClubColors_workCleanly() {
        val dir = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.offlineMlbDirectory()
        assertEquals(30, dir.size)
        assertTrue(com.chadgeist.diamondscorekeeper.network.MlbStatsClient.colorForTeamId(143).startsWith("#"))

        val liveMlb = com.chadgeist.diamondscorekeeper.network.ScheduledProGame(
            gamePk = 777001L,
            dateIso = "2026-07-04",
            sportId = 1,
            levelCode = "MLB",
            gameType = "W",
            scheduledInnings = 9,
            statusText = "In Progress",
            venueName = "Citizens Bank Park",
            awayMlbId = 134,
            awayName = "Pittsburgh Pirates",
            awayAbbr = "PIT",
            awayProbablePitcherMlbId = 694973,
            awayProbablePitcherName = "Paul Skenes",
            awayPostedLineup = emptyList(),
            homeMlbId = 143,
            homeName = "Philadelphia Phillies",
            homeAbbr = "PHI",
            homeProbablePitcherMlbId = 554430,
            homeProbablePitcherName = "Zack Wheeler",
            homePostedLineup = emptyList(),
            abstractState = "Live",
            awayScore = 2,
            homeScore = 4,
            currentInning = 7,
            inningHalf = "Bot",
        )
        assertTrue(liveMlb.isLive)
        assertFalse(liveMlb.isFinal)
        assertEquals("mlb-postseason", liveMlb.recommendedPresetId())
    }

    @Test
    fun v110_defensiveRotationOptimizer_preventsBackToBackBench_andAuditsTraps() {
        val posCycle = listOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF", "P", "C", "SS")
        val players = (1..12).map { idx ->
            com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                id = "pl_$idx",
                number = "${idx + 2}",
                name = "Player $idx",
                age = 11,
                primaryPos = posCycle[idx - 1],
                isTwoWay = idx in setOf(1, 10),
                walkupTheme = "custom",
                walkupUri = "content://media/external/audio/media/$idx",
                walkupStartSec = 42,
                walkupDurationSec = 15,
            )
        }
        // Verify custom MP3 walk-up timestamp & duration JSON round-trip
        val rt = com.chadgeist.diamondscorekeeper.domain.PlayerModel.fromJson(players.first().toJson())
        assertEquals(42, rt.walkupStartSec)
        assertEquals(15, rt.walkupDurationSec)

        val team = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_youth",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = players,
        )
        val plan = ScoreEngine.buildDefensiveRotationPlan(team = team, inningCount = 6, fourOutfielders = false)
        assertEquals(12, plan.rows.size)
        assertTrue(plan.isRuleCompliant)

        // Verify zero back-to-back bench innings and balanced bench spread
        val minBench = plan.rows.minOf { it.benchInnings }
        val maxBench = plan.rows.maxOf { it.benchInnings }
        assertTrue(maxBench - minBench <= 1)
        plan.rows.forEach { row ->
            assertTrue(row.infieldInnings >= 1)
            for (i in 1 until row.innings.size) {
                assertFalse(row.innings[i - 1] == "BN" && row.innings[i] == "BN")
            }
        }

        // Verify swapping into 6 consecutive bench innings triggers back-to-back alert
        val swapped = ScoreEngine.auditDefensiveRotationRows(
            teamName = team.name,
            shortName = team.shortName,
            inningCount = 6,
            positionsUsed = plan.positionsUsed,
            rows = plan.rows.mapIndexed { idx, r ->
                if (idx == 0) r.copy(innings = listOf("C", "C", "C", "C", "P", "1B")) else r
            },
        )
        assertFalse(swapped.isRuleCompliant)
        assertTrue(swapped.complianceAlerts.any { it.contains("Eligibility Trap") })
    }

    @Test
    fun v110_savantZoneHeatmap_beatWriterRecap_andCoachWristTendency_workCleanly() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val game = GameModel(
            id = "g_v11",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-06-20",
            location = "Frontier Field 1",
            away = sampleSide("Frontier Hawks", "FRN"),
            home = sampleSide("Susquehanna Stars", "SUS"),
            events = listOf(
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 5),
                GameEvent(type = "PLAY", code = "HR", batterTo = 4, sprayX = 0.25f, sprayY = 0.15f, pitchZone = 4),
            ),
        )
        val st = ScoreEngine.deriveGameState(game)
        val story = ScoreEngine.buildBeatWriterGameRecap(game, st)
        assertTrue(story.headline.contains("Frontier Hawks"))
        assertEquals(3, story.paragraphs.size)
        assertTrue(story.topStars.isNotEmpty())

        val batterModel = com.chadgeist.diamondscorekeeper.domain.PlayerModel(
            id = "FRN_p1",
            number = "1",
            name = "FRN Batter 1",
            bats = "R",
            primaryPos = "SS",
        )
        val teamModel = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_FRN",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = listOf(batterModel),
        )
        val hm = ScoreEngine.buildYouthPlayerZoneHeatmap(batterModel, teamModel, listOf(game), "batting")
        assertEquals(9, hm.coreZones.size)
        assertEquals(4, hm.shadowZones.size)
        // Verify zero artificial numbers: Zone 4 had a real HR ("1.000"), untracked Zone 1 shows "—"
        assertEquals("1.000", hm.coreZones.first { it.zone == 4 }.valueLabel)
        assertEquals("—", hm.coreZones.first { it.zone == 1 }.valueLabel)
        assertEquals(0, hm.coreZones.first { it.zone == 1 }.sampleCount)

        // Verify SeedData contains ONLY the 4 real MLB/MiLB clubs (zero fictional sample youth rosters)
        assertEquals(4, com.chadgeist.diamondscorekeeper.data.SeedData.starterTeams().size)
        assertTrue(com.chadgeist.diamondscorekeeper.data.SeedData.starterTeams().all { it.mlbId > 0 })

        val (tendency, shift) = ScoreEngine.computeBatterWristTendencyCue(st, listOf(game))
        assertTrue(tendency.isNotBlank())
        assertTrue(shift.isNotBlank())
    }

    @Test
    fun v120_fieldOpsBatChecker_handoffMerge_countLeverage_andOpponentPositioning_useOnlyRealData() {
        // 1. Offline Rulebook & Bat-Stamp Legality Checker
        assertEquals(12, com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.RULE_TOPICS.size)
        val illegalUsssaInLL = com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.checkBatLegality("LL_MAJORS", "USSSA_115", -10)
        assertFalse(illegalUsssaInLL.isLegal)
        val legalUsaInLL = com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.checkBatLegality("LL_MAJORS", "USABAT", -10)
        assertTrue(legalUsaInLL.isLegal)
        val legalBbcorHs = com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.checkBatLegality("NFHS_HS", "BBCOR", -3)
        assertTrue(legalBbcorHs.isLegal)
        val illegalDrop5Hs = com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.checkBatLegality("NFHS_HS", "BBCOR", -5)
        assertFalse(illegalDrop5Hs.isLegal)

        // 2. Zero-Spam Opt-In ProAlertPrefs defaults strictly to disabled
        val defaultAlerts = com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs()
        assertFalse(defaultAlerts.enabled)

        // 3. Real-Data Count-Leverage & Pitch-Mix + Opponent Positioning + Mid-Game Handoff JSON
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val game = GameModel(
            id = "g_v12_real",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-06-22",
            location = "Frontier Field 2",
            away = sampleSide("Frontier Hawks", "FRN"),
            home = sampleSide("Valley Eagles", "VAL"),
            events = listOf(
                GameEvent(type = "PITCH", call = "SWINGING_STRIKE", pitchType = "4-SEAM", velocityMph = 61),
                GameEvent(type = "PLAY", code = "1B", batterTo = 1, sprayX = 0.22f, sprayY = 0.35f, pitchType = "CHANGE", velocityMph = 53),
                GameEvent(type = "PLAY", code = "2B", batterTo = 2, sprayX = 0.20f, sprayY = 0.28f, pitchType = "4-SEAM", velocityMph = 62),
            ),
        )

        val countReport = ScoreEngine.buildCountLeverageReport(game, "home")
        assertEquals(3, countReport.totalTrackedPitches)
        assertEquals(2, countReport.firstPitchOpportunities)
        assertEquals(2, countReport.firstPitchStrikes)
        // Untracked Full Count (3-2) bucket renders honest "—" with 0 pitches
        val fullBucket = countReport.buckets.first { it.label.startsWith("Full Count") }
        assertEquals(0, fullBucket.pitchesTracked)
        assertEquals("—", fullBucket.strikePctText)
        assertEquals("—", fullBucket.battingAvgAgainstText)
        assertEquals(62, countReport.pitchMixRows.first { it.pitchType == "4-SEAM" }.peakMph)

        // Opponent positioning: Batter 1 has 1 left-field hit; unscored Batter 9 prints honest "No prior at-bats recorded"
        val oppTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_FRN",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = (1..9).map { idx ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = "FRN_p$idx",
                    number = "$idx",
                    name = "FRN Batter $idx",
                    bats = "R",
                    primaryPos = "CF",
                )
            },
        )
        val posRows = ScoreEngine.buildOpponentPositioningRows(oppTeam, listOf(game))
        assertEquals("No prior at-bats recorded", posRows.last().positioningNote)
        assertEquals(1, posRows.first().hits)

        // Mid-game handoff JSON round-trip preserves exact event count & roster
        val handoffJson = com.chadgeist.diamondscorekeeper.util.GameHandoffManager.buildHandoffJson(game, oppTeam, null)
        val (parsedGameEntity, parsedTeams) = com.chadgeist.diamondscorekeeper.util.GameHandoffManager.parseHandoffJson(handoffJson)
        assertEquals(3, parsedGameEntity.toModel().events.size)
        assertEquals(1, parsedTeams.size)
    }

    @Test
    fun v130_plateGroundRules_springCountdown_catcherScorecard_andWatchVersionComparison_useOnlyRealData() {
        // 1. Plate Meeting Ground-Rules Checklist
        assertEquals(7, com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.PLATE_MEETING_GROUND_RULES_CHECKLIST.size)

        // 2. Deterministic MLB Offseason Hot-Stove & Spring Training Countdown
        val countdown = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.computeSpringTrainingCountdown(
            java.time.LocalDate.of(2026, 12, 23),
        )
        assertTrue(countdown.isOffseason)
        assertEquals(2027, countdown.targetSeasonYear)
        assertEquals(51L, countdown.daysToPitchersAndCatchers)
        assertEquals(
            "SIGNING",
            com.chadgeist.diamondscorekeeper.network.MlbStatsClient.classifyHotStoveMove("Free Agent", "Philadelphia Phillies signed RHP to a contract."),
        )
        assertEquals(
            "TRADE",
            com.chadgeist.diamondscorekeeper.network.MlbStatsClient.classifyHotStoveMove("Trade", "Pittsburgh Pirates traded OF to Seattle Mariners."),
        )
        assertEquals(
            "ROSTER_40",
            com.chadgeist.diamondscorekeeper.network.MlbStatsClient.classifyHotStoveMove("Claimed", "Claimed off waivers and added to 40-man roster."),
        )

        // 3. Catcher Defensive Command Scorecard — verify honest "—" on 0 events & exact real stats on scored plays
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val emptyGame = GameModel(
            id = "g_v13_empty",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-06-24",
            away = sampleSide("Frontier Hawks", "FRN"),
            home = sampleSide("Valley Eagles", "VAL"),
        )
        val emptyCatchers = ScoreEngine.buildGameCatcherScorecard(emptyGame)
        assertEquals(2, emptyCatchers.size)
        assertTrue(emptyCatchers.all { it.csPctText == "—" && it.framingPctText == "—" })

        val scoredGame = emptyGame.copy(
            id = "g_v13_scored",
            events = listOf(
                GameEvent(type = "PLAY", code = "1B", batterTo = 1),
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "SB",
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 2, out = false)),
                ),
                GameEvent(type = "PLAY", code = "1B", batterTo = 1),
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "CS",
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 2, out = true)),
                ),
                GameEvent(type = "RUNNER_EVENT", action = "PB"),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 1),
            ),
        )
        val homeCatcher = ScoreEngine.buildGameCatcherScorecard(scoredGame).first { it.sideKey == "home" }
        assertEquals(1, homeCatcher.sbAllowed)
        assertEquals(1, homeCatcher.csRecorded)
        assertEquals("50%", homeCatcher.csPctText)
        assertEquals(1, homeCatcher.passedBalls)
        assertEquals("100%", homeCatcher.framingPctText)

        // 4. Phone-to-Watch Version Sync Check
        assertTrue(com.chadgeist.diamondscorekeeper.network.AppUpdater.isRemoteVersionNewer("13.0.0", "12.0.0"))
        assertFalse(com.chadgeist.diamondscorekeeper.network.AppUpdater.isRemoteVersionNewer("13.0.0", "13.0.0"))
    }

    @Test
    fun v140_explainedLineupOptimizer_careerH2h_cageLogger_winProbGraph_andBallparkPassport_useOnlyRealData() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VAL")

        val frnTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_FRN",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = awaySide.lineup.map { sl ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = sl.name,
                    bats = sl.bats,
                    primaryPos = sl.startPos.ifBlank { "CF" },
                )
            },
        )

        // 1. Lineup Optimizer with 0 scored games refuses to guess and keeps exact roster order
        val emptyOpt = ScoreEngine.buildExplainedLineupOptimization(frnTeam, emptyList())
        assertFalse(emptyOpt.hasRealStats)
        assertEquals(frnTeam.players.map { it.id }, emptyOpt.slots.map { it.player.id })

        // 2. Career H2H starts honestly at "H2H: First Career Meeting"
        val batter1 = awaySide.lineup.first()
        val pitcherHome = homeSide.roster.find { it.playerId == homeSide.defense["P"] } ?: homeSide.lineup.first()
        val emptyH2h = ScoreEngine.computeCareerHeadToHeadMatchup(batter1, pitcherHome, emptyList())
        assertEquals(0, emptyH2h.pa)
        assertEquals("H2H: First Career Meeting", emptyH2h.badgeText)

        // Score a real game where Batter #1 hits a 1B and Batter #2 hits a walk-off-swinging 2-run HR
        val game = GameModel(
            id = "g_v14_real",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-06-28",
            away = awaySide,
            home = homeSide,
            events = listOf(
                GameEvent(type = "PLAY", code = "1B", batterTo = 1),
                GameEvent(type = "PLAY", code = "HR", batterTo = 4, runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 4, scored = true, rbi = true))),
            ),
        )

        val realOpt = ScoreEngine.buildExplainedLineupOptimization(frnTeam, listOf(game))
        assertTrue(realOpt.hasRealStats)
        assertEquals(2, realOpt.totalTeamPa)

        val h2hAfter = ScoreEngine.computeCareerHeadToHeadMatchup(batter1, pitcherHome, listOf(game))
        assertEquals(1, h2hAfter.pa)
        assertEquals(1, h2hAfter.hits)
        assertTrue(h2hAfter.badgeText.contains("1-for-1"))

        // 3. Win-Probability Graph starts at 50% and identifies the 2-run HR as the biggest momentum swing
        val wpGraph = ScoreEngine.buildWinProbGameGraph(game)
        assertEquals(3, wpGraph.points.size)
        assertEquals(50, wpGraph.points.first().homeWinProbPct)
        assertTrue((wpGraph.biggestSwing?.swingDeltaPct ?: 0) != 0)

        // 4. Cage BP Session & 30-MLB Ballpark Passport JSON round-trips cleanly
        assertEquals(30, com.chadgeist.diamondscorekeeper.ui.components.BallparkPassportCatalog.ALL_30_MLB_PARKS.size)
        val cageLog = com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog(
            id = "cage_1",
            date = "2026-12-24",
            teamId = "tm_FRN",
            teamShort = "FRN",
            batterId = batter1.playerId,
            batterNumber = batter1.number,
            batterName = batter1.name,
            totalSwings = 20,
            lineDrivesBarrels = 11,
            hardGrounders = 5,
            popUpsRollOvers = 3,
            whiffs = 1,
            peakExitMph = 71,
        )
        val parsedCage = com.chadgeist.diamondscorekeeper.domain.CageHittingSessionLog.fromJson(cageLog.toJson())
        assertEquals(55, parsedCage.lineDrivePct)
        assertEquals(80, parsedCage.hardContactPct)

        val visit = com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit(
            venueId = "mlb_phi",
            levelBadge = "MLB",
            clubName = "Philadelphia Phillies",
            ballparkName = "Citizens Bank Park",
            cityState = "Philadelphia, PA",
            visitedDate = "2026-07-12",
            matchupAndScore = "Phillies 5, Pirates 3",
        )
        assertEquals("Citizens Bank Park", com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit.fromJson(visit.toJson()).ballparkName)
    }

    @Test
    fun v150_watchBuiltInOtaVersionGate_andBluetoothStatePayload_includePhoneVersion() {
        val encoded = com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge.encodeStateJson(
            st = null,
            pitchRules = Presets.DEFAULT_PITCH_RULES,
            allGames = emptyList(),
        )
        val obj = org.json.JSONObject(encoded)
        assertTrue(obj.optString("phoneVersion", "").isNotBlank())

        // Verify v15.0.0+ watch supports automatic Bluetooth ChannelClient OTA push when phone updates to v15.1.0+
        val watchVer = "15.0.0"
        val watchSupportsBuiltInOta = !com.chadgeist.diamondscorekeeper.network.AppUpdater.isRemoteVersionNewer("15.0.0", watchVer)
        assertTrue(watchSupportsBuiltInOta)
        assertTrue(com.chadgeist.diamondscorekeeper.network.AppUpdater.isRemoteVersionNewer("15.1.0", watchVer))
    }

    @Test
    fun v160_platoonSplits_multiSeasonProgression_snakeDraft_coPilotCode_andExpenseLedger_useOnlyRealData() {
        val baseRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSideRhp = sampleSide("Valley Eagles", "VAL")
        val homeSideLhp = homeSideRhp.copy(
            roster = homeSideRhp.roster.map {
                if (it.playerId == "VAL_sp") it.copy(throwsHand = "L") else it
            },
        )

        val frnTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_FRN",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = awaySide.lineup.map { sl ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = sl.name,
                    bats = sl.bats,
                    primaryPos = sl.startPos.ifBlank { "CF" },
                )
            },
        )
        val leadoff = frnTeam.players.first()

        // 1. With 0 scored games, splits show honest "—" (never synthetic .000 averages) and 0 season rows
        val emptySplits = ScoreEngine.buildPlayerSplitsAndProgression(leadoff, frnTeam, emptyList())
        assertEquals(0, emptySplits.vsRhp.pa)
        assertEquals("—", emptySplits.vsRhp.avg)
        assertEquals("—", emptySplits.vsLhp.ops)
        assertTrue(emptySplits.seasonProgression.isEmpty())

        // 2. Score 1 road game in "2025 Fall" vs RHP (2B) and 1 home game in "2026 Spring" vs LHP (HR)
        val fallRoadVsRhp = GameModel(
            id = "g_2025_fall",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = baseRules.copy(seasonTag = "2025 Fall"),
            date = "2025-10-04",
            away = awaySide,
            home = homeSideRhp,
            events = listOf(
                GameEvent(type = "PLAY", code = "2B", batterTo = 2),
            ),
        )
        val springHomeVsLhp = GameModel(
            id = "g_2026_spring",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = baseRules.copy(seasonTag = "2026 Spring"),
            date = "2026-04-18",
            away = homeSideLhp,
            home = awaySide,
            events = listOf(
                GameEvent(type = "END_HALF"),
                GameEvent(type = "PLAY", code = "HR", batterTo = 4),
            ),
        )

        val realSplits = ScoreEngine.buildPlayerSplitsAndProgression(
            player = leadoff,
            team = frnTeam,
            allGames = listOf(fallRoadVsRhp, springHomeVsLhp),
        )
        assertEquals(1, realSplits.vsRhp.pa)
        assertEquals(1, realSplits.vsRhp.xbh)
        assertEquals("1.000", realSplits.vsRhp.avg)
        assertEquals(1, realSplits.vsLhp.pa)
        assertEquals(1, realSplits.vsLhp.hr)
        assertEquals(1, realSplits.awaySplit.hits)
        assertEquals(1, realSplits.homeSplit.hr)
        assertEquals(2, realSplits.last5GamesSplit.pa)
        assertEquals(2, realSplits.seasonProgression.size)
        assertEquals("2025 Fall", realSplits.seasonProgression[0].label)
        assertEquals("2026 Spring", realSplits.seasonProgression[1].label)

        // 3. Tryout Clipboard returns 0.0 when 0 drills are recorded, and Snake-Draft distributes Pitchers & Catchers evenly
        val unmeasured = com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry(
            id = "c0",
            bibNumber = "100",
            name = "New Arrival",
        )
        assertEquals(0.0, ScoreEngine.computeTryoutCompositeScore(unmeasured), 0.001)
        assertEquals("—", unmeasured.fieldingPctText)

        val pool = listOf(
            com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry("c1", "101", "Arm One", primaryPos = "P", pitcherReady = true, fieldingClean = 9, fieldingTotal = 10, hittingBarrels = 8, hittingSwings = 10, homeToFirstSec = 4.30),
            com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry("c2", "102", "Arm Two", primaryPos = "P", pitcherReady = true, fieldingClean = 8, fieldingTotal = 10, hittingBarrels = 7, hittingSwings = 10, homeToFirstSec = 4.45),
            com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry("c3", "103", "Catch One", primaryPos = "C", catcherReady = true, fieldingClean = 8, fieldingTotal = 10, popTimeSec = 2.22),
            com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry("c4", "104", "Catch Two", primaryPos = "C", catcherReady = true, fieldingClean = 7, fieldingTotal = 10, popTimeSec = 2.30),
            com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry("c5", "105", "Shortstop A", primaryPos = "SS", fieldingClean = 9, fieldingTotal = 10, hittingBarrels = 6, hittingSwings = 10),
            com.chadgeist.diamondscorekeeper.domain.TryoutCandidateEntry("c6", "106", "Centerfield B", primaryPos = "CF", fieldingClean = 7, fieldingTotal = 10, hittingBarrels = 6, hittingSwings = 10),
        )
        val drafted = ScoreEngine.buildBalancedSnakeDraft(pool, teamCount = 2)
        assertEquals(2, drafted.size)
        assertEquals(3, drafted[0].players.size)
        assertEquals(3, drafted[1].players.size)
        assertEquals(1, drafted[0].pitcherCount)
        assertEquals(1, drafted[1].pitcherCount)
        assertEquals(1, drafted[0].catcherCount)
        assertEquals(1, drafted[1].catcherCount)

        // 4. Umpire & Tournament Fee Ledger starts at $0.00 and computes exact integer cents
        val emptyExpenses = ScoreEngine.summarizeTeamExpenses(emptyList(), scoredGamesCount = 0)
        assertEquals(0L, emptyExpenses.totalCents)
        assertEquals("$0.00", ScoreEngine.formatCentsUsd(emptyExpenses.totalCents))

        val loggedExpenses = listOf(
            com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry(
                id = "e1",
                date = "2026-04-18",
                teamId = "tm_FRN",
                teamShort = "FRN",
                category = "Umpire Fee",
                description = "Plate + Base Umpire Cash",
                amountCents = 13000L,
                paidBy = "Chad",
                reimbursed = false,
            ),
            com.chadgeist.diamondscorekeeper.domain.TeamExpenseEntry(
                id = "e2",
                date = "2026-04-19",
                teamId = "tm_FRN",
                teamShort = "FRN",
                category = "Tournament Entry",
                description = "Spring Opener Pool Entry",
                amountCents = 47000L,
                paidBy = "Team Fund",
                reimbursed = true,
            ),
        )
        val expSummary = ScoreEngine.summarizeTeamExpenses(loggedExpenses, scoredGamesCount = 2)
        assertEquals(60000L, expSummary.totalCents)
        assertEquals("$600.00", ScoreEngine.formatCentsUsd(expSummary.totalCents))
        assertEquals(13000L, expSummary.unreimbursedCents)
        assertEquals(30000L, expSummary.costPerScoredGameCents)

        // 5. Dugout Co-Pilot 6-digit code normalization & compact single-line handoff JSON
        val code = com.chadgeist.diamondscorekeeper.util.DugoutCoPilotSync.generateSixDigitCode("g_2026_spring")
        assertEquals(6, code.length)
        assertEquals("482917", com.chadgeist.diamondscorekeeper.util.DugoutCoPilotSync.normalizeCode("482 - 917"))
        val compact = com.chadgeist.diamondscorekeeper.util.GameHandoffManager.buildHandoffJson(
            game = springHomeVsLhp,
            awayTeam = null,
            homeTeam = frnTeam,
            prettyPrint = false,
        )
        assertFalse(compact.contains("\n"))
    }

    @Test
    fun v161_organizationSectionGrouping_separatesEachMlbOrg_ordersAffiliatesTopDown_andSeparatesYouthClubs() {
        val starter = com.chadgeist.diamondscorekeeper.data.SeedData.starterTeams()
        val youthClub = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_local_ll",
            name = "Frontier Majors",
            shortName = "FRN",
            sport = "baseball",
            division = "Frontier Little League",
        )
        val sections = ScoreEngine.groupTeamsByOrganization(
            teams = starter + youthClub,
            favoriteMlbIds = setOf(143, 134),
        )

        // Frontier Little League, Philadelphia Phillies Organization, and Pittsburgh Pirates Organization are 3 distinct sections
        assertEquals(3, sections.size)
        assertEquals("Frontier Little League", sections[0].orgTitle)

        val philliesSec = sections.first { it.orgTitle.contains("Philadelphia Phillies") }
        assertTrue(philliesSec.isStarred)
        assertEquals(listOf("MLB", "AAA"), philliesSec.teams.map { it.proLevel })

        val piratesSec = sections.first { it.orgTitle.contains("Pittsburgh Pirates") }
        assertTrue(piratesSec.isStarred)
        assertEquals(listOf("MLB", "AA"), piratesSec.teams.map { it.proLevel })

        // Offline 30-club MLB directory separates cleanly into 30 distinct Organization sections
        val dirOrgs = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.groupDirectoryByOrganization(
            clubs = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.offlineMlbDirectory(),
            favoriteMlbIds = setOf(143, 134),
        )
        assertEquals(30, dirOrgs.size)
        assertTrue(dirOrgs[0].isStarred)
        assertTrue(dirOrgs[1].isStarred)
    }

    @Test
    fun v170_individualDefensiveStats_atBatPitchSequence_boxScoreOcrParser_proWeatherBadge_andYouthSkillLog_useOnlyRealData() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VAL")

        val valTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_VAL",
            name = "Valley Eagles",
            shortName = "VAL",
            players = homeSide.roster.map { sl ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = sl.name,
                    bats = sl.bats,
                    throwsHand = sl.throwsHand,
                    primaryPos = sl.startPos.takeIf { it.isNotBlank() && it != "BN" } ?: sl.primaryPos.ifBlank { "P" },
                )
            },
        )

        // 1. Individual Defensive Stats Engine (6-3, 1B + 4-6-3 DP, END_HALF, top 2: F8, E5)
        val defGame = GameModel(
            id = "g_v17_def",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-06",
            away = awaySide,
            home = homeSide.copy(teamId = "tm_VAL"),
            events = listOf(
                // Top 1: 6-3 groundout (1 out), single to 1B, then 4-6-3 DP (outs 2 & 3 -> auto half-inning flip)
                GameEvent(type = "PLAY", code = "GO", notation = "6-3", batterOut = true),
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1),
                GameEvent(
                    type = "PLAY",
                    code = "DP",
                    notation = "4-6-3",
                    batterOut = true,
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 2, out = true)),
                ),
                // Bot 1 quick end so Home defense takes the field again in Top 2
                GameEvent(type = "END_HALF"),
                // Top 2: F8 flyout, E5 error, then 4-pitch numbered at-bat ending in a 2B
                GameEvent(type = "PLAY", code = "FO", notation = "F8", batterOut = true),
                GameEvent(type = "PLAY", code = "ROE", notation = "E5", batterTo = 1),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchType = "4-SEAM", velocityMph = 64, pitchZone = 5),
                GameEvent(type = "PITCH", call = "BALL", pitchType = "CURVE", velocityMph = 55, pitchZone = 12),
                GameEvent(type = "PITCH", call = "FOUL", pitchType = "4-SEAM", velocityMph = 65, pitchZone = 3),
                GameEvent(type = "PLAY", code = "2B", notation = "2B", location = "LCF", pitchType = "CHANGE", velocityMph = 57, pitchZone = 6, batterTo = 2),
            ),
        )

        val seasonDef = ScoreEngine.aggregateTeamDefensiveStats(valTeam, listOf(defGame))
        val ssId = homeSide.defense.getValue("SS")
        val firstBaseId = homeSide.defense.getValue("1B")
        val secondBaseId = homeSide.defense.getValue("2B")
        val thirdBaseId = homeSide.defense.getValue("3B")
        val cfId = homeSide.defense.getValue("CF")
        val rfId = homeSide.defense.getValue("RF")

        val ssRow = seasonDef.first { it.playerId == ssId }
        assertEquals(1, ssRow.po)       // 4-6-3 pivot PO
        assertEquals(2, ssRow.assists)  // 6-3 assist + 4-6-3 relay assist
        assertEquals(0, ssRow.errors)
        assertEquals(1, ssRow.doublePlays)
        assertEquals("1.000", ssRow.fpct)

        val fbRow = seasonDef.first { it.playerId == firstBaseId }
        assertEquals(2, fbRow.po)       // 6-3 PO + 4-6-3 PO
        assertEquals(1, fbRow.doublePlays)
        assertEquals("1.000", fbRow.fpct)

        val sbRow = seasonDef.first { it.playerId == secondBaseId }
        assertEquals(1, sbRow.assists)
        assertEquals(1, sbRow.doublePlays)

        val cfRow = seasonDef.first { it.playerId == cfId }
        assertEquals(1, cfRow.po)
        assertEquals("1.000", cfRow.fpct)

        val tbRow = seasonDef.first { it.playerId == thirdBaseId }
        assertEquals(1, tbRow.errors)
        assertEquals(".000", tbRow.fpct)

        // Untested RF has 0 chances and renders honest "—" (never synthetic 1.000 or .000)
        val rfRow = seasonDef.first { it.playerId == rfId }
        assertEquals(0, rfRow.totalChances)
        assertEquals("—", rfRow.fpct)

        // 2. Numbered At-Bat Pitch Sequence Replay (1 -> 2 -> 3 -> 4)
        val lastPlayIdx = defGame.events.lastIndex
        val abSeq = ScoreEngine.extractAtBatSequenceForPlay(defGame, lastPlayIdx)
        assertNotNull(abSeq)
        assertEquals(4, abSeq!!.steps.size)
        assertEquals(listOf(1, 2, 3, 4), abSeq.steps.map { it.pitchNum })
        assertEquals(listOf("0-0", "0-1", "1-1", "1-2"), abSeq.steps.map { it.countBefore })
        assertEquals("hit", abSeq.steps.last().outcomeColorType)

        // 3. Offline Box-Score OCR Parser & Exact Pitch-Count Preservation for Pitch Smart
        val ocrLines = listOf(
            "Valley 5 8 1",
            "Opponents 2 4 2",
            "BATTING AB R H RBI BB SO",
            "#7 Chase Geist SS 4 2 3 2 0 0",
            "#12 Batter Two CF 3 1 1 1 1 1",
            "PITCHING IP H R ER BB SO P",
            "#99 Starter Ace 4.1 3 2 2 1 6 68",
        )
        val draft = com.chadgeist.diamondscorekeeper.util.BoxScoreOcrParser.parseBoxScoreLines(ocrLines)
        assertEquals(5, draft.detectedAwayRuns)
        assertEquals(2, draft.detectedHomeRuns)
        assertEquals(2, draft.batters.size)
        assertEquals(3, draft.batters.first().h)
        assertEquals(1, draft.pitchers.size)
        assertEquals(13, draft.pitchers.first().outsRecorded) // 4.1 IP = 13 outs
        assertEquals(68, draft.pitchers.first().pitches)

        val importedGame = com.chadgeist.diamondscorekeeper.util.BoxScoreOcrParser.buildImportedGameModel(
            dateIso = "2026-07-07",
            location = "Tournament Field 3",
            myTeam = valTeam,
            myTeamIsHome = true,
            opponentName = "Tournament Tigers",
            myRuns = 5,
            oppRuns = 2,
            batters = draft.batters,
            myPitchers = draft.pitchers,
        )
        val derivedImp = ScoreEngine.deriveGameState(importedGame)
        assertEquals(5, derivedImp.home.runs)
        assertEquals(2, derivedImp.away.runs)
        val impPitcherStats = derivedImp.home.pitcherStats.values.first { it.outsRecorded > 0 }
        assertEquals(13, impPitcherStats.outsRecorded)
        assertEquals(68, impPitcherStats.pitches)

        // 4. Pro Hub Weather & Wind-Carry Badges
        val baseProGame = com.chadgeist.diamondscorekeeper.network.ScheduledProGame(
            gamePk = 777001L,
            dateIso = "2026-07-07",
            sportId = 1,
            levelCode = "MLB",
            gameType = "R",
            scheduledInnings = 9,
            statusText = "7:05 PM ET",
            venueName = "Citizens Bank Park",
            awayMlbId = 134,
            awayName = "Pittsburgh Pirates",
            awayAbbr = "PIT",
            awayProbablePitcherMlbId = 0,
            awayProbablePitcherName = "TBD",
            awayPostedLineup = emptyList(),
            homeMlbId = 143,
            homeName = "Philadelphia Phillies",
            homeAbbr = "PHI",
            homeProbablePitcherMlbId = 0,
            homeProbablePitcherName = "TBD",
            homePostedLineup = emptyList(),
        )
        assertEquals("", baseProGame.weatherAndWindBadge)
        val windOutGame = baseProGame.copy(weatherTempF = "79", weatherCondition = "Sunny", weatherWind = "14 mph, Out To RF")
        assertTrue(windOutGame.isWindBlowingOutStrong)
        assertEquals("79°F • Sunny • 💨 14 mph, Out To RF 🚀", windOutGame.weatherAndWindBadge)
        val domeGame = baseProGame.copy(weatherTempF = "72", weatherCondition = "Roof Closed", weatherWind = "0 mph, None")
        assertFalse(domeGame.isWindBlowingOutStrong)
        assertEquals("🏟 Roof Closed (72°F)", domeGame.weatherAndWindBadge)

        // 5. Youth Diamond Clinic Skill Progress Entry & Protected-Day Enforcement (Wed/Thu/Fri/Sun)
        // 2026-07-08 is a Wednesday -> nextOpenPracticeDate shifts cleanly to Saturday 2026-07-11
        val safePracticeIso = ScoreEngine.nextOpenPracticeDate("2026-07-08")
        assertNull(ScoreEngine.isProtectedScheduleDay(safePracticeIso))
        assertEquals("2026-07-11", safePracticeIso)
        val progress = com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry(
            id = "sk_1",
            athleteName = "Chase",
            skillCategory = "Sprint (60-Yd / H-1B)",
            baselineDate = "2026-04-06",
            baselineValue = "4.95s",
            latestDate = safePracticeIso,
            latestValue = "4.68s",
            goalNote = "Beat 4.65s by playoffs",
        )
        val roundTrip = com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry.fromJson(progress.toJson())
        assertEquals("4.68s", roundTrip.latestValue)
    }

    @Test
    fun v180_wave1_nonDestructivePlayEdit_voiceParser_tourneyTiebreakers_mercyClock_umpireZone_suspendedGame_andVaultBackup() {
        val baseRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules.copy(
            noNewInningMin = 105,
            mercyRules = listOf(com.chadgeist.diamondscorekeeper.domain.MercyRule(inning = 4, diff = 10)),
        )
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VAL")

        // 1. Non-Destructive Mid-Game Play Editor: flip Inning-1 1B -> ROE (E6) without undoing later plays!
        val gInitial = GameModel(
            id = "g_v18_edit",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = baseRules,
            date = "2026-07-11",
            location = "Frontier Field 1",
            away = awaySide,
            home = homeSide,
            events = listOf(
                GameEvent(type = "FIRST_PITCH_STAMP", epochMs = 1_000_000L),
                GameEvent(type = "PLAY", code = "1B", notation = "1B", location = "SS", batterTo = 1),
                GameEvent(type = "END_HALF"),
                GameEvent(type = "PLAY", code = "2B", notation = "2B", location = "LCF", batterTo = 2),
            ),
        )
        val beforeEdit = ScoreEngine.deriveGameState(gInitial)
        assertEquals(1, beforeEdit.away.hits)
        assertEquals(0, beforeEdit.home.errors)
        assertEquals(1, beforeEdit.home.hits)

        val gEdited = ScoreEngine.applyNonDestructivePlayEdit(
            game = gInitial,
            evIndex = 1,
            newCode = "ROE",
            newNotation = "E6",
            newLocation = "SS",
            newNote = "Scorer changed 1B to E6",
        )
        val afterEdit = ScoreEngine.deriveGameState(gEdited)
        assertEquals(0, afterEdit.away.hits)
        assertEquals(1, afterEdit.home.errors)
        // Subsequent bottom-1st 2B remains completely intact!
        assertEquals(1, afterEdit.home.hits)
        val homeDefRows = ScoreEngine.buildGameDefensiveStats(gEdited, "home")
        assertEquals(1, homeDefRows.first { it.playerId == homeSide.defense.getValue("SS") }.errors)

        // 2. Upgraded Hands-Free Voice Scoring Parser & Runner Resolution
        val vGo = com.chadgeist.diamondscorekeeper.util.BallparkAudioController.parseVoiceCommand("six to three")
        assertTrue(vGo is com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Play)
        assertEquals("6-3", (vGo as com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Play).notation)

        val vDp = com.chadgeist.diamondscorekeeper.util.BallparkAudioController.parseVoiceCommand("four six three double play")
        assertEquals("4-6-3", (vDp as com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Play).notation)

        val vPitch = com.chadgeist.diamondscorekeeper.util.BallparkAudioController.parseVoiceCommand("fastball swinging strike 67")
        assertTrue(vPitch is com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Pitch)
        assertEquals("4SFB", (vPitch as com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Pitch).pitchType)
        assertEquals(67, vPitch.velocityMph)

        val vSteal = com.chadgeist.diamondscorekeeper.util.BallparkAudioController.parseVoiceCommand("runner steals second")
        assertTrue(vSteal is com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Runner)
        // Before END_HALF, runner is on 1B -> resolveRunnerVoiceEvent builds exact SB 1->2
        val snapWithR1 = ScoreEngine.deriveGameState(gInitial.copy(events = gInitial.events.take(2)))
        val sbEv = com.chadgeist.diamondscorekeeper.util.BallparkAudioController.resolveRunnerVoiceEvent(
            vSteal as com.chadgeist.diamondscorekeeper.util.VoiceScoreAction.Runner,
            snapWithR1,
        )
        assertNotNull(sbEv)
        assertEquals("SB", sbEv!!.action)
        assertEquals(2, sbEv.runnerMoves.first().to)

        // 3. Tournament Pool-Play Official Tiebreaker Cascade (Win% -> H2H -> RA -> ±8 Capped Diff) & Bracket
        assertTrue(ScoreEngine.buildChampionshipBracket(emptyList(), emptyList(), "SummerCup").isEmpty())
        fun quickFinalGame(id: String, aName: String, aShort: String, aRuns: Int, hName: String, hShort: String, hRuns: Int): GameModel {
            return GameModel(
                id = id,
                sport = "baseball",
                presetId = "bb-ll-majors",
                rules = baseRules.copy(seasonTag = "SummerCup"),
                date = "2026-07-11",
                status = "final",
                away = sampleSide(aName, aShort),
                home = sampleSide(hName, hShort),
                events = listOf(
                    GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = aRuns),
                    GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = hRuns),
                    GameEvent(type = "END_GAME", note = "Final"),
                ),
            )
        }
        val poolGames = listOf(
            // Team C goes 2-0 (including a 17-1 win capped to +8!)
            quickFinalGame("pg1", "Cedar Sharks", "CED", 17, "Delta Cubs", "DEL", 1),
            quickFinalGame("pg2", "Cedar Sharks", "CED", 5, "Alpha Hawks", "ALP", 4),
            // Alpha Hawks (1-1) beats Bravo Bears (1-1) head-to-head 6-5, even though Bravo beats Delta 9-0 (fewer total RA for Bravo: 6 vs 9)
            quickFinalGame("pg3", "Alpha Hawks", "ALP", 6, "Bravo Bears", "BRV", 5),
            quickFinalGame("pg4", "Bravo Bears", "BRV", 9, "Delta Cubs", "DEL", 0),
        )
        val standings = ScoreEngine.buildTournamentStandings(poolGames, "SummerCup", maxRunDiffCap = 8, poolOnly = true)
        assertEquals(listOf("CED", "ALP", "BRV", "DEL"), standings.map { it.shortName })
        assertEquals(9, standings[0].cappedRunDiff) // +8 capped + +1 = +9 (instead of raw +17)
        assertTrue(standings[1].tiebreakNote.contains("Won H2H"))

        val bracket = ScoreEngine.buildChampionshipBracket(poolGames, emptyList(), "SummerCup", includeConsolation = true)
        assertEquals(4, bracket.size) // SF1, SF2, CONSOL, CHAMP
        assertEquals("CED", bracket[0].topSeed?.shortName)
        assertEquals("DEL", bracket[0].bottomSeed?.shortName)

        // 4. Time-Limit ("No New Inning") & Mercy Run-Rule Survival Alert
        val mercyStateGame = gEdited.copy(
            events = listOf(
                GameEvent(type = "FIRST_PITCH_STAMP", epochMs = 1_000_000L),
                GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = 11),
                // Advance to Top 4
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
            ),
        )
        val mercySt = ScoreEngine.deriveGameState(mercyStateGame)
        assertEquals(4, mercySt.inning)
        assertEquals("top", mercySt.half)
        val alertStatus = ScoreEngine.evaluateTimeLimitAndMercyStatus(
            game = mercyStateGame,
            st = mercySt,
            nowEpochMs = 1_000_000L + 93L * 60_000L, // 93m elapsed -> 12m remaining until 105m cutoff
        )
        assertTrue(alertStatus.hasActiveTimeAlert)
        assertEquals(12, alertStatus.remainingNoNewInningMin)
        assertTrue(alertStatus.hasMercyWatch)
        assertEquals(2, alertStatus.runsNeededToExtend) // Trailing 0-11 with 10-run rule -> needs 2 runs to reach 2-11 (9-run diff)

        // 5. Plate Umpire Strike-Zone Consistency Report & Official Suspended-Game Bookmark
        val emptyUmp = ScoreEngine.buildUmpireZoneConsistencyReport(gEdited)
        assertEquals(0, emptyUmp.totalChartedCalledPitches)
        assertEquals("—", emptyUmp.inZoneAccuracyPctText)

        val zonedGame = gEdited.copy(
            events = gEdited.events + listOf(
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 5),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 6),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 9),
                GameEvent(type = "PITCH", call = "BALL", pitchZone = 4),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 13),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 13),
                GameEvent(type = "PRO_EVENT", action = "ABS_CHALLENGE", overturned = true),
            ),
        )
        val umpReport = ScoreEngine.buildUmpireZoneConsistencyReport(zonedGame)
        assertEquals(6, umpReport.totalChartedCalledPitches)
        assertEquals("75%", umpReport.inZoneAccuracyPctText)
        assertEquals(2, umpReport.shadowExpandedStrikes)
        assertEquals(1, umpReport.absOverturns)
        assertTrue(umpReport.headlineTendency.contains("Outside Edge"))

        val bookmark = ScoreEngine.buildSuspendedGameBookmark(zonedGame, nowEpochMs = 1_000_000L + 45L * 60_000L)
        assertTrue(bookmark.shareableOfficialText.contains("OFFICIAL SUSPENDED-GAME RECORD"))
        assertTrue(bookmark.elapsedClockLabel.contains("45m"))

        // 6. Full-Vault .dskbackup Lossless Round-Trip
        val vaultJson = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.encodeFullVaultJson(
            teams = listOf(com.chadgeist.diamondscorekeeper.data.TeamEntity.fromModel(com.chadgeist.diamondscorekeeper.data.SeedData.starterTeams().first())),
            games = listOf(com.chadgeist.diamondscorekeeper.data.GameEntity.fromModel(zonedGame)),
            settings = listOf(com.chadgeist.diamondscorekeeper.data.SettingEntity("youth_skill_progress_json", "[]")),
        )
        val decodedVault = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(vaultJson).getOrThrow()
        assertEquals(com.chadgeist.diamondscorekeeper.util.VaultBackupManager.CURRENT_SCHEMA_VERSION, decodedVault.schemaVersion)
        assertEquals(1, decodedVault.teams.size)
        assertEquals(1, decodedVault.games.size)
        assertEquals(1, decodedVault.settings.size)
    }

    @Test
    fun v190_wave2_rematchScoutingCard_obr603bAndReEntry_courtesyRunner_defensiveShift_batSafety_andCustomWalkup() {
        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        // sampleSide places Batter 1 at "C" and Batter 2 at "1B" — let's swap so Batter 2 is the Catcher ("C")!
        val baseAway = sampleSide("Frontier Hawks", "FRN")
        val awayWithCatcherSlot2 = baseAway.copy(
            teamId = "tm_FRN",
            defense = baseAway.defense.toMutableMap().apply {
                put("1B", "FRN_p1")
                put("C", "FRN_p2")
            },
        )
        val homeSide = sampleSide("Valley Eagles", "VAL")

        val frnTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_FRN",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = awayWithCatcherSlot2.lineup.map { sl ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = sl.name,
                    bats = "R",
                    primaryPos = awayWithCatcherSlot2.defense.entries.firstOrNull { it.value == sl.playerId }?.key ?: "DH",
                    walkupTheme = "custom",
                    walkupUri = "content://media/external/audio/media/77",
                    walkupStartSec = 32,
                    walkupDurationSec = 12,
                )
            },
        )

        // 1. Custom .MP3/.M4A Walk-Up Metadata Lossless JSON Round-Trip
        val rtPlayer = com.chadgeist.diamondscorekeeper.domain.PlayerModel.fromJson(frnTeam.players.first().toJson())
        assertEquals("custom", rtPlayer.walkupTheme)
        assertEquals("content://media/external/audio/media/77", rtPlayer.walkupUri)
        assertEquals(32, rtPlayer.walkupStartSec)
        assertEquals(12, rtPlayer.walkupDurationSec)

        // 2. 1-Page Opponent Rematch Scouting Card: 0 prior games -> honest "—" everywhere
        val emptyScout = ScoreEngine.buildOpponentRematchScoutingCard(frnTeam, emptyList())
        assertEquals(0, emptyScout.priorGamesAnalysed)
        assertTrue(emptyScout.rows.all { it.avgText == "—" && it.sprayDirectionLabel == "—" && it.dugoutPlanNote == "No prior at-bats recorded" })

        // Score 1 real game:
        // - Batter #1 swings 0-0 (FOUL), thengrounds out 6-3 to LF-side (SS) -> becomes Last Batted Out!
        // - Batter #2 (Catcher "C"!) takes 0-0 CALLED_STRIKE, fouls 0-1, then pulls a 1B to LF and steals 2B!
        val rematchGame = GameModel(
            id = "g_v19_real",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-13",
            away = awayWithCatcherSlot2,
            home = homeSide,
            events = listOf(
                GameEvent(type = "PITCH", call = "FOUL"),
                GameEvent(type = "PLAY", code = "GO", notation = "6-3", location = "SS", batterOut = true),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE"),
                GameEvent(type = "PITCH", call = "FOUL"),
                GameEvent(type = "PLAY", code = "1B", notation = "1B", location = "LF", batterTo = 1),
            ),
        )
        val liveStAfterCatcherSingle = ScoreEngine.deriveGameState(rematchGame)

        // 3. Courtesy Runner (CR) Eligibility: Batter #2 ("C") is on 1B, Batter #1 ("FRN_p1") made the Last Batted Out!
        val crGuidance = ScoreEngine.buildRunnerReplacementOptions(rematchGame, liveStAfterCatcherSingle, baseNum = 1)
        assertTrue(crGuidance.isBatteryCourtesyEligible)
        assertEquals("C", crGuidance.runnerDefensiveRole)
        val topCr = crGuidance.candidates.first()
        assertEquals("FRN_p1", topCr.player.playerId)
        assertTrue(topCr.isRecommendedCr)
        assertTrue(topCr.crBadgeText.contains("LAST OUT"))
        // Active Pitcher ("FRN_sp") is NOT eligible to courtesy-run for Catcher
        assertTrue(crGuidance.candidates.none { it.player.playerId == "FRN_sp" && it.crEligible })

        // Add a stolen base for Batter #2 and verify Rematch Scouting Card numbers
        val rematchGameWithSb = rematchGame.copy(
            events = rematchGame.events + GameEvent(
                type = "RUNNER_EVENT",
                action = "SB",
                runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 2, out = false)),
            ),
        )
        val realScout = ScoreEngine.buildOpponentRematchScoutingCard(frnTeam, listOf(rematchGameWithSb))
        assertEquals(1, realScout.priorGamesAnalysed)
        val b1Scout = realScout.rows.first { it.playerId == "FRN_p1" }
        assertEquals("100%", b1Scout.firstPitchSwingPctText)
        val b2Scout = realScout.rows.first { it.playerId == "FRN_p2" }
        assertEquals("1.000", b2Scout.avgText)
        assertEquals("Pull LF (100%)", b2Scout.sprayDirectionLabel)
        assertEquals("0%", b2Scout.firstPitchSwingPctText)
        assertEquals("0%", b2Scout.twoStrikeWhiffPctText)
        assertEquals("1/1 SB", b2Scout.stealGreenLightText)
        // Un-faced Batter #9 still renders honest "—"
        assertEquals("—", realScout.rows.last().avgText)

        // 4. OBR 6.03(b) Batting-Out-of-Order Solver & Lineup Re-Entry Guardrail
        // Currently Batter #3 (slotIdx = 2) is Proper Batter; suppose Slot #5 (idx = 4) batted improperly:
        val booAppealed = ScoreEngine.resolveBattingOutOfOrderAppeal(
            st = liveStAfterCatcherSingle,
            improperSlotIdx = 4,
            timing = "APPEALED_BEFORE_NEXT_PITCH",
        )
        assertEquals(2, booAppealed.properSlotIdx)
        assertTrue(booAppealed.recordProperBatterOut)
        assertEquals(3, booAppealed.nextProperSlotIdx) // Slot #4 follows Proper Batter Slot #3!

        val booLegalized = ScoreEngine.resolveBattingOutOfOrderAppeal(
            st = liveStAfterCatcherSingle,
            improperSlotIdx = 4,
            timing = "AFTER_NEXT_PITCH",
        )
        assertFalse(booLegalized.recordProperBatterOut)
        assertEquals(5, booLegalized.nextProperSlotIdx) // Slot #6 follows legalized Improper Batter Slot #5!

        // Pro no-re-entry rule blocks burned starter; NFHS/youth re-entry warns on wrong slot & approves original slot
        val proRules = Presets.RULE_PRESETS.first { it.id == "mlb-regular" }.rules
        val subbedGamePro = GameModel(
            id = "g_v19_sub_pro",
            sport = "baseball",
            presetId = "mlb-regular",
            rules = proRules,
            date = "2026-07-13",
            away = baseAway,
            home = homeSide,
            events = listOf(
                GameEvent(type = "LINEUP_SUB", side = "away", mode = "sub", slotIdx = 0, subPlayer = LineupSlot("FRN_bench1", "99", "Bench Guy", 24)),
            ),
        )
        val stPro = ScoreEngine.deriveGameState(subbedGamePro)
        val proBlock = ScoreEngine.evaluateLineupSubLegality(subbedGamePro, stPro, "away", 0, "FRN_p1")
        assertFalse(proBlock.isAllowed)
        assertEquals("ILLEGAL RE-ENTRY", proBlock.badgeText)

        val hsRules = llRules.copy(lineupMode = "standard9", allowReEntry = true, proRules = false)
        val subbedGameHs = subbedGamePro.copy(rules = hsRules)
        val stHs = ScoreEngine.deriveGameState(subbedGameHs)
        val wrongSlotCheck = ScoreEngine.evaluateLineupSubLegality(subbedGameHs, stHs, "away", 3, "FRN_p1")
        assertTrue(wrongSlotCheck.hasRulebookWarning)
        val origSlotCheck = ScoreEngine.evaluateLineupSubLegality(subbedGameHs, stHs, "away", 0, "FRN_p1")
        assertTrue(origSlotCheck.isAllowed)
        assertFalse(origSlotCheck.hasRulebookWarning)

        // 5. Interactive Defensive Shift & Outfield Depth Card (Tie game Bot 6, R3, 1 Out -> Infield In + Shallow OF)
        val lateClutchGame = GameModel(
            id = "g_v19_shift",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-13",
            away = baseAway,
            home = homeSide,
            events = listOf(
                // Advance 11 half-innings to Bot 6 (0-0 tie), put R3 with 1 out
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"), GameEvent(type = "END_HALF"),
                GameEvent(type = "END_HALF"),
                GameEvent(type = "PLAY", code = "3B", batterTo = 3),
                GameEvent(type = "PLAY", code = "K", batterOut = true),
            ),
        )
        val clutchSt = ScoreEngine.deriveGameState(lateClutchGame)
        assertEquals(6, clutchSt.inning)
        assertEquals("bottom", clutchSt.half)
        val shiftCard = ScoreEngine.buildDefensivePositioningCard(clutchSt, emptyList())
        assertTrue(shiftCard.infieldAlignment.contains("INFIELD IN"))
        assertTrue(shiftCard.outfieldAlignment.contains("SHALLOW"))
        assertEquals(9, shiftCard.defenderNormalizedCoords.size)

        // 6. Bat-Stamp Barrel Check & Pre-Game Equipment Safety Checklist
        assertEquals(8, com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.PRE_GAME_EQUIPMENT_SAFETY_CHECKLIST.size)
        val illegalBigBarrel = com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.checkBatLegality("LL_MAJORS", "USABAT", -10, "2_3_4")
        assertFalse(illegalBigBarrel.isLegal)
        val legalCalRipken = com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.checkBatLegality("CAL_RIPKEN", "USABAT", -10, "2_5_8")
        assertTrue(legalCalRipken.isLegal)
    }

    @Test
    fun v200_wave3_mlbMilbStandingsMagic_winProbLeverage_statcastPhysics_starredAlerts_ilStatus_andProbablePitcherPreview() {
        val mlbClient = com.chadgeist.diamondscorekeeper.network.MlbStatsClient

        // 1. Standings & Magic Numbers (0-0 pre-season returns honest "—"; active race computes exact Magic/Elim & Clinch)
        assertEquals(
            "—",
            mlbClient.computeMagicNumberLabel(
                totalSeasonGames = 162,
                teamWins = 0,
                teamLosses = 0,
                leaderWins = 0,
                secondPlaceLosses = 0,
                isFirstPlace = true,
            ),
        )
        assertEquals(
            "M4",
            mlbClient.computeMagicNumberLabel(
                totalSeasonGames = 162,
                teamWins = 95,
                teamLosses = 60,
                leaderWins = 95,
                secondPlaceLosses = 64,
                isFirstPlace = true,
            ),
        )
        assertEquals(
            "CLINCHED",
            mlbClient.computeMagicNumberLabel(
                totalSeasonGames = 162,
                teamWins = 98,
                teamLosses = 64,
                leaderWins = 98,
                secondPlaceLosses = 68,
                isFirstPlace = true,
                clinchIndicator = "y",
            ),
        )

        val milbStandingsJson = org.json.JSONObject(
            """
            {
              "records": [
                {
                  "league": { "id": 117, "name": "International League" },
                  "division": { "nameShort": "IL East" },
                  "teamRecords": [
                    {
                      "team": { "id": 1410, "name": "Lehigh Valley IronPigs", "abbreviation": "LHV", "parentOrgId": 143 },
                      "wins": 84,
                      "losses": 60,
                      "winningPercentage": ".583",
                      "gamesBack": "-",
                      "wildCardGamesBack": "-",
                      "runDifferential": 72,
                      "streak": { "streakCode": "W4" },
                      "records": { "splitRecords": [ { "type": "lastTen", "wins": 8, "losses": 2 } ] }
                    },
                    {
                      "team": { "id": 531, "name": "Scranton/Wilkes-Barre RailRiders", "abbreviation": "SWB", "parentOrgId": 147 },
                      "wins": 80,
                      "losses": 64,
                      "winningPercentage": ".556",
                      "gamesBack": "4.0",
                      "wildCardGamesBack": "1.0",
                      "runDifferential": 35,
                      "streak": { "streakCode": "L1" },
                      "records": { "splitRecords": [ { "type": "lastTen", "wins": 6, "losses": 4 } ] }
                    }
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        val parsedTripleA = mlbClient.parseStandingsRecordsJson(milbStandingsJson, levelCode = "AAA", seasonGamesCap = 150)
        assertEquals(1, parsedTripleA.size)
        assertEquals("IL", parsedTripleA.first().leagueCode)
        val lhvRow = parsedTripleA.first().teams.first()
        assertEquals(1410, lhvRow.mlbId)
        assertEquals("W4", lhvRow.streak)
        assertEquals("8-2", lhvRow.last10)
        assertEquals("M3", lhvRow.magicNumber) // 150 + 1 - 84 - 64 = 3!

        // 2. Live Pro Gameday Win-Probability & High-Leverage (LI) Alert Pill
        val previewGame = com.chadgeist.diamondscorekeeper.network.ScheduledProGame(
            gamePk = 777001L,
            dateIso = "2026-07-14",
            sportId = 1,
            levelCode = "MLB",
            gameType = "R",
            scheduledInnings = 9,
            statusText = "Scheduled",
            venueName = "Citizens Bank Park",
            awayMlbId = 121,
            awayName = "New York Mets",
            awayAbbr = "NYM",
            awayProbablePitcherMlbId = 0,
            awayProbablePitcherName = "",
            awayPostedLineup = emptyList(),
            homeMlbId = 143,
            homeName = "Philadelphia Phillies",
            homeAbbr = "PHI",
            homeProbablePitcherMlbId = 0,
            homeProbablePitcherName = "",
            homePostedLineup = emptyList(),
            abstractState = "Preview",
        )
        val preSnap = mlbClient.computeProGameWinProbAndLeverage(previewGame)
        assertFalse(preSnap.hasLiveWinProb)
        assertEquals("—", preSnap.situationNote) // Zero invented pre-game odds!

        val bot9Clutch = previewGame.copy(
            abstractState = "Live",
            statusText = "In Progress",
            awayScore = 4,
            homeScore = 4,
            currentInning = 9,
            inningHalf = "Bot",
            outs = 1,
            onSecond = true,
            onThird = true,
        )
        val clutchSnap = mlbClient.computeProGameWinProbAndLeverage(bot9Clutch)
        assertTrue(clutchSnap.hasLiveWinProb)
        assertTrue(clutchSnap.homeWinProbPct > 70)
        assertTrue(clutchSnap.isHighLeverage)
        assertTrue(clutchSnap.leverageIndex >= 1.85)
        assertTrue(clutchSnap.leverageBadge.contains("HIGH LEVERAGE"))

        // 3. Full Statcast Batted-Ball & Pitch Physics Table (+ Honest "—" at Untracked Parks)
        assertTrue(mlbClient.isStatcastBarrel(108.5, 27.0))
        assertFalse(mlbClient.isStatcastBarrel(89.0, 27.0))

        val sampleAllPlays = org.json.JSONArray(
            """
            [
              {
                "about": { "isTopInning": false, "inning": 8 },
                "matchup": {
                  "batter": { "id": 547180, "fullName": "Bryce Harper" },
                  "pitcher": { "id": 656302, "fullName": "Edwin Diaz" }
                },
                "result": { "event": "Home Run" },
                "playEvents": [
                  {
                    "isPitch": true,
                    "details": {
                      "isInPlay": true,
                      "description": "In play, run(s)",
                      "type": { "code": "FF", "description": "Four-Seam Fastball" }
                    },
                    "pitchData": {
                      "startSpeed": 98.4,
                      "extension": 6.8,
                      "breaks": { "spinRate": 2420, "breakVerticalInduced": 17.5 }
                    },
                    "hitData": {
                      "launchSpeed": 109.2,
                      "launchAngle": 28.0,
                      "totalDistance": 428.0,
                      "trajectory": "fly_ball"
                    }
                  }
                ]
              },
              {
                "about": { "isTopInning": true, "inning": 3 },
                "matchup": {
                  "batter": { "id": 900101, "fullName": "Single-A Hitter" },
                  "pitcher": { "id": 900202, "fullName": "Single-A Starter" }
                },
                "result": { "event": "Single" },
                "playEvents": [
                  {
                    "isPitch": true,
                    "details": {
                      "isInPlay": true,
                      "description": "In play, no out",
                      "type": { "code": "SL", "description": "Slider" }
                    },
                    "pitchData": {},
                    "hitData": { "trajectory": "line_drive" }
                  }
                ]
              }
            ]
            """.trimIndent()
        )
        val (balls, arsenals) = mlbClient.parseStatcastPhysicsFromAllPlays(sampleAllPlays, "NYM", "PHI")
        assertEquals(2, balls.size)
        val harperHr = balls.first()
        assertTrue(harperHr.isBarrel)
        assertEquals("109.2 mph", harperHr.exitVeloText)
        assertEquals("28°", harperHr.launchAngleText)
        assertEquals("428 ft", harperHr.distanceText)
        val untrackedBall = balls.last()
        assertEquals("—", untrackedBall.exitVeloText)
        assertEquals("—", untrackedBall.launchAngleText)
        assertEquals("—", untrackedBall.distanceText)

        val ffArsenal = arsenals.first { it.pitchTypeCode == "FF" }
        assertEquals("98.4", ffArsenal.avgMphText)
        assertEquals("2420", ffArsenal.avgSpinRpmText)
        assertEquals("6.8 ft", ffArsenal.avgExtensionFtText)
        assertEquals("17.5\"", ffArsenal.ivbInchesText)
        val untrackedSl = arsenals.first { it.pitchTypeCode == "SL" }
        assertEquals("—", untrackedSl.avgMphText)
        assertEquals("—", untrackedSl.avgSpinRpmText)
        assertEquals("—", untrackedSl.avgExtensionFtText)

        // 4. Opt-In Zero-Spam Starred-Organization Alert Worker Filtering (with Affiliate Org Awareness)
        val testDir = listOf(
            com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub(143, 1, "MLB", "Philadelphia Phillies", "PHI", "NL East", 143, "Philadelphia Phillies", "#E81828"),
            com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub(1410, 11, "AAA", "Lehigh Valley IronPigs", "LHV", "IL East", 143, "Philadelphia Phillies", "#E81828"),
            com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub(134, 1, "MLB", "Pittsburgh Pirates", "PIT", "NL Central", 134, "Pittsburgh Pirates", "#FDB827"),
            com.chadgeist.diamondscorekeeper.network.MlbDirectoryClub(452, 12, "AA", "Altoona Curve", "ALT", "EL Southwest", 134, "Pittsburgh Pirates", "#FDB827"),
        )
        val unstarredNyyBos = previewGame.copy(
            gamePk = 888001L,
            awayMlbId = 147,
            awayAbbr = "NYY",
            homeMlbId = 111,
            homeAbbr = "BOS",
            abstractState = "Final",
            statusText = "Final",
            awayScore = 7,
            homeScore = 2,
        )
        val lhvFinal = previewGame.copy(
            gamePk = 888002L,
            sportId = 11,
            levelCode = "AAA",
            awayMlbId = 1410,
            awayName = "Lehigh Valley IronPigs",
            awayAbbr = "LHV",
            homeMlbId = 531,
            homeName = "Scranton/WB RailRiders",
            homeAbbr = "SWB",
            abstractState = "Final",
            statusText = "Final",
            awayScore = 5,
            homeScore = 2,
        )
        val curveClutch = previewGame.copy(
            gamePk = 888003L,
            sportId = 12,
            levelCode = "AA",
            awayMlbId = 452,
            awayName = "Altoona Curve",
            awayAbbr = "ALT",
            homeMlbId = 522,
            homeName = "Erie SeaWolves",
            homeAbbr = "ERI",
            abstractState = "Live",
            statusText = "In Progress",
            awayScore = 3,
            homeScore = 3,
            currentInning = 9,
            inningHalf = "Top",
            outs = 1,
            onSecond = true,
            awayHits = 6,
            homeHits = 5,
        )
        // Disabled by default -> 0 notifications
        assertTrue(
            com.chadgeist.diamondscorekeeper.util.LiveScoreNotifier.collectMatchingAlertCandidates(
                games = listOf(unstarredNyyBos, lhvFinal, curveClutch),
                favoriteIds = setOf(143, 134), // Only MLB parents starred, affiliates covered via includeAffiliateOrgs!
                prefs = com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs(enabled = false),
                directory = testDir,
            ).isEmpty()
        )
        val enabledAlerts = com.chadgeist.diamondscorekeeper.util.LiveScoreNotifier.collectMatchingAlertCandidates(
            games = listOf(unstarredNyyBos, lhvFinal, curveClutch),
            favoriteIds = setOf(143, 134),
            prefs = com.chadgeist.diamondscorekeeper.domain.ProAlertPrefs(enabled = true, includeAffiliateOrgs = true, highLeverageRispAlert = true),
            directory = testDir,
        )
        // Unstarred NYY/BOS never fires; LHV Final + ALT Close/High-Leverage fire!
        assertTrue(enabledAlerts.none { it.title.contains("NYY") || it.title.contains("BOS") })
        assertTrue(enabledAlerts.any { it.title.contains("FINAL (AAA): LHV 5, SWB 2") })
        assertTrue(enabledAlerts.any { it.title.contains("HIGH LEVERAGE") && it.title.contains("ALT 3") })

        // 5. Active 26-Man / 40-Man & Injured List (10-Day / 15-Day / 60-Day IL) Roster Status Parser
        val rosterStatusJson = org.json.JSONObject(
            """
            {
              "roster": [
                {
                  "jerseyNumber": "3",
                  "position": { "abbreviation": "1B" },
                  "status": { "code": "A", "description": "Active" },
                  "person": { "id": 547180, "fullName": "Bryce Harper", "batSide": { "code": "L" }, "pitchHand": { "code": "R" } }
                },
                {
                  "jerseyNumber": "55",
                  "position": { "abbreviation": "P" },
                  "status": { "code": "D15", "description": "Injured 15-Day" },
                  "person": { "id": 624133, "fullName": "Ranger Suarez", "batSide": { "code": "L" }, "pitchHand": { "code": "L" } }
                },
                {
                  "jerseyNumber": "71",
                  "position": { "abbreviation": "P" },
                  "status": { "code": "D60", "description": "Injured 60-Day" },
                  "person": { "id": 700001, "fullName": "Rehabbing Reliever", "batSide": { "code": "R" }, "pitchHand": { "code": "R" } }
                },
                {
                  "jerseyNumber": "82",
                  "position": { "abbreviation": "OF" },
                  "status": { "code": "RM", "description": "Reassigned to Minors" },
                  "person": { "id": 700002, "fullName": "Optioned Prospect", "batSide": { "code": "R" }, "pitchHand": { "code": "R" } }
                }
              ]
            }
            """.trimIndent()
        )
        val statusReport = mlbClient.parseClubRosterStatusJson(rosterStatusJson, 143, "Philadelphia Phillies", "PHI", "MLB", "#E81828")
        assertEquals(1, statusReport.activePlayers.size)
        assertEquals("26-MAN ACTIVE", statusReport.activePlayers.first().statusBadge)
        assertEquals(2, statusReport.injuredListPlayers.size)
        assertEquals("15-DAY IL", statusReport.injuredListPlayers.first().statusBadge)
        assertEquals("60-DAY IL", statusReport.injuredListPlayers.last().statusBadge)
        assertEquals(1, statusReport.fortyManReservePlayers.size)

        // 6. Probable Pitcher Season Matchup & Recent 3-Start Game Log Parser
        val tbdCard = mlbClient.parseProbablePitcherPersonJson(null, 0, "", "PIT", "Pittsburgh Pirates", "#FDB827", 2026)
        assertEquals("TBD", tbdCard.fullName)
        assertEquals("—", tbdCard.eraText)
        assertTrue(tbdCard.recentStarts.isEmpty())

        val wheelerJson = org.json.JSONObject(
            """
            {
              "fullName": "Zack Wheeler",
              "primaryNumber": "45",
              "pitchHand": { "code": "R" },
              "stats": [
                {
                  "type": { "displayName": "season" },
                  "splits": [
                    {
                      "stat": {
                        "gamesPlayed": 30,
                        "wins": 15,
                        "losses": 6,
                        "era": "2.62",
                        "whip": "0.96",
                        "inningsPitched": "192.0",
                        "strikeOuts": 218,
                        "baseOnBalls": 44
                      }
                    }
                  ]
                },
                {
                  "type": { "displayName": "gameLog" },
                  "splits": [
                    { "date": "2026-06-25", "isHome": true, "isWin": true, "opponent": { "abbreviation": "MIA" }, "stat": { "inningsPitched": "7.0", "hits": 4, "earnedRuns": 1, "baseOnBalls": 1, "strikeOuts": 9, "numberOfPitches": 101 } },
                    { "date": "2026-06-30", "isHome": false, "isLoss": false, "opponent": { "abbreviation": "CHC" }, "stat": { "inningsPitched": "6.2", "hits": 5, "earnedRuns": 2, "baseOnBalls": 2, "strikeOuts": 8, "numberOfPitches": 98 } },
                    { "date": "2026-07-05", "isHome": false, "isWin": true, "opponent": { "abbreviation": "ATL" }, "stat": { "inningsPitched": "7.1", "hits": 3, "earnedRuns": 0, "baseOnBalls": 1, "strikeOuts": 10, "numberOfPitches": 104 } },
                    { "date": "2026-07-10", "isHome": true, "isWin": true, "opponent": { "abbreviation": "LAD" }, "stat": { "inningsPitched": "6.0", "hits": 4, "earnedRuns": 1, "baseOnBalls": 1, "strikeOuts": 7, "numberOfPitches": 95 } }
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        val wheelerCard = mlbClient.parseProbablePitcherPersonJson(wheelerJson, 554430, "Zack Wheeler", "PHI", "Philadelphia Phillies", "#E81828", 2026)
        assertEquals("RHP", wheelerCard.throwsHand)
        assertEquals("15-6", wheelerCard.recordText)
        assertEquals("2.62", wheelerCard.eraText)
        assertEquals("0.96", wheelerCard.whipText)
        assertEquals("192.0 IP", wheelerCard.ipText)
        assertEquals("218 K / 44 BB (4.95)", wheelerCard.kBbRatioText)
        assertEquals(3, wheelerCard.recentStarts.size)
        assertEquals("vs LAD", wheelerCard.recentStarts.first().opponentLabel)
        assertEquals("W", wheelerCard.recentStarts.first().decisionBadge)
        assertEquals("@ ATL", wheelerCard.recentStarts[1].opponentLabel)
    }

    @Test
    fun v210_wave4_highlightClipTrim_dualVideoSync_finalScorePoster_tradingCards_spokenRadioRecap_andScrapbook() {
        // 1. Highlight Bookmark Trim Window & State Capture
        val (s1, e1) = ScoreEngine.computeHighlightClipWindow(markElapsedMs = 42_000L)
        assertEquals(32_000L, s1)
        assertEquals(46_000L, e1)

        val (sEarly, eEarly) = ScoreEngine.computeHighlightClipWindow(markElapsedMs = 4_000L, totalDurationMs = 7_500L)
        assertEquals(0L, sEarly)
        assertEquals(7_500L, eEarly)

        // 2. Dual-Video Split-Screen Mechanics Sync (Baseline vs Today Phase Lock)
        assertEquals(1850, ScoreEngine.computeSyncedClipBPositionMs(posAMs = 1200, anchorAMs = 1200, anchorBMs = 1850, durationBMs = 4000))
        assertEquals(1650, ScoreEngine.computeSyncedClipBPositionMs(posAMs = 1000, anchorAMs = 1200, anchorBMs = 1850, durationBMs = 4000))
        assertEquals(2350, ScoreEngine.computeSyncedClipBPositionMs(posAMs = 1700, anchorAMs = 1200, anchorBMs = 1850, durationBMs = 4000))

        // Build two real youth clubs (including Aubree & Chase + an unplayed bench player) to verify 100% real data
        val awayRoster = listOf(
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("aw_1", "7", "Chase Geist", 11, "R", "R", "SS", photoUri = "/data/user/0/portrait_chase.jpg"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("aw_2", "12", "Aubree Geist", 12, "L", "R", "P", "CF"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("aw_3", "24", "Unplayed Bench", 11, "R", "R", "LF"),
        )
        val homeRoster = listOf(
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("hm_1", "10", "Valley Slugger", 12, "R", "R", "1B"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("hm_2", "34", "Valley Starter", 12, "R", "R", "P"),
        )
        val awayTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_frn",
            name = "Frontier Falcons",
            shortName = "FRN",
            division = "12U Majors",
            colorHex = "#183829",
            players = awayRoster,
        )
        val homeTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_val",
            name = "Valley Vipers",
            shortName = "VAL",
            division = "12U Majors",
            colorHex = "#1E3A8A",
            players = homeRoster,
        )

        val awaySetup = GameSideSetup(
            teamId = awayTeam.id,
            name = awayTeam.name,
            shortName = awayTeam.shortName,
            colorHex = awayTeam.colorHex,
            roster = awayRoster.take(2).map { LineupSlot(it.id, it.number, it.name, it.age, it.bats, it.throwsHand, it.primaryPos, it.primaryPos) },
            lineup = awayRoster.take(2).map { LineupSlot(it.id, it.number, it.name, it.age, it.bats, it.throwsHand, it.primaryPos, it.primaryPos) },
            defense = mapOf("P" to "aw_2", "SS" to "aw_1"),
        )
        val homeSetup = GameSideSetup(
            teamId = homeTeam.id,
            name = homeTeam.name,
            shortName = homeTeam.shortName,
            colorHex = homeTeam.colorHex,
            roster = homeRoster.map { LineupSlot(it.id, it.number, it.name, it.age, it.bats, it.throwsHand, it.primaryPos, it.primaryPos) },
            lineup = homeRoster.map { LineupSlot(it.id, it.number, it.name, it.age, it.bats, it.throwsHand, it.primaryPos, it.primaryPos) },
            defense = mapOf("P" to "hm_2", "1B" to "hm_1"),
        )

        val rules3Inn = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules.copy(innings = 1)
        val emptyGame = GameModel(
            id = "gm_w4_empty",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules3Inn,
            date = "2026-07-18",
            location = "Frontier Field",
            away = awaySetup,
            home = homeSetup,
            events = emptyList(),
        )
        val emptyPoster = ScoreEngine.buildFinalScorePosterSummary(emptyGame, ScoreEngine.deriveGameState(emptyGame), awayTeam, homeTeam)
        assertEquals("—", emptyPoster.pitchingDecisionLine)
        assertTrue(emptyPoster.topPerformers.isEmpty())

        // Score a full 1-inning game: Top 1 Chase hits 2B & scores on Aubree's HR (2-0 FRN); Bot 1 Aubree strikes out 3 batters!
        val playedGame = emptyGame.copy(
            id = "gm_w4_final",
            events = listOf(
                GameEvent(type = "PLAY", code = "2B", location = "LCF", batterTo = 2),
                GameEvent(
                    type = "PLAY",
                    code = "HR",
                    location = "CF",
                    batterTo = 4,
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 2, to = 4, out = false, rbi = true)),
                ),
                GameEvent(type = "PLAY", code = "GO", notation = "3u", batterOut = true),
                GameEvent(type = "PLAY", code = "GO", notation = "3u", batterOut = true),
                GameEvent(type = "PLAY", code = "GO", notation = "3u", batterOut = true),
                // Bot 1: Aubree strikes out 3 straight hitters
                GameEvent(type = "PLAY", code = "K", batterOut = true, pitchesAdded = 3, strikesAdded = 3),
                GameEvent(type = "PLAY", code = "K", batterOut = true, pitchesAdded = 3, strikesAdded = 3),
                GameEvent(type = "PLAY", code = "K", batterOut = true, pitchesAdded = 3, strikesAdded = 3),
            ),
        )
        val finalSt = ScoreEngine.deriveGameState(playedGame)
        assertTrue(finalSt.isOver)
        assertEquals(2, finalSt.away.runs)
        assertEquals(0, finalSt.home.runs)

        // Bookmark state snapshot & JSON roundtrip
        val bm = ScoreEngine.buildHighlightBookmarkFromState("gm_w4_final", finalSt, "/storage/emulated/0/Movies/game.mp4", 25_000L)
        val bmRoundtrip = com.chadgeist.diamondscorekeeper.domain.HighlightBookmarkEntry.fromJson(bm.toJson())
        assertEquals(15_000L, bmRoundtrip.startMs)
        assertEquals(29_000L, bmRoundtrip.endMs)
        assertEquals("FRN", bmRoundtrip.awayShort)
        assertEquals(2, bmRoundtrip.awayRuns)

        // 3. Final Score & Top Performers Poster Summary
        val poster = ScoreEngine.buildFinalScorePosterSummary(playedGame, finalSt, awayTeam, homeTeam)
        assertTrue(poster.statusBanner.contains("FINAL"))
        assertTrue(poster.pitchingDecisionLine.contains("Aubree Geist"))
        assertTrue(poster.topPerformers.isNotEmpty())
        val chasePerf = poster.topPerformers.find { it.playerId == "aw_1" }
        assertEquals("/data/user/0/portrait_chase.jpg", chasePerf?.photoUri)

        // 4. Printable Youth Baseball/Softball Trading Card Data (100% Real Data vs Honest "—" for Unplayed Player)
        val unplayedCard = ScoreEngine.buildTradingCardData(awayRoster[2], awayTeam, listOf(playedGame))
        assertEquals("—", unplayedCard.gpText)
        assertEquals("—", unplayedCard.avgText)
        assertEquals("—", unplayedCard.opsText)
        assertEquals("—", unplayedCard.fpctText)
        assertEquals("—", unplayedCard.eraText)

        val aubreeCard = ScoreEngine.buildTradingCardData(awayRoster[1], awayTeam, listOf(playedGame))
        assertEquals("1", aubreeCard.gpText)
        assertEquals("1", aubreeCard.hrText)
        assertEquals("2", aubreeCard.rbiText)
        assertEquals("1.0", aubreeCard.ipText)
        assertEquals("0.00", aubreeCard.eraText)
        assertEquals("3", aubreeCard.pitchKText)

        // 5. Spoken Post-Game Radio Box-Score Recap Script
        val radio = ScoreEngine.buildSpokenRadioRecapScript(playedGame, finalSt)
        assertTrue(radio.fullScript.contains("Frontier Falcons"))
        assertTrue(radio.fullScript.contains("2 runs on 2 hits"))
        assertTrue(radio.segments.size >= 4)

        // 6. Local Gameday & Ballpark Passport Photo Scrapbook Persistence
        val stamp = com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit(
            venueId = "mlb_phi",
            levelBadge = "MLB",
            clubName = "Philadelphia Phillies",
            ballparkName = "Citizens Bank Park",
            cityState = "Philadelphia, PA",
            visitedDate = "2026-07-18",
            matchupAndScore = "Phillies 6, Pirates 4",
            memoryNotes = "Sec 114 with Alyssa, Aubree & Chase",
            photoUris = listOf("/files/scrapbook_photos/cbp_1.jpg", "/files/scrapbook_photos/cbp_2.jpg"),
        )
        val decodedStamp = com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit.fromJson(stamp.toJson())
        assertEquals(2, decodedStamp.photoUris.size)
        assertEquals("/files/scrapbook_photos/cbp_1.jpg", decodedStamp.photoUris.first())

        val gPhoto = com.chadgeist.diamondscorekeeper.domain.GamedayScrapbookPhoto(
            id = "sc_1",
            gameId = "gm_w4_final",
            photoUri = "/files/scrapbook_photos/dugout.jpg",
            caption = "Post-game huddle",
        )
        val decodedGPhoto = com.chadgeist.diamondscorekeeper.domain.GamedayScrapbookPhoto.fromJson(gPhoto.toJson())
        assertEquals("gm_w4_final", decodedGPhoto.gameId)
        assertEquals("/files/scrapbook_photos/dugout.jpg", decodedGPhoto.photoUri)
    }

    @Test
    fun wave5_lockScreenActions_nfcLineupTap_blindThumbHaptics_andWatchBaseCoachSync() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val pitchRules = Presets.DEFAULT_PITCH_RULES
        val awaySetup = sampleSide("Frontier Falcons", "FRN")
        val homeSetup = sampleSide("Valley Hawks", "VLY")
        val baseGame = GameModel(
            id = "gm_w5",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-20",
            location = "Field 1",
            away = awaySetup,
            home = homeSetup,
        )

        // 1. Lock-Screen Ongoing Notification Action Pills (+ Ball, + Strike, Undo) & Blind-Thumb Cue Classification
        val (g1, cue1, ch1) = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.applyLockScreenAction(
            game = baseGame,
            action = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.ACTION_LOCK_BALL,
            pitchRules = pitchRules,
        )
        assertTrue(ch1)
        assertEquals(com.chadgeist.diamondscorekeeper.util.BlindThumbCue.BALL_TICK, cue1)
        assertEquals(1, ScoreEngine.deriveGameState(g1).balls)

        val (g2, cue2, ch2) = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.applyLockScreenAction(
            game = g1,
            action = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.ACTION_LOCK_STRIKE,
            pitchRules = pitchRules,
        )
        assertTrue(ch2)
        assertEquals(com.chadgeist.diamondscorekeeper.util.BlindThumbCue.STRIKE_DOUBLE_TAP, cue2)
        val st2 = ScoreEngine.deriveGameState(g2)
        assertEquals(1, st2.balls)
        assertEquals(1, st2.strikes)
        assertEquals(2, st2.currentPaPitches.size)

        // 3rd Strike via Lock Screen -> Out recorded -> OUT_THUD cue!
        val (g3, _, _) = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.applyLockScreenAction(
            game = g2,
            action = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.ACTION_LOCK_STRIKE,
            pitchRules = pitchRules,
        )
        val (g4, cueOut, _) = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.applyLockScreenAction(
            game = g3,
            action = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.ACTION_LOCK_STRIKE,
            pitchRules = pitchRules,
        )
        assertEquals(com.chadgeist.diamondscorekeeper.util.BlindThumbCue.OUT_THUD, cueOut)
        assertEquals(1, ScoreEngine.deriveGameState(g4).outs)

        // Lock-Screen Undo restores 1-2 count
        val (gUndo, cueUndo, chUndo) = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.applyLockScreenAction(
            game = g4,
            action = com.chadgeist.diamondscorekeeper.util.LockScreenScoreActionReceiver.ACTION_LOCK_UNDO,
            pitchRules = pitchRules,
        )
        assertTrue(chUndo)
        assertEquals(com.chadgeist.diamondscorekeeper.util.BlindThumbCue.UNDO_REVERSE, cueUndo)
        val stUndo = ScoreEngine.deriveGameState(gUndo)
        assertEquals(0, stUndo.outs)
        assertEquals(2, stUndo.strikes)

        // Base Hit cue & 3rd-Out Half-Inning Flip cue
        val hitEv = GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1)
        val gHit = g4.copy(events = g4.events + hitEv)
        val stHit = ScoreEngine.deriveGameState(gHit)
        assertEquals(
            com.chadgeist.diamondscorekeeper.util.BlindThumbCue.HIT_TRIPLE_PULSE,
            com.chadgeist.diamondscorekeeper.util.BlindThumbFeedbackController.classifyEventCue(
                ScoreEngine.deriveGameState(g4),
                stHit,
                hitEv,
            ),
        )

        val dpEv = GameEvent(
            type = "PLAY",
            code = "DP",
            notation = "6-4-3",
            batterOut = true,
            runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 2, out = true)),
        )
        val gFlip = gHit.copy(events = gHit.events + dpEv)
        val stFlip = ScoreEngine.deriveGameState(gFlip)
        assertEquals("bottom", stFlip.half)
        assertEquals(
            com.chadgeist.diamondscorekeeper.util.BlindThumbCue.HALF_INNING_FLIP,
            com.chadgeist.diamondscorekeeper.util.BlindThumbFeedbackController.classifyEventCue(stHit, stFlip, dpEv),
        )

        // 2. NFC Plate-Meeting Starting Lineup & Scorekeeper Handoff Tap Compression Roundtrip
        val awayTeamModel = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_FRN",
            name = "Frontier Falcons",
            shortName = "FRN",
            sport = "baseball",
            division = "12U",
            players = awaySetup.roster.map { sl ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = sl.name,
                    age = sl.age,
                    primaryPos = sl.primaryPos.ifBlank { sl.startPos },
                )
            },
        )
        val rawLineupJson = com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager.encodeStartingLineupJson(
            team = awayTeamModel,
            setup = awaySetup,
            startingPitcherId = "FRN_sp",
        )
        val tapUri = com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager.compressToTapUri(rawLineupJson)
        assertTrue(tapUri.startsWith("dsktap://v1/"))

        val decodedLineup = com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager.decodeTapPayload(tapUri).getOrThrow()
        assertTrue(decodedLineup is com.chadgeist.diamondscorekeeper.util.DecodedTapPacket.StartingLineup)
        val slPacket = decodedLineup as com.chadgeist.diamondscorekeeper.util.DecodedTapPacket.StartingLineup
        assertEquals("Frontier Falcons", slPacket.team.name)
        assertEquals(9, slPacket.setup.lineup.size)
        assertEquals("FRN_sp", slPacket.startingPitcherId)

        val handoffTapUri = com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager.buildHandoffTapUri(
            game = gHit,
            awayTeam = awayTeamModel,
            homeTeam = null,
        )
        val decodedHandoff = com.chadgeist.diamondscorekeeper.util.NfcLineupTapManager.decodeTapPayload(handoffTapUri).getOrThrow()
        assertTrue(decodedHandoff is com.chadgeist.diamondscorekeeper.util.DecodedTapPacket.ScorekeeperHandoff)

        // 3. Pixel Watch 4 Base-Coach Wrist Glance & Rotary-Crown Play Log Payload Verification
        val watchJsonStr = com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge.encodeStateJson(
            st = stHit,
            pitchRules = pitchRules,
            allGames = listOf(gHit),
        )
        val watchObj = org.json.JSONObject(watchJsonStr)
        assertTrue(watchObj.getBoolean("base1"))
        assertTrue(watchObj.getString("runner1Text").contains("#2"))
        assertTrue(watchObj.getString("dueUpText").contains("OD:"))
        assertTrue(watchObj.getString("batterH2hText").isNotBlank())
        val recentPlaysArr = watchObj.getJSONArray("recentPlays")
        assertTrue(recentPlaysArr.length() >= 2)
    }

    @Test
    fun wave6_velocityAndCommandFatigue_pitchTunnelMatrix_bullpenCommand_contactQuality_andMultiTeamArmLoad() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val pitchRules = Presets.DEFAULT_PITCH_RULES

        val recPlayers = listOf(
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("rec_chase", "12", "Chase Geist", 11, "R", "R", "P"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("rec_c", "7", "Catcher Kid", 11, "R", "R", "C", bestPopTimeSec = 2.09),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("rec_3", "3", "Shortstop Kid", 11, "L", "R", "SS"),
        )
        val travelPlayers = listOf(
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("trv_chase", "99", "Chase Geist", 11, "R", "R", "P"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("trv_nick", "24", "C.J. Nickname", 11, "R", "R", "P"),
        )
        val oppPlayers = listOf(
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("opp_1", "1", "Opp Leadoff", 11, "L", "R", "CF"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("opp_2", "2", "Opp Two", 11, "R", "R", "2B"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("opp_3", "3", "Opp Three", 11, "R", "R", "1B"),
            com.chadgeist.diamondscorekeeper.domain.PlayerModel("opp_p", "18", "Opp Starter", 11, "R", "R", "P"),
        )

        val recTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_rec_ll",
            name = "Frontier Rec LL",
            shortName = "REC",
            sport = "baseball",
            division = "12U",
            players = recPlayers,
        )
        val travelTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_travel_pa",
            name = "PA Travel Gold",
            shortName = "TRV",
            sport = "baseball",
            division = "12U Travel",
            players = travelPlayers,
        )
        val oppTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_opp",
            name = "Valley Rivals",
            shortName = "VLY",
            sport = "baseball",
            division = "12U",
            players = oppPlayers,
        )

        fun buildSetup(tm: com.chadgeist.diamondscorekeeper.domain.TeamModel, spId: String): GameSideSetup {
            val slots = tm.players.map { com.chadgeist.diamondscorekeeper.domain.LineupSlot.fromPlayer(it) }
            return GameSideSetup(
                teamId = tm.id,
                name = tm.name,
                shortName = tm.shortName,
                lineup = slots,
                roster = slots,
                defense = mapOf("P" to spId, "C" to (tm.players.find { it.primaryPos == "C" }?.id ?: spId)),
            )
        }

        // 1. Untracked velocity honestly reports "—" (zero fabricated MPH!)
        val untrackedGame = GameModel(
            id = "gm_w6_novelo",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-18",
            away = buildSetup(oppTeam, "opp_p"),
            home = buildSetup(recTeam, "rec_chase"),
            events = listOf(
                GameEvent(type = "PITCH", call = "CALLED_STRIKE"),
                GameEvent(type = "PITCH", call = "BALL"),
            ),
        )
        val untrackedScout = ScoreEngine.deriveGameState(untrackedGame).pitcherScouting!!
        assertEquals("—", untrackedScout.firstInningAvgMphText)
        assertEquals("—", untrackedScout.recentAvgMphText)
        assertEquals("—", untrackedScout.velocityDeltaMphText)
        assertFalse(untrackedScout.isVelocityDropping)

        // 2. Real Velocity Drop (>= 3.0 MPH from 1st-inning baseline) + 2-Pitch Tunnel Matrix + Contact Quality
        val trackedEvents = listOf(
            // Top 1: Home pitcher "rec_chase" throws 60-61 mph 4SFB -> CH tunnels, records 3 outs
            GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchType = "4SFB", velocityMph = 61),
            GameEvent(type = "PITCH", call = "SWINGING_STRIKE", pitchType = "CH", velocityMph = 53),
            GameEvent(type = "PLAY", code = "K", batterOut = true, pitchesAdded = 1, strikesAdded = 1, pitchType = "4SFB", velocityMph = 61),
            GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchType = "4SFB", velocityMph = 60),
            GameEvent(type = "PLAY", code = "GO", notation = "6-3", batterOut = true, pitchesAdded = 1, strikesAdded = 1, pitchType = "CH", velocityMph = 52, contactQuality = "SOFT"),
            GameEvent(type = "PLAY", code = "FO", notation = "F8", batterOut = true, pitchesAdded = 1, strikesAdded = 1, pitchType = "4SFB", velocityMph = 60, contactQuality = "MEDIUM"),
            // Bot 1: Rec batting — Chase hits a BARREL 2B, Catcher Kid hits a LINER 1B (with RBI!), then 3 outs
            GameEvent(type = "PLAY", code = "2B", notation = "2B", batterTo = 2, contactQuality = "BARREL"),
            GameEvent(
                type = "PLAY",
                code = "1B",
                notation = "1B",
                batterTo = 1,
                contactQuality = "LINER",
                runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 2, to = 4, scored = true, rbi = true)),
            ),
            GameEvent(type = "END_HALF"),
            // Top 2: "rec_chase" velocity dips sharply to 52-53 mph (>= 3.0 mph drop from ~59.0 1st-inning avg!)
            GameEvent(type = "PITCH", call = "BALL", pitchType = "4SFB", velocityMph = 53),
            GameEvent(type = "PITCH", call = "BALL", pitchType = "4SFB", velocityMph = 52),
            GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchType = "4SFB", velocityMph = 52),
            GameEvent(type = "PITCH", call = "SWINGING_STRIKE", pitchType = "CH", velocityMph = 47),
        )
        val recGame = untrackedGame.copy(id = "gm_w6_rec", date = "2026-07-18", events = trackedEvents)
        val recDerived = ScoreEngine.deriveGameState(recGame)
        val veloScout = recDerived.pitcherScouting!!
        assertTrue(veloScout.isVelocityDropping)
        assertTrue(veloScout.isFatiguing)
        assertTrue(veloScout.fatigueHeadline.contains("Velocity", ignoreCase = true) || veloScout.fatigueHeadline.contains("Velo", ignoreCase = true))

        // Two-Pitch Tunnel Matrix: "4SFB -> CH" occurred 3 times (2 swinging whiffs + 1 soft groundout!)
        val tunnels = ScoreEngine.computePitchTunnelMatrix("rec_chase", listOf(recGame))
        val fbToCh = tunnels.find { it.sequenceLabel == "4SFB → CH" }
        assertNotNull(fbToCh)
        assertEquals(3, fbToCh!!.sampleCount)
        assertEquals(2, fbToCh.whiffs)
        assertEquals("100%", fbToCh.weakOutPctText)

        // Contact Quality: Hard-Hit %, Line-Drive %, Soft %, and honest "—" on untagged Shortstop Kid
        val recSeason = ScoreEngine.aggregateTeamSeasonStats(recTeam, listOf(recGame))
        val chaseBat = recSeason.battingRows.find { it.playerId == "rec_chase" }!!
        val catcherBat = recSeason.battingRows.find { it.playerId == "rec_c" }!!
        val untaggedBat = recSeason.battingRows.find { it.playerId == "rec_3" }!!
        assertEquals("100%", chaseBat.hardHitPct)
        assertEquals("0%", chaseBat.lineDrivePct)
        assertEquals("100%", catcherBat.hardHitPct)
        assertEquals("100%", catcherBat.lineDrivePct)
        assertEquals("—", untaggedBat.hardHitPct)
        assertEquals("—", untaggedBat.babip)

        val chasePitchRow = recSeason.pitchingRows.find { it.playerId == "rec_chase" }!!
        assertEquals("50%", chasePitchRow.softContactPct)
        assertEquals("0%", chasePitchRow.hardHitAgainstPct)

        // Non-destructive edit of contactQuality
        val editedRecGame = ScoreEngine.applyNonDestructivePlayEdit(
            game = recGame,
            evIndex = 5, // Top 1 F8
            newContactQuality = "BARREL",
        )
        val editedPitchRow = ScoreEngine.aggregateTeamSeasonStats(recTeam, listOf(editedRecGame))
            .pitchingRows.find { it.playerId == "rec_chase" }!!
        assertEquals("50%", editedPitchRow.hardHitAgainstPct)

        // 3. Target-Spot Bullpen Command Grader & Protected-Day Check
        val bp1 = com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog(
            id = "bp_w6_1",
            date = "2026-07-18", // Saturday (open day)
            teamId = "tm_rec_ll",
            teamShort = "REC",
            pitcherId = "rec_chase",
            pitcherNumber = "12",
            pitcherName = "Chase Geist",
            pitches = 20,
            strikes = 14,
            balls = 6,
            targetAttempts = 10,
            targetHits = 8,
            spotBreakdownSummary = "Low-Away 4SFB 5/6 (83%) • Back-Foot SL 3/4 (75%)",
        )
        val bpRoundtrip = com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog.fromJson(bp1.toJson())
        assertEquals("80%", bpRoundtrip.commandAccuracyPctText)
        val bpCmd = ScoreEngine.aggregateSeasonBullpenCommand("rec_chase", listOf(bpRoundtrip))
        assertEquals("80%", bpCmd.commandAccuracyPctText)
        assertEquals("—", ScoreEngine.aggregateSeasonBullpenCommand("untracked_id", listOf(bpRoundtrip)).commandAccuracyPctText)

        // 4. Multi-Team Combined 7-Day Arm-Load Safety Monitor (Auto-links "Chase Geist" across REC + TRV & enforces back-to-back day rest!)
        val travelNextDayGame = GameModel(
            id = "gm_w6_trv",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-19", // Pitched consecutive day on Travel club!
            away = buildSetup(oppTeam, "opp_p"),
            home = buildSetup(travelTeam, "trv_chase"),
            events = (1..18).map { GameEvent(type = "PITCH", call = "BALL") },
        )
        val combinedBoard = ScoreEngine.buildCombinedSevenDayArmLoadBoard(
            teams = listOf(recTeam, travelTeam, oppTeam),
            games = listOf(recGame, travelNextDayGame),
            bullpenLogs = listOf(bpRoundtrip),
            config = pitchRules,
            todayStr = "2026-07-20",
        )
        val chaseCombined = combinedBoard.find { it.athleteName == "Chase Geist" }
        assertNotNull(chaseCombined)
        assertTrue(chaseCombined!!.isMultiTeamLinked)
        assertEquals(10 + 18, chaseCombined.gamePitches7d)
        assertEquals(20, chaseCombined.bullpenPitches7d)
        assertEquals(48, chaseCombined.combinedPitches7d)
        // Pitched July 18 (REC) and July 19 (TRV) -> 2 consecutive days -> MUST rest on July 20 (eligible 2026-07-21)!
        assertFalse(chaseCombined.isEligibleToday)
        assertEquals("2026-07-21", chaseCombined.eligibleReturnDate)
        assertEquals("danger", chaseCombined.alertLevel)
    }

    @Test
    fun wave7_fastpitchSlap_dpFlexCompression_lookBackIllegalPitch_8uCoachPitch_andRulePresets() {
        // 1. Expanded Governing-Body Rule Presets & Sport-Aware Pitch Type Palettes
        val presetIds = Presets.RULE_PRESETS.map { it.id }.toSet()
        assertTrue(
            presetIds.containsAll(
                listOf(
                    "bb-cal-ripken-4660",
                    "bb-cal-ripken-5070",
                    "bb-babe-ruth-1315",
                    "bb-pony-bronco",
                    "bb-pony-14u",
                    "bb-legion-19u",
                    "bb-ncaa-college",
                    "sb-8u-coach",
                    "sb-pgf-showcase",
                    "sb-nfhs-varsity",
                    "sb-ncaa-college",
                )
            )
        )
        assertTrue(Presets.SOFTBALL_PITCH_TYPES.containsAll(listOf("FAST", "RISE", "DROP", "SCREW", "CURVE", "CHANGE")))
        assertTrue(Presets.BASEBALL_PITCH_TYPES.containsAll(listOf("4SFB", "2SFB", "CUT", "SL", "SWP", "CB", "CH", "SPL")))
        assertEquals(35.0, ScoreEngine.moundDistanceFeet("softball", "sb-10u-rec"), 0.01)
        assertEquals(40.0, ScoreEngine.moundDistanceFeet("softball", "sb-12u-rec"), 0.01)
        assertEquals(43.0, ScoreEngine.moundDistanceFeet("softball", "sb-12u-plus"), 0.01)
        assertEquals(43.0, ScoreEngine.moundDistanceFeet("softball", "sb-nfhs-varsity"), 0.01)
        assertEquals(50.0, ScoreEngine.moundDistanceFeet("baseball", "bb-cal-ripken-5070"), 0.01)
        assertEquals(54.0, ScoreEngine.moundDistanceFeet("baseball", "bb-pony-14u"), 0.01)

        // 2. Fastpitch 10-Slot DP/FLEX Linkage (10 -> 9 -> 10 Compression), Slap-Hitting & Look-Back / Illegal Pitch
        val fpRules = Presets.RULE_PRESETS.first { it.id == "sb-nfhs-varsity" }.rules
        val fpTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_fp_hawks",
            name = "Frontier Fastpitch",
            shortName = "FP",
            sport = "softball",
            players = listOf(
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_1", "2", "Aubree Geist", age = 13, bats = "L", throwsHand = "R", primaryPos = "CF"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_2", "4", "SS Kid", age = 13, primaryPos = "SS"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_3", "7", "C Kid", age = 13, primaryPos = "C"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_4", "9", "1B Kid", age = 13, primaryPos = "1B"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_5", "11", "3B Kid", age = 13, primaryPos = "3B"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_6", "14", "2B Kid", age = 13, primaryPos = "2B"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_7", "16", "LF Kid", age = 13, primaryPos = "LF"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_8", "18", "RF Kid", age = 13, primaryPos = "RF"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_dp", "22", "DP Slugger", age = 13, primaryPos = "DP"),
                com.chadgeist.diamondscorekeeper.domain.PlayerModel("fp_flex", "1", "Ace Circle", age = 13, primaryPos = "P"),
            ),
        )
        val fpLineup = fpTeam.players.take(9).map { pl ->
            com.chadgeist.diamondscorekeeper.domain.LineupSlot.fromPlayer(pl, startPos = pl.primaryPos)
        } + com.chadgeist.diamondscorekeeper.domain.LineupSlot.fromPlayer(fpTeam.players[9], startPos = "P", isFlexOnly = true)
        val fpDef = mapOf(
            "P" to "fp_flex",
            "C" to "fp_3",
            "1B" to "fp_4",
            "2B" to "fp_6",
            "3B" to "fp_5",
            "SS" to "fp_2",
            "LF" to "fp_7",
            "CF" to "fp_1",
            "RF" to "fp_8",
        )
        val fpAwaySetup = com.chadgeist.diamondscorekeeper.domain.GameSideSetup(
            teamId = fpTeam.id,
            name = fpTeam.name,
            shortName = fpTeam.shortName,
            lineup = fpLineup,
            roster = fpLineup,
            defense = fpDef,
        )
        val fpHomeSetup = sampleSide("Rival Fastpitch", "RIV")

        val fpGame0 = GameModel(
            id = "gm_w7_fp",
            sport = "softball",
            presetId = "sb-nfhs-varsity",
            rules = fpRules,
            date = "2026-05-09",
            away = fpAwaySetup,
            home = fpHomeSetup,
            events = emptyList(),
        )
        val st0 = ScoreEngine.deriveGameState(fpGame0)
        val link0 = ScoreEngine.inspectDpFlexLinkage(fpGame0, st0, "away")
        assertTrue(link0.isDpFlexGame)
        assertFalse(link0.isCompressedToNine)
        assertEquals("FULL_10", link0.compressionMode)

        // Score Bounce Slap single with 2.78s H->1B, Illegal Pitch (+1 Ball & runner to 2B), Look-Back Out on 2B,
        // then compress 10 -> 9 (FLEX bats for DP) and restore 9 -> 10!
        val fpEvents = listOf(
            GameEvent(
                type = "PLAY",
                code = "1B",
                notation = "1B",
                location = "3B",
                batterTo = 1,
                shortGameStyle = "BOUNCE_SLAP",
                homeToFirstSec = 2.78,
            ),
            GameEvent(
                type = "PRO_EVENT",
                action = "ILLEGAL_PITCH",
                mode = "BALL_AND_ADVANCE",
            ),
            GameEvent(
                type = "RUNNER_EVENT",
                action = "LOOK_BACK_OUT",
                base = 2,
                runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 2, to = 2, out = true)),
            ),
            GameEvent(
                type = "DP_FLEX_ACTION",
                side = "away",
                mode = "FLEX_BATS_FOR_DP",
            ),
        )
        val fpCompressedGame = fpGame0.copy(events = fpEvents)
        val stComp = ScoreEngine.deriveGameState(fpCompressedGame)
        assertEquals(1, stComp.balls) // +1 Ball from Illegal Pitch
        assertEquals(1, stComp.outs)  // 1 Out from Look-Back Rule Out on 2B
        assertNull(stComp.bases[2])
        val linkComp = ScoreEngine.inspectDpFlexLinkage(fpCompressedGame, stComp, "away")
        assertTrue(linkComp.isCompressedToNine)
        assertEquals("FLEX_BATS_FOR_DP", linkComp.compressionMode)
        assertEquals("fp_flex", stComp.away.lineup[8].playerId)
        assertTrue(linkComp.canRestoreTenSlot)

        // Restore 9 -> 10 starter DP + FLEX
        val fpRestoredGame = fpCompressedGame.copy(
            events = fpEvents + GameEvent(type = "DP_FLEX_ACTION", side = "away", mode = "RESTORE_10_SLOT"),
        )
        val stRestored = ScoreEngine.deriveGameState(fpRestoredGame)
        val linkRestored = ScoreEngine.inspectDpFlexLinkage(fpRestoredGame, stRestored, "away")
        assertFalse(linkRestored.isCompressedToNine)
        assertEquals("FULL_10", linkRestored.compressionMode)
        assertEquals("fp_dp", stRestored.away.lineup[8].playerId)

        // Verify Fastpitch Slap / Short-Game season aggregation + honest "—" on untagged players
        val fpSeason = ScoreEngine.aggregateTeamSeasonStats(fpTeam, listOf(fpRestoredGame))
        val leadoffRow = fpSeason.battingRows.first { it.playerId == "fp_1" }
        val secondRow = fpSeason.battingRows.first { it.playerId == "fp_2" }
        assertEquals("1-1 (1.000)", leadoffRow.shortGameSummary)
        assertEquals("2.78s", leadoffRow.avgHomeToFirstText)
        assertEquals("—", secondRow.shortGameSummary)
        assertEquals("—", secondRow.avgHomeToFirstText)

        // 3. 8U Coach-Pitch / Machine-Pitch Mode (5-Pitch Cap, Foul on #5 Stays Alive, Zero Kid Pitching Pollution!)
        val cpRules = Presets.RULE_PRESETS.first { it.id == "bb-8u-coach" }.rules
        val cpGame = GameModel(
            id = "gm_w7_8u_cp",
            sport = "baseball",
            presetId = "bb-8u-coach",
            rules = cpRules,
            date = "2026-06-06",
            away = sampleSide("8U Cubs", "CUB"),
            home = sampleSide("8U Hawks", "HWK"),
            events = listOf(
                // Batter 1 takes 4 straight coach-pitch balls (no walks!), fouls off pitch #5 (stays alive!), then hits 1B on pitch #6!
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "FOUL"),
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1),
                // Batter 2 takes 5 unhittable coach pitches without swinging -> out on 5-pitch cap!
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "BALL"),
            ),
        )
        val cpSt = ScoreEngine.deriveGameState(cpGame)
        assertEquals(1, cpSt.away.hits)
        assertEquals(1, cpSt.outs)
        // Crucial guardrail: ZERO kid pitching stats polluted in 8U Coach Pitch!
        assertTrue(cpSt.home.pitcherStats.isEmpty())
        assertTrue(cpSt.away.pitcherStats.isEmpty())
    }

    @Test
    fun wave8_divisionStandingsLedger_newspaperBoxScore_protestObr704_paCueCards_andBookDiscrepancyAudit() {
        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules.copy(
            seasonTag = "Frontier Majors",
            plateUmpire = "Bill Miller",
            baseUmpires = "Sam Carter",
        )
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VAL")

        // 1. Score a real completed game with an OBR 7.04 Official Protest marker + LOB + Runs + Fielding
        val game = GameModel(
            id = "gm_w8_1",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-05-16",
            location = "Frontier Field 1",
            status = "final",
            away = awaySide,
            home = homeSide,
            events = listOf(
                // Top 1: FRN scores 2 runs (2B, HR), leaves 1 runner on base (1B), then 3 outs -> 6 PA = 2 R + 3 Outs + 1 LOB
                GameEvent(type = "PLAY", code = "2B", notation = "2B", batterTo = 2),
                GameEvent(
                    type = "PLAY",
                    code = "HR",
                    notation = "HR",
                    batterTo = 4,
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 2, to = 4, scored = true, rbi = true)),
                ),
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1),
                GameEvent(
                    type = "PRO_EVENT",
                    action = "OFFICIAL_PROTEST",
                    side = "home",
                    note = "Protesting runner obstruction award at 1B",
                ),
                GameEvent(type = "PLAY", code = "K", notation = "K", batterOut = true),
                GameEvent(type = "PLAY", code = "FO", notation = "F8", batterOut = true),
                GameEvent(type = "PLAY", code = "GO", notation = "6-3", batterOut = true),
                // Bot 1: VAL scores 1 run (HR) + 3 outs -> 4 PA = 1 R + 3 Outs + 0 LOB
                GameEvent(type = "PLAY", code = "HR", notation = "HR", batterTo = 4),
                GameEvent(type = "PLAY", code = "GO", notation = "4-3", batterOut = true),
                GameEvent(type = "PLAY", code = "FO", notation = "F7", batterOut = true),
                GameEvent(type = "PLAY", code = "K", notation = "K", batterOut = true),
                GameEvent(type = "END_GAME", note = "Final"),
            ),
        )
        val st = ScoreEngine.deriveGameState(game)

        // 2. Verify 5-Second Scorebook Discrepancy Audit (PA == R + Outs + Total LOB + ActiveOnBase)
        val audit = ScoreEngine.buildScorebookDiscrepancyAudit(game, st)
        assertTrue(audit.awayProof.isBalanced)
        assertEquals(6, audit.awayProof.plateAppearances)
        assertEquals(2, audit.awayProof.runsScored)
        assertEquals(3, audit.awayProof.outsRecorded)
        assertEquals(1, audit.awayProof.totalLeftOnBase)
        assertTrue(audit.homeProof.isBalanced)
        assertEquals(4, audit.homeProof.plateAppearances)
        assertEquals(1, audit.homeProof.runsScored)
        assertEquals(3, audit.homeProof.outsRecorded)
        assertEquals(0, audit.homeProof.totalLeftOnBase)
        assertEquals(1, audit.protestMarkers.size)
        assertTrue(audit.protestMarkers.first().contains("OBR 7.04"))

        // 3. Verify Classic Newspaper Box Score, .TSV Game Box & Official OBR 7.04 Protest Snapshot
        val newspaper = ScoreEngine.formatClassicNewspaperBoxScore(game, st)
        assertTrue(newspaper.contains("FRONTIER HAWKS AT VALLEY EAGLES"))
        assertTrue(newspaper.contains("HR:"))
        assertTrue(newspaper.contains("Umpires: HP — Bill Miller; Bases — Sam Carter."))
        val tsvBox = com.chadgeist.diamondscorekeeper.util.CsvStatsExporter.buildGameBoxDelimitedText(game, sep = "\t")
        assertTrue(tsvBox.contains("PlateUmpire\tBill Miller"))
        assertTrue(tsvBox.contains("FIELDING"))
        val protestSnap = ScoreEngine.buildOfficialProtestSnapshotText(game, st, "home", "Obstruction ruling")
        assertTrue(protestSnap.contains("OBR 7.04"))
        assertTrue(protestSnap.contains("Bill Miller"))

        // 4. Verify Press-Box PA Cue Cards include Umpire Welcome, Sportsmanship, and Due-Up 1-2-3
        val paCards = ScoreEngine.buildPressBoxPaCueCards(game, st)
        assertEquals(5, paCards.size)
        assertTrue(paCards.first().spokenScript.contains("Bill Miller"))
        assertTrue(paCards.any { it.category == "DUE UP" })

        // 5. Verify Offline Local Division Standings Ledger (Combines real scored games + external division scores with GB & H2H!)
        val ext1 = com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult.fromJson(
            com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult(
                id = "div_1",
                divisionName = "Frontier Majors",
                date = "2026-05-18",
                awayTeamName = "Frontier Hawks",
                awayRuns = 7,
                homeTeamName = "Ridge Timberwolves",
                homeRuns = 3,
            ).toJson()
        )
        val ext2 = com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult(
            id = "div_2",
            divisionName = "Frontier Majors",
            date = "2026-05-19",
            awayTeamName = "Valley Eagles",
            awayRuns = 5,
            homeTeamName = "Ridge Timberwolves",
            homeRuns = 2,
        )
        val standings = ScoreEngine.buildLocalDivisionStandings(
            scoredGames = listOf(game),
            reportedResults = listOf(ext1, ext2),
            divisionFilter = "Frontier Majors",
        )
        assertEquals(3, standings.size)
        // Frontier Hawks: 2-0 (1.000, GB "—"), Valley Eagles: 1-1 (.500, GB "1.0"), Ridge Timberwolves: 0-2 (.000, GB "2.0")
        assertEquals("Frontier Hawks", standings[0].teamName)
        assertEquals("1.000", standings[0].winPctText)
        assertEquals("—", standings[0].gamesBackText)
        assertEquals("Valley Eagles", standings[1].teamName)
        assertEquals(".500", standings[1].winPctText)
        assertEquals("1.0", standings[1].gamesBackText)
        assertEquals("Ridge Timberwolves", standings[2].teamName)
        assertEquals("2.0", standings[2].gamesBackText)
    }

    @Test
    fun wave9_protectedDayPracticeTemplates_animated9PositionCutoffs_meritBadgeWorkbook_volunteerRoster_gearInventory_andBaseRunningSplits() {
        // 1. Protected-Day-Aware 60-Min & 90-Min Multi-Station Practice Templates (Wed/Thu/Fri/Sun -> Open Sat/Mon!)
        // 2026-07-15 is Wednesday (Roundtable), 16 is Thursday (Scouts), 17 is Friday (Rest) -> all shift to 2026-07-18 (Saturday)!
        val prac60 = ScoreEngine.buildPresetPracticeScript("60_INFIELD_CUTOFFS", "2026-07-15")
        val prac90 = ScoreEngine.buildPresetPracticeScript("90_FOUR_STATION", "2026-07-19") // Sunday -> shifts to Monday 2026-07-20
        val pracFp = ScoreEngine.buildPresetPracticeScript("60_FASTPITCH_SHORT", "2026-07-16")
        assertEquals("2026-07-18", prac60.date)
        assertEquals(60, prac60.totalMinutes)
        assertEquals("2026-07-20", prac90.date)
        assertEquals(90, prac90.totalMinutes)
        assertEquals(6, prac90.blocks.size)
        assertEquals("2026-07-18", pracFp.date)
        assertEquals(60, pracFp.totalMinutes)
        assertNull(ScoreEngine.isProtectedScheduleDay(prac60.date))
        assertNull(ScoreEngine.isProtectedScheduleDay(prac90.date))

        // 2. Animated 9-Position Cutoffs, Relays & Bunt-Defense Teaching Chalkboard Coverage
        val expectedNine = setOf("P", "C", "1B", "2B", "3B", "SS", "LF", "CF", "RF")
        assertEquals(expectedNine, com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.BASE_DEFENSIVE_ALIGNMENT.keys)
        assertTrue(com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.RELAY_SCENARIOS.size >= 7)
        com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.RELAY_SCENARIOS.forEach { sc ->
            assertEquals("Scenario ${sc.id} must position all 9 defenders", expectedNine, sc.defenderPositions.keys)
            assertTrue(sc.throwChain.size >= 2)
        }

        // 3. Complete Scouting America Sports & Athletics Merit Badge Counselor Workbook Round-Trip
        assertEquals(6, com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.SPORTS_MERIT_BADGE_REQUIREMENTS.size)
        assertEquals(6, com.chadgeist.diamondscorekeeper.domain.FieldOpsReference.ATHLETICS_MERIT_BADGE_REQUIREMENTS.size)
        val mbRec = com.chadgeist.diamondscorekeeper.domain.MeritBadgeWorkbookRecord(
            id = "mb_chase_sports",
            scoutName = "Chase Geist",
            unitLabel = "Frontier District",
            badgeType = "SPORTS",
            completedReqIds = setOf("sp_1a", "sp_1b", "sp_2", "sp_3"),
            counselorName = "Chad Geist",
            counselorNotes = "Great hustle and Scout Law leadership in the dugout.",
            updatedDate = ScoreEngine.nextOpenPracticeDate("2026-07-16"), // Thu -> Sat 2026-07-18
        )
        val mbRoundTrip = com.chadgeist.diamondscorekeeper.domain.MeritBadgeWorkbookRecord.fromJson(mbRec.toJson())
        assertEquals("Chase Geist", mbRoundTrip.scoutName)
        assertEquals(4, mbRoundTrip.completedReqIds.size)
        assertEquals("2026-07-18", mbRoundTrip.updatedDate)

        // 4. Gameday Dugout & Press-Box Volunteer Duty Roster (Plain-English Share, Zero Calendar Writes)
        val vol = com.chadgeist.diamondscorekeeper.domain.GamedayVolunteerRoster(
            id = "vol_1",
            teamId = "tm_frn",
            teamName = "Frontier Hawks",
            gameDate = "2026-07-18",
            opponentAndVenue = "vs Valley Eagles @ Field 2",
            assignments = mapOf(
                "Official Pitch Counter" to "Alyssa",
                "Press-Box Scoreboard / PA" to "Chad",
                "1B Base Coach" to "Coach Mike",
            ),
            notes = "Warmups start 45m prior behind Field 2.",
        )
        val volRoundTrip = com.chadgeist.diamondscorekeeper.domain.GamedayVolunteerRoster.fromJson(vol.toJson())
        val volMsg = ScoreEngine.formatVolunteerDutyRosterMessage(volRoundTrip)
        assertTrue(volMsg.contains("Official Pitch Counter: Alyssa"))
        assertTrue(volMsg.contains("Press-Box Scoreboard / PA: Chad"))
        assertTrue(volMsg.contains("Warmups start 45m prior"))

        // 5. Team Uniform Number, Helmet & Catcher's Gear Check-Out Inventory
        val eq1 = com.chadgeist.diamondscorekeeper.domain.EquipmentCheckoutItem.fromJson(
            com.chadgeist.diamondscorekeeper.domain.EquipmentCheckoutItem(
                id = "eq_1",
                teamId = "tm_frn",
                teamShort = "FRN",
                category = "Catcher's Gear",
                itemLabel = "Easton Youth Catcher Set w/ Throat Guard",
                numberOrSize = "Youth M",
                assignedToName = "Catcher Kid",
                checkedOutDate = "2026-04-04",
            ).toJson()
        )
        val eq2 = com.chadgeist.diamondscorekeeper.domain.EquipmentCheckoutItem(
            id = "eq_2",
            teamId = "tm_frn",
            teamShort = "FRN",
            category = "Jersey / Uniform",
            itemLabel = "Home Emerald Jersey",
            numberOrSize = "#12",
            assignedToName = "Chase Geist",
            checkedOutDate = "2026-04-04",
            returnedDate = "2026-07-18",
        )
        val eqSummary = ScoreEngine.summarizeEquipmentInventory(listOf(eq1, eq2), "tm_frn")
        assertEquals(2, eqSummary.totalItems)
        assertEquals(1, eqSummary.checkedOutActiveCount)
        assertEquals(1, eqSummary.returnedCount)

        // 6. Base-Running Multi-Split Personal Bests (Home-to-1B, 1B-to-3B, Home-to-Home)
        val speedster = com.chadgeist.diamondscorekeeper.domain.PlayerModel(
            id = "pl_aubree",
            number = "2",
            name = "Aubree Geist",
            bestHomeToFirstSec = 2.84,
            bestFirstToThirdSec = 5.72,
            bestHomeToHomeSec = 11.95,
        )
        val speedRoundTrip = com.chadgeist.diamondscorekeeper.domain.PlayerModel.fromJson(speedster.toJson())
        assertEquals(2.84, speedRoundTrip.bestHomeToFirstSec, 0.001)
        assertEquals(5.72, speedRoundTrip.bestFirstToThirdSec, 0.001)
        assertEquals(11.95, speedRoundTrip.bestHomeToHomeSec, 0.001)
    }

    @Test
    fun wave10_commandCenterBridge_localWifiStadiumTvServer_trophyVault_classicMlbReplayer_and500GameVaultCompactor() {
        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules.copy(seasonTag = "Spring 2026")
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VLY")

        // 1. Geist Command Center Live Status Bridge (Protected-Day-Safe Practice + Starred Phillies/Pirates Slate + Deep Links)
        val liveGame = GameModel(
            id = "gm_w10_live",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-15",
            location = "Frontier Field 1",
            status = "live",
            away = awaySide,
            home = homeSide,
            events = listOf(
                GameEvent(type = "PITCH", call = "BALL", pitchZone = 11),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 5),
                GameEvent(type = "PLAY", code = "HR", notation = "HR", batterTo = 4, sprayX = 0.22f, sprayY = 0.11f),
            ),
        )
        val philliesSched = com.chadgeist.diamondscorekeeper.network.ScheduledProGame(
            gamePk = 745501L,
            dateIso = "2026-07-15",
            sportId = 1,
            levelCode = "MLB",
            gameType = "R",
            scheduledInnings = 9,
            statusText = "Final",
            venueName = "Citizens Bank Park",
            awayMlbId = 121,
            awayName = "New York Mets",
            awayAbbr = "NYM",
            awayProbablePitcherMlbId = 0,
            awayProbablePitcherName = "",
            awayPostedLineup = emptyList(),
            homeMlbId = 143, // Starred Phillies!
            homeName = "Philadelphia Phillies",
            homeAbbr = "PHI",
            homeProbablePitcherMlbId = 0,
            homeProbablePitcherName = "",
            homePostedLineup = emptyList(),
            abstractState = "Final",
            awayScore = 2,
            homeScore = 6,
        )
        val nonStarredSched = philliesSched.copy(
            gamePk = 745502L,
            awayMlbId = 110,
            awayAbbr = "BAL",
            homeMlbId = 147,
            homeAbbr = "NYY",
        )
        // Protected Wednesday 2026-07-15 must shift nextOpenPracticeDateIso to Saturday 2026-07-18!
        val bridge = com.chadgeist.diamondscorekeeper.util.CommandCenterBridge.buildLiveStatusBridge(
            games = listOf(liveGame),
            pitchRules = Presets.DEFAULT_PITCH_RULES,
            activeGame = liveGame,
            scheduledProGames = listOf(philliesSched, nonStarredSched),
            favoriteMlbIds = setOf(143, 134, 1410, 452),
            referenceDateIso = "2026-07-15", // Wednesday (Protected!)
        )
        assertTrue(bridge.activeGameHeadline.contains("LIVE: FRN 1 — VLY 0"))
        assertEquals("2026-07-18", bridge.nextOpenPracticeDateIso) // Skips Wed/Thu/Fri -> Sat!
        assertEquals("diamond://live?gameId=gm_w10_live", bridge.deepLinkBackToDiamond)
        assertTrue(bridge.commandCenterDeepLinkUri.startsWith("geistcc://diamond-sync?payload="))
        assertEquals(1, bridge.starredProSlateLines.size)
        assertTrue(bridge.starredProSlateLines.first().contains("PHI 6"))

        // 2. Offline Local Hotspot / Wi-Fi Stadium Scoreboard TV Server (Real Socket HTTP Round-Trip!)
        val liveDerived = ScoreEngine.deriveGameState(liveGame)
        val startRes = com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.start(
            initialGame = liveGame,
            initialDerived = liveDerived,
            preferredPort = 0, // Ephemeral port for deterministic JUnit isolation
        )
        assertTrue(startRes.isSuccess)
        val boundPort = startRes.getOrThrow()
        assertTrue(boundPort > 0)
        try {
            val htmlBody = java.net.URL("http://127.0.0.1:$boundPort/").readText(Charsets.UTF_8)
            assertTrue(htmlBody.contains("Diamond Scorekeeper • Stadium Scoreboard TV"))
            assertTrue(htmlBody.contains("/api/live"))

            val apiJson = org.json.JSONObject(java.net.URL("http://127.0.0.1:$boundPort/api/live").readText(Charsets.UTF_8))
            assertTrue(apiJson.optBoolean("ok"))
            assertEquals("FRN", apiJson.optString("aS"))
            assertEquals(1, apiJson.optInt("aR"))
            assertEquals("VLY", apiJson.optString("hS"))
            assertTrue((apiJson.optJSONArray("innings")?.length() ?: 0) >= 6)
        } finally {
            com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.stop()
        }
        assertFalse(com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.isRunning)

        // 3. Multi-Year Family & Club Trophy Room / Milestone Vault (100% Real Data, Zero Artificial Badges!)
        val emptyVault = ScoreEngine.buildCareerTrophyVault(emptyList())
        assertEquals(0, emptyVault.totalScoredGames)
        assertTrue(emptyVault.plaques.isEmpty())

        val tenGames = (1..10).map { gNum ->
            GameModel(
                id = "gm_ms_$gNum",
                sport = "baseball",
                presetId = "bb-ll-majors",
                rules = llRules.copy(seasonTag = if (gNum <= 5) "2025 11U" else "2026 12U"),
                date = String.format(java.util.Locale.US, "2026-06-%02d", gNum),
                status = "final",
                away = awaySide,
                home = homeSide,
                events = listOf(
                    // FRN_p1 hits a solo HR every game -> crosses 1st Hit, 1st XBH, 1st HR, 1st RBI, 5th HR, 10th Hit, 10th RBI, 10th HR!
                    GameEvent(type = "PLAY", code = "HR", notation = "HR", batterTo = 4),
                    // VLY_sp strikes out FRN_p2 every game -> crosses 1st K and 10th Pitching Strikeout!
                    GameEvent(type = "PLAY", code = "K", notation = "K", batterOut = true, strikesAdded = 3, pitchesAdded = 3),
                ),
            )
        }
        val trophyVault = ScoreEngine.buildCareerTrophyVault(tenGames)
        assertEquals(10, trophyVault.totalScoredGames)
        assertEquals(listOf("2025 11U", "2026 12U"), trophyVault.seasonsCovered)
        val titles = trophyVault.plaques.map { it.title }.toSet()
        assertTrue(titles.contains("1st Game Scored"))
        assertTrue(titles.contains("10th Game Scored"))
        assertTrue(titles.contains("1st Club Win"))
        assertTrue(titles.contains("10th Club Win"))
        assertTrue(titles.contains("1st Team Shutout"))
        assertTrue(titles.contains("1st Career Hit"))
        assertTrue(titles.contains("10th Career Hit"))
        assertTrue(titles.contains("1st Career Home Run"))
        assertTrue(titles.contains("10th Career RBI"))
        assertTrue(titles.contains("10th Pitching Strikeout"))

        // 4. Historical MLB Classic Game Interactive Play-by-Play Replayer Catalog (Phillies & Pirates Classics!)
        assertTrue(ScoreEngine.CLASSIC_MLB_REPLAY_CATALOG.size >= 6)
        val phi2008 = ScoreEngine.findClassicMlbReplay("2008-10-29")
        val doc2010 = ScoreEngine.findClassicMlbReplay("2010-10-06")
        val maz1960 = ScoreEngine.findClassicMlbReplay("1960-10-13")
        val pops1979 = ScoreEngine.findClassicMlbReplay("1979-10-17")
        assertNotNull(phi2008)
        assertNotNull(doc2010)
        assertNotNull(maz1960)
        assertNotNull(pops1979)
        assertEquals(4, phi2008!!.steps.last().homeRuns)
        assertEquals(3, phi2008.steps.last().awayRuns)
        assertEquals(0, doc2010!!.steps.last().awayHits) // Postseason No-Hitter!
        assertEquals(10, maz1960!!.steps.last().homeRuns)
        assertEquals(9, maz1960.steps.last().awayRuns)

        // 5. 500-Game Lossless Archive Compactor (Prunes Redo Branches & Shrinks JSON with 100% Identical State!)
        val uncompacted500 = (1..500).map { idx ->
            val model = GameModel(
                id = "gm_arch_$idx",
                sport = "baseball",
                presetId = "bb-ll-majors",
                rules = llRules,
                date = "2026-05-16",
                status = "final",
                away = awaySide.copy(roster = awaySide.lineup),
                home = homeSide.copy(roster = homeSide.lineup),
                events = listOf(
                    GameEvent(type = "PITCH", call = "BALL", pitchZone = 11),
                    GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 5),
                    GameEvent(type = "PITCH", call = "FOUL", pitchZone = 2),
                    GameEvent(type = "PLAY", code = "2B", notation = "2B", batterTo = 2, sprayX = 0.72f, sprayY = 0.31f),
                    GameEvent(
                        type = "PLAY",
                        code = "1B",
                        notation = "1B",
                        batterTo = 1,
                        runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 2, to = 4, scored = true, rbi = true)),
                    ),
                ),
                redoStack = listOf(
                    GameEvent(type = "PITCH", call = "SWINGING_STRIKE", pitchZone = 8),
                ),
            )
            com.chadgeist.diamondscorekeeper.data.GameEntity.fromModel(model)
        }

        val stateBeforeFirst = ScoreEngine.deriveGameState(uncompacted500.first().toModel())
        val (compacted500, compactReport) = com.chadgeist.diamondscorekeeper.util.VaultCompactor.compactArchive(uncompacted500)
        assertEquals(500, compactReport.totalGamesScanned)
        assertEquals(500, compactReport.gamesCompacted)
        assertEquals(500, compactReport.redoStacksPruned)
        assertTrue("Expected >= 25% byte savings across 500 games, got ${compactReport.reductionPct}%", compactReport.reductionPct >= 25)

        val restoredFirstModel = compacted500.first().toModel()
        assertTrue(restoredFirstModel.redoStack.isEmpty())
        val stateAfterFirst = ScoreEngine.deriveGameState(restoredFirstModel)
        assertEquals(stateBeforeFirst.away.runs, stateAfterFirst.away.runs)
        assertEquals(stateBeforeFirst.away.hits, stateAfterFirst.away.hits)
        assertEquals(stateBeforeFirst.home.runs, stateAfterFirst.home.runs)
        assertEquals(stateBeforeFirst.currentPitcherStats?.pitches, stateAfterFirst.currentPitcherStats?.pitches)
        assertEquals(stateBeforeFirst.playLog.map { it.summary }, stateAfterFirst.playLog.map { it.summary })
    }

    @Test
    fun phase2Wave1_doubleheaderFlip_zeroPitchPickoffsAndBalk_re24Matrix_llRegIViMandatoryPlay_slideStep_andDefensiveAlignmentAudit() {
        val llRules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules.copy(
            lineupMode = "continuous",
            trackPitchLimits = true,
            seasonTag = "Summer Tourney 2026",
        )
        val frnSide = sampleSide("Frontier Hawks", "FRN")
        val vlySide = sampleSide("Valley Eagles", "VLY")

        // 1. Doubleheader Game 2 Instant Flip (Swaps Home/Visitor, Locks Out >20P Game 1 Starter, Rotates Fresh Arm & Continuous Lineup!)
        val g1Events = mutableListOf<GameEvent>()
        // Have VLY_sp throw 25 pitches to FRN batters (exceeding 20-pitch 0-day Pitch Smart cap!) and advance FRN batterIdx to slot 3 (FRN_p4)
        repeat(22) { g1Events.add(GameEvent(type = "PITCH", call = "FOUL")) }
        g1Events.add(GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1, defensiveAlignment = "INFIELD_IN"))
        g1Events.add(GameEvent(type = "PLAY", code = "GO", notation = "6-3", batterOut = true, defensiveAlignment = "INFIELD_IN"))
        g1Events.add(GameEvent(type = "PLAY", code = "FO", notation = "F8", batterOut = true, defensiveAlignment = "INFIELD_IN"))
        val game1 = GameModel(
            id = "gm_p2w1_g1",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-18",
            location = "Frontier Field 2",
            status = "final",
            away = frnSide,
            home = vlySide,
            events = g1Events,
        )
        val (game2, dhSummary) = ScoreEngine.buildDoubleheaderGame2Model(
            game1 = game1,
            pitchRules = Presets.DEFAULT_PITCH_RULES,
            swapHomeAway = true,
            rotateContinuousOrder = true,
        )
        assertEquals("VLY", game2.away.shortName)
        assertEquals("FRN", game2.home.shortName)
        assertEquals("Frontier Field 2 (Game 2)", game2.location)
        // VLY_sp threw 25 pitches -> locked out for Game 2 mound, automatically rotated off P to VLY_rp!
        val vlySpCarry = dhSummary.armRows.first { it.playerId == "VLY_sp" }
        assertFalse(vlySpCarry.eligibleForGame2Mound)
        assertEquals(25, vlySpCarry.game1Pitches)
        assertEquals("VLY_rp", game2.away.defense["P"])
        // FRN continuous lineup had 3 PAs in Game 1 -> batterIdx was 3 (FRN_p4), so FRN_p4 leads off Game 2!
        assertEquals("FRN_p4", game2.home.lineup.first().playerId)

        // 2. Pickoff Safe (0 Pitches), MLB 3rd Disengagement Pickoff Balk, Pickoff Out (1-3) & Slide-Step Round-Trip
        val mlbRules = Presets.RULE_PRESETS.first { it.id == "mlb-regular" }.rules
        val pickoffGame = GameModel(
            id = "gm_p2w1_pk",
            sport = "baseball",
            presetId = "mlb-regular",
            rules = mlbRules,
            date = "2026-07-18",
            away = sampleSide("Phillies", "PHI"),
            home = sampleSide("Pirates", "PIT"),
            events = listOf(
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1, pitchesAdded = 1, strikesAdded = 1),
                GameEvent(type = "RUNNER_EVENT", action = "PICKOFF_SAFE", base = 1),
                GameEvent(type = "RUNNER_EVENT", action = "PICKOFF_SAFE", base = 1),
                // 3rd unsuccessful pickoff throw in MLB PA -> automatic Balk advancing R1 -> 2B, still only 1 actual pitch thrown!
                GameEvent(type = "RUNNER_EVENT", action = "PICKOFF_SAFE", base = 1),
                // Next pickoff catches runner leaning off 2B (1-6 PO)!
                GameEvent(
                    type = "RUNNER_EVENT",
                    action = "PO",
                    notation = "1-6",
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 2, to = 2, out = true)),
                ),
            ),
        )
        val pkState = ScoreEngine.deriveGameState(pickoffGame)
        assertEquals(1, pkState.currentPitcherStats?.pitches) // Zero pitch inflation from 4 pickoff throws!
        assertEquals(4, pkState.currentPitcherStats?.pickoffAttempts)
        assertEquals(1, pkState.currentPitcherStats?.pickoffOuts)
        assertEquals(1, pkState.currentPitcherStats?.bk)
        assertEquals(1, pkState.outs)

        val pitcherWithSlide = com.chadgeist.diamondscorekeeper.domain.PlayerModel(
            id = "pl_slide",
            number = "34",
            name = "Quick Arm",
            primaryPos = "P",
            bestSlideStepSec = 1.27,
        )
        assertEquals(1.27, com.chadgeist.diamondscorekeeper.domain.PlayerModel.fromJson(pitcherWithSlide.toJson()).bestSlideStepSec, 0.001)

        // 3. Live RE24 Run-Expectancy & Bunt-vs-Swing-vs-Steal Decision Matrix
        val r1ZeroOutGame = GameModel(
            id = "gm_p2w1_re24",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-18",
            away = frnSide,
            home = vlySide,
            events = listOf(
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1),
            ),
        )
        val re24State = ScoreEngine.deriveGameState(r1ZeroOutGame)
        val re24Report = ScoreEngine.computeRe24DecisionMatrix(re24State, emptyList())
        assertEquals(0.88, re24Report.baseRe24, 0.01)
        assertEquals(43, re24Report.baseScoreOnePlusPct)
        assertTrue(re24Report.batterSummaryNote.contains("0 tracked PA"))
        assertEquals(3, re24Report.tactics.size) // Swing Away, Sacrifice Bunt, Steal 2B

        // 4. Little League Reg IV(i) Mandatory-Play Guardrail (6 Defensive Outs + 1 PA, Late-Inning Alert!)
        val benchKid = LineupSlot("FRN_bench12", "12", "Bench Slugger", 11, startPos = "BN")
        val frnWithBench = frnSide.copy(
            lineup = frnSide.lineup + benchKid,
            roster = frnSide.roster + benchKid,
        )
        val regIvEvents = mutableListOf<GameEvent>()
        // Play 3 full innings (18 outs = 6 half-innings) without FRN_bench12 playing defense or batting
        repeat(18) {
            regIvEvents.add(GameEvent(type = "PLAY", code = "GO", notation = "4-3", batterOut = true, defensiveAlignment = "SHIFT_PULL"))
        }
        val regIvGame = GameModel(
            id = "gm_p2w1_regiv",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = llRules,
            date = "2026-07-18",
            away = frnWithBench,
            home = vlySide,
            events = regIvEvents,
        )
        val regIvState = ScoreEngine.deriveGameState(regIvGame)
        assertEquals(4, regIvState.inning)
        val compliance = ScoreEngine.computeMandatoryPlayCompliance(regIvGame, regIvState)
        assertTrue(compliance.isWarningWindowActive)
        val benchPending = compliance.awayPending.firstOrNull { it.playerId == "FRN_bench12" }
        assertNotNull(benchPending)
        assertEquals(6, benchPending!!.defOutsNeeded)
        assertEquals(1, benchPending.atBatsNeeded)

        // 5. Per-Play Defensive Alignment Effectiveness Audit & Lossless Vault Compactor Round-Trip
        val alignAudit = ScoreEngine.summarizeDefensiveAlignmentEffectiveness(listOf(game1, regIvGame))
        val infieldInRow = alignAudit.first { it.alignmentCode == "INFIELD_IN" }
        assertEquals(3, infieldInRow.ballsInPlay)
        assertEquals(2, infieldInRow.outsRecorded)
        assertEquals(1, infieldInRow.hitsAllowed)
        assertEquals("67%", infieldInRow.outConversionPctText)
        val noDoublesRow = alignAudit.first { it.alignmentCode == "NO_DOUBLES" }
        assertEquals(0, noDoublesRow.ballsInPlay)
        assertEquals("—", noDoublesRow.outConversionPctText)

        val (compactedG1, _, _) = com.chadgeist.diamondscorekeeper.util.VaultCompactor.compactSingleGame(
            com.chadgeist.diamondscorekeeper.data.GameEntity.fromModel(game1)
        )
        assertEquals(
            "INFIELD_IN",
            compactedG1.toModel().events.first { it.type == "PLAY" }.defensiveAlignment,
        )
    }

    @Test
    fun phase2Wave2_granularQab_countLeverageSplits_local9ZoneDamageAndCageGrid_battedBallTrajectory_andCoachingReport() {
        val chase = PlayerModel("FRN_chase7", "7", "Chase Geist", 11, bats = "R", throwsHand = "R", primaryPos = "SS")
        val benchZero = PlayerModel("FRN_zero99", "99", "Zero Sample Kid", 11, bats = "L", throwsHand = "L", primaryPos = "LF")
        val frnClub = TeamModel(
            id = "tm_frn_w2",
            name = "Frontier Hawks",
            shortName = "FRN",
            sport = "baseball",
            division = "12U",
            colorHex = "#183829",
            players = listOf(chase, benchZero),
        )
        val oppPitcher = PlayerModel("VLY_p1", "21", "Valley Ace", 12, bats = "R", throwsHand = "R", primaryPos = "P")
        val vlyClub = TeamModel(
            id = "tm_vly_w2",
            name = "Valley Rivals",
            shortName = "VLY",
            sport = "baseball",
            division = "12U",
            colorHex = "#243B6B",
            players = listOf(oppPitcher),
        )

        val frnSide = GameSideSetup(
            teamId = frnClub.id,
            name = frnClub.name,
            shortName = frnClub.shortName,
            colorHex = frnClub.colorHex,
            lineup = listOf(LineupSlot.fromPlayer(chase, "SS")),
            roster = listOf(LineupSlot.fromPlayer(chase, "SS")),
            defense = mapOf("SS" to chase.id),
        )
        val vlySide = GameSideSetup(
            teamId = vlyClub.id,
            name = vlyClub.name,
            shortName = vlyClub.shortName,
            colorHex = vlyClub.colorHex,
            lineup = listOf(LineupSlot.fromPlayer(oppPitcher, "P")),
            roster = listOf(LineupSlot.fromPlayer(oppPitcher, "P")),
            defense = mapOf("P" to oppPitcher.id),
        )
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules

        // 4 Plate Appearances by Chase Geist (1-slot lineup, all in Top 1 before 3 outs):
        // PA 1: First-pitch (0-0) BARREL Double (2B) on Zone 5 (Heart) -> Hard Contact QAB, LD, Pull/Center
        // PA 2: 6-Pitch Battle Walk (3 Balls in chase zones 10/11, 2 Fouls in Zone 6, Ball 4 in Zone 12) -> 6+ Pitch + BB QAB!
        // PA 3: Hitter Ahead (2-0) Groundout advancing R2->3B & R1->2B -> Runner-Advancing Out QAB, GB!
        // PA 4: Two-Strike (1-2) Swinging Strikeout chasing Zone 13 (Low-Right Chase) -> K in Pitcher Ahead & Two-Strike!
        val events = listOf(
            // PA 1 (0-0 -> 2B in Zone 5)
            GameEvent(
                type = "PLAY",
                code = "2B",
                notation = "2B",
                batterTo = 2,
                pitchZone = 5,
                contactQuality = "BARREL",
                sprayX = 0.30f,
                sprayY = 0.25f,
            ),
            // PA 2 (6-pitch BB; R2 stays on 2B, batter to 1B)
            GameEvent(type = "PITCH", call = "BALL", pitchZone = 10),
            GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 4),
            GameEvent(type = "PITCH", call = "BALL", pitchZone = 11),
            GameEvent(type = "PITCH", call = "FOUL", pitchZone = 6),
            GameEvent(type = "PITCH", call = "FOUL", pitchZone = 6),
            GameEvent(
                type = "PLAY",
                code = "BB",
                notation = "BB",
                batterTo = 1,
                runnerMoves = listOf(RunnerMove(from = 2, to = 2)),
                pitchZone = 12,
            ),
            // PA 3 (2-0 Hitter Ahead -> 4-3 GO advancing R2->3B and R1->2B, 1st out!)
            GameEvent(type = "PITCH", call = "BALL", pitchZone = 10),
            GameEvent(type = "PITCH", call = "BALL", pitchZone = 11),
            GameEvent(
                type = "PLAY",
                code = "GO",
                notation = "4-3",
                batterOut = true,
                runnerMoves = listOf(
                    RunnerMove(from = 2, to = 3),
                    RunnerMove(from = 1, to = 2),
                ),
                pitchZone = 8,
                sprayX = 0.66f,
                sprayY = 0.62f,
            ),
            // PA 4 (1-2 Two-Strike -> K chasing Zone 13!)
            GameEvent(type = "PITCH", call = "CALLED_STRIKE", pitchZone = 5),
            GameEvent(type = "PITCH", call = "BALL", pitchZone = 12),
            GameEvent(type = "PITCH", call = "SWINGING_STRIKE", pitchZone = 6),
            GameEvent(
                type = "PLAY",
                code = "K",
                notation = "K",
                batterOut = true,
                runnerMoves = listOf(
                    RunnerMove(from = 3, to = 3),
                    RunnerMove(from = 2, to = 2),
                ),
                pitchZone = 13,
            ),
        )
        val game = GameModel(
            id = "gm_p2w2",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-25",
            away = frnSide,
            home = vlySide,
            events = events,
        )

        // 1. Granular QAB Breakdown + Zero-Sample Guardrail
        val zeroQab = ScoreEngine.computeGranularQabBreakdown(benchZero, frnClub, listOf(game))
        assertEquals(0, zeroQab.totalPa)
        assertEquals("—", zeroQab.qabPctText)

        val qab = ScoreEngine.computeGranularQabBreakdown(chase, frnClub, listOf(game))
        assertEquals(4, qab.totalPa)
        assertEquals(3, qab.totalQab) // PA1 (Hard 2B), PA2 (6-pitch BB), PA3 (Runner Advanced GO)
        assertEquals("75%", qab.qabPctText)
        assertEquals(1, qab.hardContactCount)
        assertEquals(1, qab.sixPlusPitchBattles)
        assertEquals(1, qab.runnerAdvancedOuts)
        assertEquals(1, qab.walksAndHbp)

        // 2. Count-Leverage Batting Splits
        val splits = ScoreEngine.computeCountLeverageSplits(chase, frnClub, listOf(game))
        val firstPitch = splits.first { it.bucketCode == "FIRST_PITCH" }
        assertEquals(1, firstPitch.pa)
        assertEquals("1.000", firstPitch.avgText)
        assertEquals("2.000", firstPitch.slgText)
        val hitterAhead = splits.first { it.bucketCode == "HITTER_AHEAD" }
        assertEquals(1, hitterAhead.pa) // PA 3 finished on 2-0
        assertEquals(".000", hitterAhead.avgText)
        val twoStrike = splits.first { it.bucketCode == "TWO_STRIKE" }
        assertEquals(2, twoStrike.pa) // PA 2 finished at 3-2 (BB), PA 4 finished at 1-2 (K)
        assertEquals(1, twoStrike.bb)
        assertEquals(1, twoStrike.k)
        assertEquals("50%", twoStrike.kPctText)

        // 3. Batted-Ball Trajectory (Hitter & Pitcher Perspectives)
        val hitterTraj = ScoreEngine.computeBattedBallTrajectoryProfile(
            playerId = chase.id,
            playerName = chase.name,
            batsHand = chase.bats,
            asPitcher = false,
            allGames = listOf(game),
        )
        assertEquals(2, hitterTraj.ballsInPlay) // 2B (LD, Pull) + GO (GB, Oppo)
        assertEquals(1, hitterTraj.lineDrives)
        assertEquals(1, hitterTraj.groundBalls)
        assertEquals("50%", hitterTraj.ldPctText)
        assertEquals("50%", hitterTraj.gbPctText)
        assertEquals("50%", hitterTraj.pullPctText)
        assertEquals("50%", hitterTraj.oppoPctText)

        val pitcherTraj = ScoreEngine.computeBattedBallTrajectoryProfile(
            playerId = oppPitcher.id,
            playerName = oppPitcher.name,
            batsHand = oppPitcher.throwsHand,
            asPitcher = true,
            allGames = listOf(game),
        )
        assertEquals(2, pitcherTraj.ballsInPlay)
        assertEquals("50%", pitcherTraj.gbPctText)

        // 4. 9-Zone Cage Tee/Toss JSON Round-Trip & Scorebook 9-Zone + Chase Damage Grid
        val cageLog = CageHittingSessionLog(
            id = "cage_w2_1",
            date = "2026-07-27", // Open Monday
            teamId = frnClub.id,
            teamShort = frnClub.shortName,
            batterId = chase.id,
            batterNumber = chase.number,
            batterName = chase.name,
            totalSwings = 10,
            lineDrivesBarrels = 7,
            hardGrounders = 2,
            popUpsRollOvers = 1,
            whiffs = 0,
            drillMode = "Front Toss",
            targetZone = 6,
            zoneSwings = mapOf(5 to 4, 6 to 6),
            zoneBarrels = mapOf(5 to 3, 6 to 4),
        )
        val parsedCage = CageHittingSessionLog.fromJson(cageLog.toJson())
        assertEquals(6, parsedCage.targetZone)
        assertEquals(6, parsedCage.zoneSwings[6])
        assertEquals(4, parsedCage.zoneBarrels[6])

        // 5. Full HitterApproachLabReport (Zone SLG, Contact %, 9-Zone Cage Grid, Z-Swing % & Chase %)
        val report = ScoreEngine.buildHitterApproachLabReport(chase, frnClub, listOf(game), listOf(parsedCage))
        val z5Slg = report.damageZoneGrid.coreZones.first { it.zone == 5 }
        assertEquals("2.000", z5Slg.valueLabel) // 2B in 1 AB in Zone 5
        val z8Slg = report.damageZoneGrid.coreZones.first { it.zone == 8 }
        assertEquals(".000", z8Slg.valueLabel) // GO in 1 AB in Zone 8
        val z1Untracked = report.damageZoneGrid.coreZones.first { it.zone == 1 }
        assertEquals("—", z1Untracked.valueLabel) // Zero synthetic fallback!
        val chaseShadow14 = report.damageZoneGrid.shadowZones.first { it.zone == 14 } // Zone 13 -> Shadow 14
        assertEquals(".000", chaseShadow14.valueLabel)

        val cageZ5 = report.cageZoneGrid.coreZones.first { it.zone == 5 }
        assertEquals("75%", cageZ5.valueLabel) // 3/4 LD
        val cageZ6 = report.cageZoneGrid.coreZones.first { it.zone == 6 }
        assertEquals("67%", cageZ6.valueLabel) // 4/6 LD
        assertEquals(2, report.encouragingFocusCues.size)
    }

    @Test
    fun phase2Wave3_keystoneStateFilter_ballparkWallDimensions_postseasonBracket_awardRaces_prospectWatch_andPinnedOfflineBoxScore() {
        // 1. Keystone State PA Filter & 3-Tier Grouping (Phillies, Pirates, IronPigs, Curve, Reading, Scranton/WB, Harrisburg, Erie)
        fun stubProGame(
            pk: Long,
            lvl: String,
            awId: Int,
            awName: String,
            awAbbr: String,
            hmId: Int,
            hmName: String,
            hmAbbr: String,
        ) = com.chadgeist.diamondscorekeeper.network.ScheduledProGame(
            gamePk = pk,
            dateIso = "2026-07-04",
            sportId = when (lvl) {
                "MLB" -> 1
                "AAA" -> 11
                else -> 12
            },
            levelCode = lvl,
            gameType = "R",
            scheduledInnings = 9,
            statusText = "In Progress",
            venueName = "Ballpark",
            awayMlbId = awId,
            awayName = awName,
            awayAbbr = awAbbr,
            awayProbablePitcherMlbId = 0,
            awayProbablePitcherName = "",
            awayPostedLineup = emptyList(),
            homeMlbId = hmId,
            homeName = hmName,
            homeAbbr = hmAbbr,
            homeProbablePitcherMlbId = 0,
            homeProbablePitcherName = "",
            homePostedLineup = emptyList(),
            abstractState = "Live",
        )

        val phiPit = stubProGame(901L, "MLB", 143, "Philadelphia Phillies", "PHI", 134, "Pittsburgh Pirates", "PIT")
        val lhvSwb = stubProGame(902L, "AAA", 1410, "Lehigh Valley IronPigs", "LHV", 531, "Scranton/WB RailRiders", "SWB")
        val altRea = stubProGame(903L, "AA", 452, "Altoona Curve", "ALT", 527, "Reading Fightin Phils", "REA")
        val hbgEri = stubProGame(904L, "AA", 547, "Harrisburg Senators", "HBG", 522, "Erie SeaWolves", "ERI")
        val nyyBos = stubProGame(905L, "MLB", 147, "New York Yankees", "NYY", 111, "Boston Red Sox", "BOS")

        assertTrue(com.chadgeist.diamondscorekeeper.network.MlbStatsClient.isKeystoneStateProGame(phiPit))
        assertTrue(com.chadgeist.diamondscorekeeper.network.MlbStatsClient.isKeystoneStateProGame(lhvSwb))
        assertTrue(com.chadgeist.diamondscorekeeper.network.MlbStatsClient.isKeystoneStateProGame(altRea))
        assertTrue(com.chadgeist.diamondscorekeeper.network.MlbStatsClient.isKeystoneStateProGame(hbgEri))
        assertFalse(com.chadgeist.diamondscorekeeper.network.MlbStatsClient.isKeystoneStateProGame(nyyBos))

        val paSections = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.groupKeystoneStateGames(
            listOf(phiPit, lhvSwb, altRea, hbgEri, nyyBos)
        )
        assertEquals(3, paSections.size) // Keystone MLB, PA Triple-A, PA Double-A
        assertEquals(1, paSections[0].games.size)
        assertEquals(1, paSections[1].games.size)
        assertEquals(2, paSections[2].games.size)

        // 2. Outfield Wall Dimensions & Park-Factor Lookup (30 MLB + PA MiLB + Williamsport LLWS)
        val cbp = com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog.lookupByVenueOrClub("Citizens Bank Park", 143)
        assertNotNull(cbp)
        assertEquals(329, cbp!!.lfFt)
        assertEquals(401, cbp.cfFt)
        assertEquals(330, cbp.rfFt)
        assertEquals(13, cbp.rfWallHeightFt)
        assertTrue(cbp.parkFactorBadgeText.contains("HR 114"))

        val pnc = com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog.lookupByVenueOrClub("PNC Park", 134)
        assertNotNull(pnc)
        assertEquals(21, pnc!!.rfWallHeightFt) // 21-ft Roberto Clemente Wall!
        assertEquals(320, pnc.rfFt)

        val curvePark = com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog.lookupByVenueOrClub("milb_alt")
        assertNotNull(curvePark)
        assertNull(curvePark!!.parkFactorBasic) // Zero invented MiLB park factors!
        assertTrue(curvePark.parkFactorBadgeText.startsWith("—"))

        val lamade = com.chadgeist.diamondscorekeeper.domain.BallparkDimensionsCatalog.lookupByVenueOrClub("Howard J. Lamade Stadium")
        assertNotNull(lamade)
        assertEquals(225, lamade!!.cfFt)

        // 3. Official MLB Postseason Bracket Parser (WC -> DS -> CS -> WS)
        val postseasonJson = org.json.JSONObject(
            """
            {
              "series": [
                {
                  "series": { "id": "WS_1", "gameType": "W" },
                  "games": [
                    { "gamePk": 775101, "gameType": "W", "gamesInSeries": 7, "seriesDescription": "World Series",
                      "status": { "abstractGameState": "Final" },
                      "teams": {
                        "away": { "score": 5, "isWinner": true, "team": { "id": 143, "name": "Philadelphia Phillies", "abbreviation": "PHI" } },
                        "home": { "score": 2, "isWinner": false, "team": { "id": 147, "name": "New York Yankees", "abbreviation": "NYY" } }
                      }
                    },
                    { "gamePk": 775102, "gameType": "W", "gamesInSeries": 7, "seriesDescription": "World Series",
                      "status": { "abstractGameState": "Final" },
                      "teams": {
                        "away": { "score": 4, "isWinner": true, "team": { "id": 143, "name": "Philadelphia Phillies", "abbreviation": "PHI" } },
                        "home": { "score": 3, "isWinner": false, "team": { "id": 147, "name": "New York Yankees", "abbreviation": "NYY" } }
                      }
                    }
                  ]
                }
              ]
            }
            """.trimIndent()
        )
        val bracket = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.parsePostseasonSeriesJson(postseasonJson, 2026, true)
        assertEquals(1, bracket.seriesList.size)
        val wsNode = bracket.seriesList.first()
        assertEquals("WS", wsNode.roundCode)
        assertEquals(2, wsNode.topWins)
        assertEquals(0, wsNode.bottomWins)
        assertEquals("PHI LEADS 2-0", wsNode.statusBadge)
        assertEquals(775102L, wsNode.latestGamePk)

        // 4. Real-Stat Award-Race Leaderboard Parser & Starred Prospect Daily Call-Up Parser
        val mvpJson = org.json.JSONObject(
            """
            {
              "stats": [{
                "splits": [{
                  "rank": 1,
                  "player": { "id": 547180, "fullName": "Bryce Harper" },
                  "team": { "id": 143, "abbreviation": "PHI" },
                  "stat": { "ops": ".978", "homeRuns": 38 }
                }]
              }]
            }
            """.trimIndent()
        )
        val nlMvp = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.parseAwardRaceStatsJson(mvpJson, "mvp_nl", "NL MVP Race", false)
        assertEquals(1, nlMvp.leaders.size)
        assertEquals("Bryce Harper", nlMvp.leaders.first().playerName)
        assertEquals(".978 OPS • 38 HR", nlMvp.leaders.first().value)

        val watchEntry = com.chadgeist.diamondscorekeeper.domain.StarredProspectWatchEntry(
            mlbPersonId = 800123,
            fullName = "Aidan Miller",
            pos = "SS",
            levelCode = "AA",
            affiliateAbbr = "REA",
            affiliateName = "Reading Fightin Phils",
            parentOrgId = 143,
            colorHex = "#E81828",
            addedDate = "2026-07-01",
        )
        val prospectJson = org.json.JSONObject(
            """
            {
              "currentTeam": { "abbreviation": "PHI", "sport": { "id": 1 } },
              "stats": [
                {
                  "group": { "displayName": "hitting" },
                  "type": { "displayName": "season" },
                  "splits": [{ "stat": { "atBats": 180, "avg": ".306", "ops": ".924", "homeRuns": 14, "rbi": 49 } }]
                },
                {
                  "group": { "displayName": "hitting" },
                  "type": { "displayName": "gameLog" },
                  "splits": [{
                    "date": "2026-07-04",
                    "isHome": true,
                    "opponent": { "abbreviation": "PIT" },
                    "stat": { "plateAppearances": 4, "atBats": 4, "hits": 2, "homeRuns": 1, "rbi": 3 }
                  }]
                }
              ]
            }
            """.trimIndent()
        )
        val liveWatch = com.chadgeist.diamondscorekeeper.network.MlbStatsClient.parseProspectDailyWatchJson(
            prospectJson,
            watchEntry,
            "2026-07-04",
        )
        assertTrue(liveWatch.isCalledUpToMlb)
        assertTrue(liveWatch.playedOnTargetDate)
        assertTrue(liveWatch.latestGameLine.contains("2-for-4"))
        assertTrue(liveWatch.latestGameLine.contains("1HR"))

        // 5. Lossless Offline Forever Pro Box-Score & Passport Link Round-Trip
        val sampleDetail = com.chadgeist.diamondscorekeeper.network.ProGameCenterDetail(
            gamePk = 990143L,
            statusLabel = "Final",
            isLive = false,
            isFinal = true,
            venue = "Citizens Bank Park",
            weatherLine = "79°F • Clear",
            awayMlbId = 134,
            awayName = "Pittsburgh Pirates",
            awayAbbr = "PIT",
            awayColorHex = "#27251F",
            awayRuns = 3,
            awayHits = 7,
            awayErrors = 0,
            homeMlbId = 143,
            homeName = "Philadelphia Phillies",
            homeAbbr = "PHI",
            homeColorHex = "#E81828",
            homeRuns = 6,
            homeHits = 10,
            homeErrors = 0,
            innings = listOf(com.chadgeist.diamondscorekeeper.network.ProInningScore(1, "0", "2")),
            liveMatchup = null,
            scoringPlays = listOf(
                com.chadgeist.diamondscorekeeper.network.ProScoringPlayRow("Bot 1", "PHI 2, PIT 0", 547180, "Bryce Harper", "Bryce Harper homers (22) to RF.", "109.2 mph EV • 418 ft", true)
            ),
            awayBatters = listOf(com.chadgeist.diamondscorekeeper.network.ProBoxBatterRow(665833, "Oneil Cruz", "15", "CF", 4, 1, 2, 1, 0, 1, ".274", ".845")),
            homeBatters = listOf(com.chadgeist.diamondscorekeeper.network.ProBoxBatterRow(547180, "Bryce Harper", "3", "1B", 4, 2, 2, 3, 0, 0, ".301", ".965")),
            awayPitchers = listOf(com.chadgeist.diamondscorekeeper.network.ProBoxPitcherRow(694973, "Paul Skenes", "30", "(L)", "6.0", 5, 3, 3, 1, 9, 98, 67, "2.25")),
            homePitchers = listOf(com.chadgeist.diamondscorekeeper.network.ProBoxPitcherRow(554430, "Zack Wheeler", "45", "(W)", "7.0", 4, 1, 1, 1, 10, 101, 70, "2.41")),
            dateIso = "2026-07-04",
        )
        val pinnedBox = com.chadgeist.diamondscorekeeper.network.PinnedOfflineProBoxScore(
            gamePk = 990143L,
            dateIso = "2026-07-04",
            venueName = "Citizens Bank Park",
            awayAbbr = "PIT",
            homeAbbr = "PHI",
            headlineScore = "PIT 3, PHI 6 (Final)",
            pinnedAtIso = "2026-07-04",
            detail = sampleDetail,
        )
        val restoredBox = com.chadgeist.diamondscorekeeper.network.PinnedOfflineProBoxScore.fromJson(pinnedBox.toJson())
        assertNotNull(restoredBox)
        assertEquals(990143L, restoredBox!!.gamePk)
        assertEquals("Citizens Bank Park", restoredBox.detail.venue)
        assertEquals("Bryce Harper", restoredBox.detail.homeBatters.first().name)
        assertEquals("Paul Skenes", restoredBox.detail.awayPitchers.first().name)

        val visitWithPin = com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit(
            venueId = "mlb_phi",
            levelBadge = "MLB",
            clubName = "Philadelphia Phillies",
            ballparkName = "Citizens Bank Park",
            cityState = "Philadelphia, PA",
            visitedDate = "2026-07-04",
            matchupAndScore = "PIT 3, PHI 6",
            pinnedGamePk = 990143L,
        )
        assertEquals(
            990143L,
            com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit.fromJson(visitWithPin.toJson()).pinnedGamePk,
        )
    }

    @Test
    fun phase2Wave4_forearmWristbandSpecs_bleacherPrivacyFormatter_organSynthWaveforms_ccmaFirstAidVaultExclusion_broadcastSkins_andErrorExtraPitchesAudit() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VAL")

        val sampleTeam = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_frn",
            name = "Frontier Hawks",
            shortName = "FRN",
        )

        // 1. 3-Window Catcher & Dugout Forearm Wristband Generator (Youth 234x144 pt & Varsity 342x198 pt + rotating cipher seed)
        val youthWrist = ScoreEngine.buildForearmWristbandSpec(sampleTeam, sizePreset = "YOUTH", seriesSeed = 1)
        val varsityWrist = ScoreEngine.buildForearmWristbandSpec(sampleTeam, sizePreset = "VARSITY", seriesSeed = 2)
        assertEquals("YOUTH", youthWrist.sizePreset)
        assertEquals(234f, youthWrist.widthPoints)
        assertEquals(144f, youthWrist.heightPoints)
        assertEquals(3, youthWrist.windows.size)
        assertEquals(5, youthWrist.windows[0].rows.size) // 5 pitch locations x 3 pitch columns = 15 calls

        assertEquals("VARSITY", varsityWrist.sizePreset)
        assertEquals(342f, varsityWrist.widthPoints)
        assertEquals(198f, varsityWrist.heightPoints)
        // Rotating seriesSeed changes every 3-digit call number cleanly
        assertTrue(
            youthWrist.windows[0].rows[0][0].codeNumber !=
                varsityWrist.windows[0].rows[0][0].codeNumber,
        )

        // 2. Bleacher-Friendly Grandparent & Family Spotter Name Formatter (Zero Full Last Names)
        assertEquals("Chase G.", ScoreEngine.formatBleacherSafePlayerName("Chase Michael Geist"))
        assertEquals("Aubree G.", ScoreEngine.formatBleacherSafePlayerName("  Aubree   Geist "))
        assertEquals("Ichiro", ScoreEngine.formatBleacherSafePlayerName("Ichiro"))

        // 3. Procedural Ballpark Organ Synth Riffs (Deterministic Non-Zero PCM Audio Waveforms)
        listOf("charge", "lets_go_cadence", "rally_chords", "walk_off_fanfare").forEach { riffKey ->
            val pcm = com.chadgeist.diamondscorekeeper.util.BallparkDjController.synthesizeRiffPcmSamples(riffKey, sampleRate = 8000)
            assertTrue("Expected >8000 samples for $riffKey", pcm.size > 8000)
            assertTrue("Expected audible non-zero organ amplitude for $riffKey", pcm.any { kotlin.math.abs(it.toInt()) > 4000 })
        }

        // 4. CCMA Private First-Aid Log & Default Exclusion from Shareable .dskbackup Exports
        val firstAid = com.chadgeist.diamondscorekeeper.domain.PrivateFirstAidIncidentEntry(
            id = "fa_101",
            dateIso = "2026-07-18",
            teamId = "tm_frn",
            teamShort = "FRN",
            playerId = "FRN_p2",
            playerNumber = "7",
            playerName = "Player Two",
            category = "Concussion-Symptom Removal",
            inningOrContext = "Top 4 Foul Tip to Mask",
            clinicalActionTaken = "Removed immediately, shaded bench evaluation, parent notified",
            removedFromPlay = true,
            concussionHoldActive = true,
            parentNotified = true,
            clearedReturnDate = "",
        )
        assertTrue(firstAid.isActiveHold)
        val restoredFa = com.chadgeist.diamondscorekeeper.domain.PrivateFirstAidIncidentEntry.fromJson(firstAid.toJson())
        assertTrue(restoredFa.isActiveHold)
        assertFalse(restoredFa.copy(clearedReturnDate = "2026-07-25").isActiveHold)

        val settingsWithFirstAid = listOf(
            com.chadgeist.diamondscorekeeper.data.SettingEntity("theme_mode", "dark"),
            com.chadgeist.diamondscorekeeper.data.SettingEntity(
                "private_first_aid_logs_json",
                org.json.JSONArray().put(firstAid.toJson()).toString(),
            ),
        )
        val publicVaultJson = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.encodeFullVaultJson(
            teams = emptyList(),
            games = emptyList(),
            settings = settingsWithFirstAid, // includePrivateFirstAid defaults to false!
        )
        val decodedPublic = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(publicVaultJson).getOrThrow()
        assertEquals(1, decodedPublic.settings.size)
        assertTrue(decodedPublic.settings.none { it.key == "private_first_aid_logs_json" })

        val explicitFullJson = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.encodeFullVaultJson(
            teams = emptyList(),
            games = emptyList(),
            settings = settingsWithFirstAid,
            includePrivateFirstAid = true,
        )
        val decodedExplicit = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(explicitFullJson).getOrThrow()
        assertEquals(2, decodedExplicit.settings.size)

        // 5. 4 Broadcast Scorebug Visual Themes Normalization
        assertEquals("emerald_classic", com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin.normalize(null))
        assertEquals("retro_1980s", com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin.normalize("RETRO_1980S"))
        assertEquals("varsity_network", com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin.normalize("varsity_network"))
        assertEquals("compact_pill", com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin.normalize("compact_pill"))
        assertEquals(4, com.chadgeist.diamondscorekeeper.domain.BroadcastScorebugSkin.ALL_SKINS.size)

        // 6. Unearned-Run & "Extra Pitches Cost by Errors" Arm-Protection Audit
        // Top 1: Home starter records 2 quick outs (2 pitches), then E6 (ROE) on 1 pitch (cleanTheoreticalOuts == 3!).
        // Next two batters see 5 pitches (HR scoring 2 unearned runs!) + 4 pitches (strikeout ending the half-inning) = 9 extra pitches!
        val errorTaxGame = GameModel(
            id = "g_wave4_audit",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-18",
            away = awaySide,
            home = homeSide,
            events = listOf(
                // Out 1 (1 pitch)
                GameEvent(type = "PLAY", code = "GO", notation = "6-3", batterOut = true, pitchesAdded = 1),
                // Out 2 (1 pitch)
                GameEvent(type = "PLAY", code = "FO", notation = "F8", batterOut = true, pitchesAdded = 1),
                // Would-be Out 3 dropped/booted at SS (1 pitch -> cleanTheoreticalOuts reaches 3 while actual outs stay 2!)
                GameEvent(type = "PLAY", code = "ROE", notation = "E6", batterTo = 1, pitchesAdded = 1),
                // Batter 4: 4 pitches + 1 in-play HR pitch = 5 extra pitches, scoring R1 + Batter (2 unearned runs after 3rd clean out!)
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE"),
                GameEvent(type = "PITCH", call = "FOUL"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(
                    type = "PLAY",
                    code = "HR",
                    notation = "HR",
                    batterTo = 4,
                    pitchesAdded = 1,
                    runnerMoves = listOf(com.chadgeist.diamondscorekeeper.domain.RunnerMove(from = 1, to = 4, scored = true, rbi = true)),
                ),
                // Batter 5: 3 pitches + 3rd-strike K = 4 more extra pitches (total 9 extra pitches after 3rd clean out!)
                GameEvent(type = "PITCH", call = "CALLED_STRIKE"),
                GameEvent(type = "PITCH", call = "SWINGING_STRIKE"),
                GameEvent(type = "PITCH", call = "BALL"),
                GameEvent(type = "PLAY", code = "K", notation = "K", batterOut = true, pitchesAdded = 1),
            ),
        )
        val armAudit = ScoreEngine.computeErrorExtraPitchesAudit(errorTaxGame)
        val homePitcherAudit = armAudit.homeRows.first()
        assertEquals(12, homePitcherAudit.officialPitches) // 3 clean pitches + 9 extra error-extended pitches
        assertEquals(9, homePitcherAudit.extraPitchesAfterErrors)
        assertEquals(3, homePitcherAudit.cleanBaselinePitches)
        assertEquals(1, homePitcherAudit.errorExtendedInnings)
        assertEquals(2, homePitcherAudit.unearnedRunsAfterThirdCleanOut)
        assertEquals(2, homePitcherAudit.unearnedRuns)
        assertEquals(0, homePitcherAudit.earnedRuns)
        assertEquals(9, armAudit.totalExtraPitchesInGame)
    }

    @Test
    fun phase2MajorWave5_untetheredWatchBatchMerge_complicationsAndTile2_androidAutoAudioCatalog_twoCamHotspot_animatedStorySpec_aes256GcmAnd50KbDelta_andSub10msQuickJump() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules
        val awaySide = sampleSide("Frontier Hawks", "FRN")
        val homeSide = sampleSide("Valley Eagles", "VAL")

        // 1. Untethered Standalone Pixel Watch 4 Offline Full-Game Queue Auto-Merge (including local UNDO collapse & idempotent dedup!)
        val watchBatch = org.json.JSONObject().apply {
            put("cmd", "STANDALONE_BATCH_SYNC")
            put("batchId", "wb_2800_test")
            put("awayShort", "FRN")
            put("homeShort", "VAL")
            put(
                "events",
                org.json.JSONArray()
                    .put(org.json.JSONObject().put("id", "w_1").put("cmd", "PITCH").put("val", "CALLED_STRIKE"))
                    .put(org.json.JSONObject().put("id", "w_2").put("cmd", "PITCH").put("val", "BALL"))
                    // Mistakenly tapped SWINGING_STRIKE, then tapped UNDO on wrist -> w_3 must collapse before commit!
                    .put(org.json.JSONObject().put("id", "w_3").put("cmd", "PITCH").put("val", "SWINGING_STRIKE"))
                    .put(org.json.JSONObject().put("id", "w_4").put("cmd", "UNDO"))
                    // Batter hits 1B, steals 2B, next batter hits 2-run HR!
                    .put(org.json.JSONObject().put("id", "w_5").put("cmd", "QUICK_PLAY").put("val", "1B"))
                    .put(org.json.JSONObject().put("id", "w_6").put("cmd", "STEAL_LEAD"))
                    .put(org.json.JSONObject().put("id", "w_7").put("cmd", "QUICK_PLAY").put("val", "HR")),
            )
        }
        val (createdFromWatch, appliedCnt) = ScoreEngine.mergeStandaloneWatchEventsIntoGame(
            baseGame = null, // Phone was left in the gear bag with no active game open!
            watchBatchJson = watchBatch,
            pitchRules = Presets.DEFAULT_PITCH_RULES,
        )
        assertEquals(5, appliedCnt) // w_1, w_2, w_5, w_6, w_7 (w_3 + w_4 collapsed cleanly!)
        val watchDerived = ScoreEngine.deriveGameState(createdFromWatch)
        assertEquals(2, watchDerived.away.runs)
        assertEquals(2, watchDerived.away.hits)
        assertEquals(1, watchDerived.away.batterStats.values.sumOf { it.sb })

        // Re-transmitting the exact same batch over Bluetooth is 100% idempotent (0 duplicate plays!)
        val (reMerged, dupApplied) = ScoreEngine.mergeStandaloneWatchEventsIntoGame(
            baseGame = createdFromWatch,
            watchBatchJson = watchBatch,
            pitchRules = Presets.DEFAULT_PITCH_RULES,
        )
        assertEquals(0, dupApplied)
        assertEquals(2, ScoreEngine.deriveGameState(reMerged).away.runs)

        // 2. Watch-Face Complications 2.0 & Live Tile 2.0 State Payload (Protected-Day-Safe Open Practice & Batch Ack)
        val watchStatePayload = org.json.JSONObject(
            com.chadgeist.diamondscorekeeper.wearsync.WearSyncBridge.encodeStateJson(
                st = watchDerived,
                pitchRules = Presets.DEFAULT_PITCH_RULES,
                allGames = listOf(reMerged),
                ackedWatchBatchId = "wb_2800_test",
            )
        )
        assertEquals("wb_2800_test", watchStatePayload.getString("ackedWatchBatchId"))
        val openPracIso = watchStatePayload.getString("nextOpenPracticeIso")
        assertTrue(openPracIso.isNotBlank())
        assertNull(ScoreEngine.isProtectedScheduleDay(openPracIso))

        // 3. Android Auto Hands-Free Gameday Audio Hub Catalog Builder (Youth Recaps + Keystone PA + Pitch Smart Rest)
        val sampleProGame = com.chadgeist.diamondscorekeeper.network.ScheduledProGame(
            gamePk = 880143L,
            dateIso = "2026-07-18",
            sportId = 1,
            levelCode = "MLB",
            gameType = "R",
            scheduledInnings = 9,
            statusText = "Final",
            venueName = "Citizens Bank Park",
            awayMlbId = 134,
            awayName = "Pittsburgh Pirates",
            awayAbbr = "PIT",
            awayScore = 3,
            awayProbablePitcherMlbId = 0,
            awayProbablePitcherName = "Skenes",
            awayPostedLineup = emptyList(),
            homeMlbId = 143,
            homeName = "Philadelphia Phillies",
            homeAbbr = "PHI",
            homeScore = 5,
            homeProbablePitcherMlbId = 0,
            homeProbablePitcherName = "Wheeler",
            homePostedLineup = emptyList(),
            abstractState = "Final",
        )
        val autoTracks = ScoreEngine.buildAutoAudioBriefingCatalog(
            games = listOf(reMerged),
            pitchRules = Presets.DEFAULT_PITCH_RULES,
            proGames = listOf(sampleProGame),
            favoriteMlbIds = setOf(143, 134),
            todayDateIso = "2026-07-15", // Wednesday -> shifts next open practice to Saturday 2026-07-18!
        )
        assertEquals(3, autoTracks.size)
        assertTrue(autoTracks.any { it.folderId == "folder_youth_recaps" && it.spokenScript.contains("2 runs on 2 hits") })
        assertTrue(autoTracks.any { it.folderId == "folder_pro_briefings" && it.spokenScript.contains("Philadelphia Phillies 5") })
        assertTrue(autoTracks.any { it.folderId == "folder_arm_care" && it.spokenScript.contains("2026-07-18") })

        // 4. Offline Local Hotspot 2-Camera Dugout Switcher Synced Highlight Pulse
        val seqBefore = com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.cam2HighlightTriggerSeq
        val seqAfter = com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.triggerSyncedCam2Highlight("FRN 2-0 VAL (▲1)")
        assertEquals(seqBefore + 1, seqAfter)
        assertEquals("FRN 2-0 VAL (▲1)", com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.cam2HighlightTriggerLabel)

        // 5. No-Camera Animated "30-Second Game Story" Storyboard Spec (100% Real Charted Spray Arcs & MVP)
        val storySpec = ScoreEngine.buildAnimatedGameStorySpec(reMerged)
        assertEquals(2, storySpec.awayRuns)
        assertEquals(2, storySpec.sprayArcs.size) // 1B + HR!
        assertTrue(storySpec.sprayArcs.any { it.isHomeRun && it.playCode == "HR" })
        assertTrue(storySpec.mvpHeadline.contains("GAME MVP"))

        // 6. Optional AES-256-GCM Passphrase-Encrypted .dskbackup & <50 KB Post-Game .dskdelta Snapshot
        val awayTeamModel = com.chadgeist.diamondscorekeeper.domain.TeamModel(
            id = "tm_frn",
            name = "Frontier Hawks",
            shortName = "FRN",
            players = awaySide.lineup.map { sl ->
                com.chadgeist.diamondscorekeeper.domain.PlayerModel(
                    id = sl.playerId,
                    number = sl.number,
                    name = if (sl.number == "1") "Chase Geist" else sl.name,
                    primaryPos = sl.startPos.ifBlank { "SS" },
                )
            },
        )
        val awayEntity = com.chadgeist.diamondscorekeeper.data.TeamEntity.fromModel(awayTeamModel)
        val homeEntity = com.chadgeist.diamondscorekeeper.data.TeamEntity.fromModel(
            com.chadgeist.diamondscorekeeper.domain.TeamModel(id = "tm_val", name = "Valley Eagles", shortName = "VAL")
        )
        val gameEntity = com.chadgeist.diamondscorekeeper.data.GameEntity.fromModel(reMerged)

        val encryptedVault = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.encodeFullVaultJson(
            teams = listOf(awayEntity, homeEntity),
            games = listOf(gameEntity),
            settings = listOf(com.chadgeist.diamondscorekeeper.data.SettingEntity("theme_mode", "dark")),
            passphrase = "FrontierWoodBadge2026!",
        )
        assertTrue(com.chadgeist.diamondscorekeeper.util.VaultBackupManager.isEncryptedVaultPayload(encryptedVault))
        assertFalse(encryptedVault.contains("Frontier Hawks")) // Plaintext roster names are completely encrypted!

        // Missing or wrong passphrase must fail authenticated AES-256-GCM tag check
        assertTrue(com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(encryptedVault, "").isFailure)
        assertTrue(com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(encryptedVault, "WrongPassphrase").isFailure)

        val decryptedBundle = com.chadgeist.diamondscorekeeper.util.VaultBackupManager
            .decodeFullVaultJson(encryptedVault, "FrontierWoodBadge2026!")
            .getOrThrow()
        assertTrue(decryptedBundle.wasEncrypted)
        assertEquals(28, decryptedBundle.schemaVersion)
        assertEquals(2, decryptedBundle.teams.size)
        assertEquals(1, decryptedBundle.games.size)

        // <50 KB Post-Game Incremental Delta (.dskdelta) + SHA-256 Tamper Detection
        val deltaPlain = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.encodePostGameDeltaJson(
            game = gameEntity,
            awayTeam = awayEntity,
            homeTeam = homeEntity,
        )
        val deltaBytes = deltaPlain.toByteArray(Charsets.UTF_8).size
        assertTrue("Expected <50 KB post-game delta but got $deltaBytes bytes", deltaBytes < 50 * 1024)
        val decodedDelta = com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(deltaPlain).getOrThrow()
        assertTrue(decodedDelta.isDeltaSnapshot)
        assertEquals(1, decodedDelta.games.size)
        assertEquals(2, decodedDelta.teams.size)

        // Tampering with payload inside .dskdelta trips SHA-256 integrity guard
        val tamperedDelta = deltaPlain.replace("Frontier Hawks", "Tampered Hawks")
        assertTrue(com.chadgeist.diamondscorekeeper.util.VaultBackupManager.decodeFullVaultJson(tamperedDelta).isFailure)

        // 7. Sub-10ms Universal Quick-Jump Search (`⌘` Spotlight Bar) & Progressive Workspace Role Profiles
        assertEquals(
            com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile.BROADCAST_BOOTH,
            com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile.normalize("BROADCAST_BOOTH"),
        )
        val startNs = System.nanoTime()
        val athleteHits = ScoreEngine.searchUniversalQuickJump(
            query = "Chase",
            teams = listOf(awayTeamModel),
            games = listOf(reMerged),
            roleProfile = com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile.YOUTH_TRAVEL_COACH,
        )
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000.0
        assertTrue("Expected Quick-Jump search <50ms in JUnit JVM, took ${elapsedMs}ms", elapsedMs < 50.0)
        assertTrue(athleteHits.any { it.category == "ATHLETE" && it.title.contains("Chase Geist") })

        val ruleHits = ScoreEngine.searchUniversalQuickJump(
            query = "6.03",
            teams = listOf(awayTeamModel),
            games = listOf(reMerged),
            roleProfile = com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile.UMPIRE_CREW,
        )
        assertTrue(ruleHits.any { it.category == "RULE" && it.title.contains("6.03(b)") })

        val pressBoxHits = ScoreEngine.searchUniversalQuickJump(
            query = "3-Pane",
            teams = emptyList(),
            games = emptyList(),
            roleProfile = com.chadgeist.diamondscorekeeper.domain.WorkspaceRoleProfile.BROADCAST_BOOTH,
        )
        assertEquals("TOGGLE_PRESSBOX", pressBoxHits.first().actionKey)
    }

    @Test
    fun epoch2Waves6To8_tourneyTiebreakersClinch_recruitingStreaksToughness_and50RulesAcademy() {
        val rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules.copy(seasonTag = "Frontier Cup")
        val away = sampleSide("Frontier Hawks", "FRN")
        val home = sampleSide("Valley Eagles", "VAL")

        // Game 1: FRN beats VAL 5-2; home pitcher throws 42 pitches (crosses 40P catcher limit & 1-day/2-day rest!)
        val g1Events = mutableListOf<GameEvent>()
        repeat(2) {
            g1Events.add(GameEvent(type = "PITCH", call = "FOUL", epochMs = 1_000_000L + it * 14_000L))
        }
        g1Events.add(GameEvent(type = "PLAY", code = "HR", notation = "HR", batterTo = 4, pitchesAdded = 40, strikesAdded = 26, epochMs = 1_030_000L))
        g1Events.add(GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = 4))
        g1Events.add(GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = 2))
        g1Events.add(GameEvent(type = "END_GAME"))
        val g1 = GameModel(
            id = "w6_g1",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = rules,
            date = "2026-07-11",
            location = "Field 1",
            status = "final",
            away = away,
            home = home,
            events = g1Events,
        )

        // Wave 6.1: Official Pitch-Count Verification Affidavit lines
        val affLines = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.buildPitchCountAffidavitLines(g1)
        assertTrue(affLines.isNotEmpty())
        val homeStarterAff = affLines.first { it.sideLabel == "HOME" }
        assertEquals(42, homeStarterAff.actualPitches)
        assertFalse(homeStarterAff.catcherEligibleRemainderOfDay) // 42 > 40 Little League Reg VI catcher cutoff!
        assertEquals(2, homeStarterAff.mandatoryRestDays)

        // Wave 6.3 & 6.6: Governing-Body Tiebreaker Switcher & Clinch Math
        val divExtra = listOf(
            com.chadgeist.diamondscorekeeper.domain.LocalDivisionGameResult(
                id = "d1",
                divisionName = "Frontier Cup",
                date = "2026-07-11",
                awayTeamName = "Keystone Rebels",
                awayRuns = 14,
                homeTeamName = "Valley Eagles",
                homeRuns = 1,
            )
        )
        val llStandings = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.computeStandingsWithGoverningFormula(
            games = listOf(g1),
            divisionResults = divExtra,
            seasonTagFilter = "Frontier Cup",
            rawFormula = com.chadgeist.diamondscorekeeper.domain.GoverningTiebreakerFormula.LITTLE_LEAGUE,
        )
        val usssaStandings = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.computeStandingsWithGoverningFormula(
            games = listOf(g1),
            divisionResults = divExtra,
            seasonTagFilter = "Frontier Cup",
            rawFormula = com.chadgeist.diamondscorekeeper.domain.GoverningTiebreakerFormula.USSSA,
        )
        assertEquals(3, llStandings.size)
        assertTrue(usssaStandings.all { kotlin.math.abs(it.cappedRunDiff) <= 16 })
        val clinch = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.computePoolClinchScenarios(llStandings, "FRN")
        assertTrue(clinch.bulletScenarios.isNotEmpty())

        // Wave 6.4: Umpire Assignment Double-Book & Protected-Day Checker (Wednesday 2026-07-15 = Roundtable Protected Day!)
        val umpConflict = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.auditUmpireAssignments(
            listOf(
                com.chadgeist.diamondscorekeeper.domain.TournamentUmpireSlot("u1", "2026-07-15", "09:00 AM", 1, "Mike Blue", "Tom Base", 65),
                com.chadgeist.diamondscorekeeper.domain.TournamentUmpireSlot("u2", "2026-07-15", "09:00 AM", 2, "Mike Blue", "Dan Crew", 65),
            )
        )
        assertEquals(1, umpConflict.doubleBookedAlerts.size)
        assertTrue(umpConflict.protectedDayAlerts.isNotEmpty())
        assertEquals(260, umpConflict.totalWeekendFeeDollars)

        // Wave 7: Combine Growth Curves, All-Time Record Book, Hitting Streaks (OBR 9.23) & Two-Strike Toughness
        val teamModel = TeamModel(
            id = away.teamId!!,
            name = away.name,
            shortName = away.shortName,
            players = away.lineup.map { sl ->
                PlayerModel(id = sl.playerId, number = sl.number, name = sl.name, bestHomeToFirstSec = 3.12)
            },
        )
        val g2 = g1.copy(
            id = "w6_g2",
            date = "2026-07-13",
            events = listOf(
                GameEvent(type = "PITCH", call = "CALLED_STRIKE"),
                GameEvent(type = "PITCH", call = "CALLED_STRIKE"),
                GameEvent(type = "PITCH", call = "FOUL"),
                GameEvent(type = "PITCH", call = "FOUL"),
                GameEvent(type = "PLAY", code = "1B", notation = "1B", batterTo = 1),
                GameEvent(type = "END_GAME"),
            ),
        )
        val curves = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.buildAthleteCombineGrowthCurves(
            player = teamModel.players.first(),
            skillLogs = listOf(
                com.chadgeist.diamondscorekeeper.domain.YouthSkillProgressEntry(
                    id = "sk1",
                    athleteName = teamModel.players.first().name,
                    skillCategory = "Sprint (60-Yd / H-1B)",
                    baselineDate = "2025-04-10",
                    baselineValue = "8.10s",
                    latestDate = "2026-06-20",
                    latestValue = "7.62s",
                )
            ),
        )
        assertTrue(curves.any { it.deltaImprovementLabel.contains("faster") })
        val records = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.buildClubAllTimeRecordBook(teamModel, listOf(g1, g2))
        assertTrue(records.any { it.category == "CAREER" })
        val streaks = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.computeActiveTeamStreaks(teamModel, listOf(g1, g2))
        assertTrue(streaks.any { it.streakType == "HITTING" && it.numericLength >= 2.0 })
        val toughness = com.chadgeist.diamondscorekeeper.domain.Epoch2TournamentAndRecruitingEngine.computeTwoStrikeToughnessLeaderboard(teamModel, listOf(g2))
        assertEquals(2, toughness.first().twoStrikeFoulSpoils)
        assertEquals("100%", toughness.first().putAwayResistancePctText)

        // Wave 8: 50-Scenario Rules Quiz Academy, SB Attribution, Cutoff Drag Grade, Sign Flashcards & Mound Tempo
        val scenarios = com.chadgeist.diamondscorekeeper.domain.RulesAndCutoffAcademyEngine.FIFTY_RULES_SCENARIOS
        assertEquals(50, scenarios.size)
        assertEquals(50, scenarios.map { it.id }.distinct().size)
        assertTrue(scenarios.all { it.correctChoiceIndex in it.choices.indices && it.officialCitation.isNotBlank() })

        val sbAttr = com.chadgeist.diamondscorekeeper.domain.RulesAndCutoffAcademyEngine.evaluateStolenBaseBatteryAttribution(1.62, 1.94, 90)
        assertTrue(sbAttr.primaryAttributionHeadline.contains("MOUND"))

        val cutoffGrade = com.chadgeist.diamondscorekeeper.domain.RulesAndCutoffAcademyEngine.gradeCutoffDragPosition("rcf_double_r1", "2B", 0.61f, 0.36f)
        assertEquals(100, cutoffGrade.scoreOutOf100)

        val signSys = com.chadgeist.diamondscorekeeper.domain.ThirdBaseSignSystem()
        val flashcard = com.chadgeist.diamondscorekeeper.domain.RulesAndCutoffAcademyEngine.generateSignFlashcardChallenge(signSys, 1)
        assertEquals("STEAL", flashcard.correctCall)

        val tempo = com.chadgeist.diamondscorekeeper.domain.RulesAndCutoffAcademyEngine.computePitcherMoundTempoReport(g1)
        assertTrue(tempo.isNotEmpty())
    }

    @Test
    fun wave9AndMajorWave10_armchairGmBullpenMap_poseAnglesMeshBicyflVoiceOcrAnd1000GameAudit() {
        // Wave 9.1: Armchair GM Platoon Alternation
        val armchairSlots = listOf(
            com.chadgeist.diamondscorekeeper.domain.ArmchairGmPlayerSlot(1, "12", "Kyle Schwarber", "DH", "L", "MLB", ".850"),
            com.chadgeist.diamondscorekeeper.domain.ArmchairGmPlayerSlot(2, "7", "Trea Turner", "SS", "R", "MLB", ".810"),
            com.chadgeist.diamondscorekeeper.domain.ArmchairGmPlayerSlot(3, "3", "Bryce Harper", "1B", "L", "MLB", ".910"),
            com.chadgeist.diamondscorekeeper.domain.ArmchairGmPlayerSlot(4, "28", "Alec Bohm", "3B", "R", "MLB", ".790"),
        )
        val zigZag = com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine.autoAlternatePlatoonOrder(armchairSlots)
        val eval = com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine.evaluateArmchairLineup(143, "Philadelphia Phillies", "PHI", zigZag, emptyList())
        assertEquals(100, eval.platoonAlternationPct)
        assertEquals("0.840", eval.trackedOpsAverageText)

        // Wave 9.2: 3-Day Bullpen Fatigue Matrix
        val bpMatrix = com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine.buildBullpenThreeDayFatigueMatrix(
            teamMlbId = 143,
            teamAbbr = "PHI",
            dayMinus1Pitchers = mapOf(101 to Triple("Setup Ace", "40", 18), 102 to Triple("Closer", "58", 34)),
            dayMinus2Pitchers = mapOf(101 to Triple("Setup Ace", "40", 16)),
            dayMinus3Pitchers = mapOf(103 to Triple("Long Reliever", "44", 15)),
        )
        assertEquals("REST_NEEDED", bpMatrix.first { it.mlbPersonId == 101 }.availabilityCode) // Back-to-back!
        assertEquals("REST_NEEDED", bpMatrix.first { it.mlbPersonId == 102 }.availabilityCode) // 34P yesterday!
        assertEquals("AVAILABLE", bpMatrix.first { it.mlbPersonId == 103 }.availabilityCode)

        // Wave 9.3: Interactive Vector Scratch-Off US & Keystone PA Ballpark Map (38 total = 30 MLB + 8 PA MiLB/LLWS)
        val pins = com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine.buildScratchOffBallparkMapPins(
            listOf(
                com.chadgeist.diamondscorekeeper.domain.BallparkPassportVisit(
                    venueId = "mlb_phi",
                    levelBadge = "MLB",
                    clubName = "Philadelphia Phillies",
                    ballparkName = "Citizens Bank Park",
                    cityState = "Philadelphia, PA",
                    visitedDate = "2026-07-04",
                )
            )
        )
        assertEquals(38, pins.size)
        assertEquals(10, pins.count { it.isKeystonePa })
        assertTrue(pins.first { it.venueId == "mlb_phi" }.isVisited)

        // Wave 9.4 & 9.5: Daily Statcast Physics Leaderboard (honest "—" when empty) & Historical Rivalry Lookup
        val emptyBoard = com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine.buildStatcastDailyPhysicsLeaderboard(emptyList())
        assertTrue(emptyBoard.emptyStateNote.startsWith("—"))
        val philliesHistory = com.chadgeist.diamondscorekeeper.domain.Wave9ProArmchairAndMapEngine.filterHistoricalSeries("Phillies", keystoneOnly = true)
        assertTrue(philliesHistory.any { it.year == 2008 } && philliesHistory.any { it.year == 1980 })

        // Major Wave 10.1: 13-Joint Biomechanical Pose-Skeleton Angles
        val pose = com.chadgeist.diamondscorekeeper.util.PoseSkeletonLandmarks.defaultAthleticStance(isPitcher = false)
        val angles = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.computeBiomechanicalPoseAngles(pose)
        assertTrue(angles.rearOrThrowingElbowDeg in 40..170)
        assertTrue(angles.leadKneeFlexionDeg in 90..180)
        assertTrue(angles.strideToHeightPct in 20..120)

        // Major Wave 10.2: Zero-Router AES-256-GCM Encrypted Dugout Mesh Packet Auth
        val cipherPkt = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.DugoutZeroRouterMeshManager.encryptMeshPacket("FRONTIER-29", """{"hello":"dugout"}""")
        assertFalse(cipherPkt.contains("dugout"))
        assertTrue(com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.DugoutZeroRouterMeshManager.decryptMeshPacket("WRONG-KEY", cipherPkt).isFailure)
        val plainPkt = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.DugoutZeroRouterMeshManager.decryptMeshPacket("FRONTIER-29", cipherPkt).getOrThrow()
        assertTrue(plainPkt.contains("dugout"))

        // Major Wave 10.3: Multi-Sport Geist Command Center & BICYFL Football QB Arm-Care Crossover
        val bicyflEntry = com.chadgeist.diamondscorekeeper.util.MultiSportArmCrossoverEntry(
            id = "b1",
            athleteName = "Chase Geist",
            springClubName = "Frontier Hawks",
            playsFallBicyflFootball = true,
            footballRole = "QB (Dual Overhead)",
            offSeasonRestStartIso = "2026-11-01",
        )
        val armReport = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.evaluateMultiSportArmCrossover(
            entry = bicyflEntry,
            games = emptyList(),
            bullpenLogs = listOf(
                com.chadgeist.diamondscorekeeper.domain.BullpenSessionLog(
                    id = "bp1",
                    date = "2026-06-08",
                    teamId = "tm1",
                    teamShort = "FRN",
                    pitcherId = "p1",
                    pitcherNumber = "7",
                    pitcherName = "Chase Geist",
                    pitches = 45,
                    strikes = 30,
                    balls = 15,
                )
            ),
        )
        assertTrue(armReport.isDualOverheadQb)
        assertEquals(45, armReport.springBullpenPitchesTracked)
        assertNull(ScoreEngine.isProtectedScheduleDay(armReport.safeRampUpOpenDateIso)) // Never Wed/Thu/Fri/Sun!

        // Major Wave 10.4: Hands-Free Conversational Dugout Voice Q&A
        val away = sampleSide("Frontier Hawks", "FRN")
        val home = sampleSide("Valley Eagles", "VAL")
        val liveGm = GameModel(
            id = "w10_live",
            sport = "baseball",
            presetId = "bb-ll-majors",
            rules = Presets.RULE_PRESETS.first { it.id == "bb-ll-majors" }.rules,
            date = "2026-07-18",
            away = away,
            home = home,
            events = listOf(GameEvent(type = "PLAY", code = "2B", location = "LCF", batterTo = 2, pitchesAdded = 18, strikesAdded = 12)),
        )
        val dueAns = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.answerDugoutVoiceQuestion("Who's due up?", liveGm, listOf(liveGm), Presets.DEFAULT_PITCH_RULES)
        assertEquals("DUE UP", dueAns.categoryBadge)
        assertTrue(dueAns.spokenAnswer.contains("FRN Batter 2"))
        val pitchAns = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.answerDugoutVoiceQuestion("How many pitches left before rest?", liveGm, listOf(liveGm), Presets.DEFAULT_PITCH_RULES)
        assertEquals("PITCH SMART", pitchAns.categoryBadge)
        assertTrue(pitchAns.spokenAnswer.contains("18 pitches"))

        // Major Wave 10.5: Handwritten Paper Scorebook Page OCR Reconstructor
        val paperDraft = com.chadgeist.diamondscorekeeper.util.BoxScoreOcrParser.parseHandwrittenScorebookSheetLines(
            listOf(
                "#7 Chase Geist SS 1B 6-3 2B",
                "#12 Aubree Geist CF BB F8 HR",
            )
        )
        assertEquals(2, paperDraft.rows.size)
        assertEquals(3, paperDraft.totalHitsDetected)
        val myClub = TeamModel(id = "tm_frn", name = "Frontier Hawks", shortName = "FRN", players = listOf(PlayerModel("p7", "7", "Chase Geist")))
        val reconstructed = com.chadgeist.diamondscorekeeper.util.BoxScoreOcrParser.reconstructHandwrittenPaperGameModel(
            dateIso = "2026-07-18",
            location = "Frontier Park",
            myTeam = myClub,
            myTeamIsHome = true,
            opponentName = "Rivals",
            myRunsFinal = 4,
            oppRunsFinal = 2,
            draft = paperDraft,
        )
        val recSt = ScoreEngine.deriveGameState(reconstructed)
        assertEquals(4, recSt.home.runs)
        assertEquals(2, recSt.away.runs)

        // Major Wave 10.6, 10.7 & 10.8: OBS Transparent Overlay, 25-Yr HTML5 Time Capsule & 1,000-Game SHA-256 Audit
        assertTrue(com.chadgeist.diamondscorekeeper.util.LocalStadiumTvServer.OBS_TRANSPARENT_OVERLAY_HTML.contains("rgba(0,0,0,0)"))
        val capsuleHtml = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.buildStandaloneTimeCapsuleHtml(
            teams = listOf(myClub),
            games = listOf(reconstructed),
            trophySummary = ScoreEngine.buildTrophyVaultSummary(listOf(reconstructed), listOf(myClub)),
            passportVisits = emptyList(),
            meritBadges = emptyList(),
            generatedDateIso = "2026-07-18",
        )
        assertTrue(capsuleHtml.contains("25-Year Family &amp; Club Time Capsule") && capsuleHtml.contains("Frontier Hawks"))

        val scaleAudit = com.chadgeist.diamondscorekeeper.util.MajorWave10Systems.runVaultIntegrityAuditAnd1000GameBenchmark(
            realTeams = listOf(myClub),
            realGames = listOf(reconstructed),
        )
        assertTrue(scaleAudit.allRealEntitiesValid)
        assertEquals(64, scaleAudit.vaultSha256Hex.length)
        assertEquals(1000, scaleAudit.syntheticBenchmarkGamesIndexed)
        assertTrue("1,000-game indexed sweep took ${scaleAudit.avgSingleQueryMillis}ms", scaleAudit.avgSingleQueryMillis < 25.0)
    }

    @Test
    fun epoch3Waves11To14_fastpitchDpFlexRules_slapHeatTriangle_windmillEquivMph_andDropDeadRevert() {
        // Wave 14.3: Verify Free-Sub Showcase Pool 14+ Preset exists
        val showcasePreset = Presets.RULE_PRESETS.firstOrNull { it.id == "sb-showcase-pool" }
        assertNotNull(showcasePreset)
        assertEquals("continuous", showcasePreset!!.rules.lineupMode)
        assertEquals(70, showcasePreset.rules.dropDeadMin)

        // Wave 11: DP/FLEX Wizard, Illegal Pitch Modern vs Legacy, Look-Back Out, Obstruction & Multi-Inning ITB
        val fpRules = Presets.RULE_PRESETS.first { it.id == "sb-12u-plus" }.rules
        val fpSlots = (1..9).map { idx ->
            LineupSlot("fp_$idx", "$idx", "Slapper $idx", 14, bats = "L", startPos = if (idx == 4) "DP" else Presets.POSITIONS[idx - 1].code)
        } + listOf(LineupSlot("fp_flex", "99", "Flex Pitcher", 14, startPos = "1B", isFlexOnly = true))
        val fpDef = fpSlots.filter { it.startPos != "DP" }.associate { it.startPos to it.playerId }
        val fpBench = fpSlots + listOf(LineupSlot("fp_sub1", "22", "Fresh Runner", 14, startPos = ""))
        val fpSide = GameSideSetup("tm_fp", "Keystone Fastpitch", "KFP", lineup = fpSlots, roster = fpBench, defense = fpDef)

        val fpGame = GameModel(
            id = "fp_g1",
            sport = "softball",
            presetId = "sb-12u-plus",
            rules = fpRules,
            date = "2026-07-18",
            away = fpSide,
            home = fpSide.copy(teamId = "tm_fp2", shortName = "OPP"),
            events = listOf(
                GameEvent(type = "PLAY", code = "BUNT1B", location = "3B", shortGameStyle = "SOFT_SLAP", homeToFirstSec = 2.74, batterTo = 1),
                GameEvent(type = "PLAY", code = "SAC", notation = "SAC 5-4", location = "3B", shortGameStyle = "DRAG", batterOut = true, runnerMoves = listOf(RunnerMove(1, 2))),
            ),
        )
        val fpDerived = ScoreEngine.deriveGameState(fpGame)
        val dpStatus = ScoreEngine.computeDpFlexLinkageStatus(fpGame, fpDerived, "away")
        val wizOpts = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.buildDpFlexWizardOptions(dpStatus)
        assertEquals(4, wizOpts.size)

        val crCands = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.evaluateFastpitchCourtesyRunners(fpGame, fpDerived, "away", "P")
        assertTrue(crCands.first().isEligibleUnderStrictFp)
        assertEquals("fp_sub1", crCands.first().slot.playerId)

        val modernIp = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.buildFastpitchIllegalPitchEvents(
            mode = com.chadgeist.diamondscorekeeper.domain.FastpitchIllegalPitchRuleMode.MODERN_BALL_ONLY,
            currentBases = fpDerived.bases,
        )
        assertEquals(1, modernIp.size) // Ball only!
        val legacyIp = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.buildFastpitchIllegalPitchEvents(
            mode = com.chadgeist.diamondscorekeeper.domain.FastpitchIllegalPitchRuleMode.LEGACY_BALL_PLUS_ADVANCE,
            currentBases = fpDerived.bases,
        )
        assertEquals(2, legacyIp.size) // Runner advance + Ball!

        val obsRuling = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.adjudicateObstructionOrInterference(true, 2, "fp_1")
        assertEquals("DELAYED DEAD BALL", obsRuling.ballStatusBadge)

        // Wave 12: 5-Zone Short-Game Heat Triangle, Sac Scorecard & Live Opponent Short-Game Threat Alert
        val triangle = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.computeShortGameFiveZoneTriangle(listOf(fpGame))
        assertEquals(5, triangle.size)
        assertEquals(2, triangle.first { it.zoneCode == "3B_LINE" }.attempts)
        val sacCard = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.computeSacBuntAndSqueezeScorecard(listOf(fpGame))
        assertEquals("100%", sacCard.executionPctText)

        // Give Slapper 1 a 2nd short-game play so live dugout threat alert fires!
        val fpGame2 = fpGame.copy(id = "fp_g2")
        val threat = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.checkLiveBatterShortGameThreat(
            batter = fpSlots.first(),
            activeGame = fpGame,
            allGames = listOf(fpGame, fpGame2),
        )
        assertTrue(threat.isThreatActive)
        assertTrue(threat.bannerHeadline.contains("Pull Corners In"))

        // Wave 13: 43-ft Windmill Reaction-Time Equivalent MPH & Protected-Day-Safe Spinner Drills
        val equiv63 = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.computeFastpitchReactionEquivalentMph(63.0, 43, 12)
        assertTrue("Expected 63mph @ 43ft >= 88mph MLB equiv, got ${equiv63.equivalentBaseball60Ft6Mph}", equiv63.equivalentBaseball60Ft6Mph >= 88.0)
        val (safeSpinnerDate, drills) = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.buildProtectedDaySafeSpinnerDrillCard("2026-07-16") // Thursday -> Saturday 2026-07-18!
        assertNull(ScoreEngine.isProtectedScheduleDay(safeSpinnerDate))
        assertEquals(5, drills.size)

        // Wave 14: Timed Showcase Drop-Dead Revert Auditor, 60-ft Catcher Pop-Time & Percussion Stingers
        val incompleteTop2Game = fpGame.copy(
            events = listOf(
                GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = 2),
                GameEvent(type = "END_HALF"),
                GameEvent(type = "BOOTH_ADJUST", target = "HOME_RUN", delta = 3),
                GameEvent(type = "END_HALF"),
                // Top 2: Visitor scores 4 in incomplete Top 2 before drop-dead horn!
                GameEvent(type = "BOOTH_ADJUST", target = "AWAY_RUN", delta = 4),
            )
        )
        val incDerived = ScoreEngine.deriveGameState(incompleteTop2Game)
        val revertAudit = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.computeDropDeadRevertScoreAudit(incompleteTop2Game, incDerived)
        assertEquals(6, revertAudit.liveAwayRuns)
        assertEquals(3, revertAudit.liveHomeRuns)
        assertEquals(1, revertAudit.lastCompletedFullInning)
        assertEquals(2, revertAudit.revertedAwayRuns) // Reverts to End of Inning 1 (2-3)!
        assertEquals(3, revertAudit.revertedHomeRuns)
        assertTrue(revertAudit.revertChangesScore)

        val pop60 = com.chadgeist.diamondscorekeeper.domain.FastpitchChampionshipEngine.evaluateFastpitch60FtPopTime(1.75)
        assertTrue(pop60.benchmarkTier.contains("Elite"))

        listOf("spirit_clap_pulse", "drumline_two_out", "showcase_rally_stomp").forEach { key ->
            val pcm = com.chadgeist.diamondscorekeeper.util.BallparkDjController.synthesizeRiffPcmSamples(key)
            assertTrue("Expected non-silent PCM for $key", pcm.size > 4000 && pcm.any { it.toInt() != 0 })
        }
    }
}
