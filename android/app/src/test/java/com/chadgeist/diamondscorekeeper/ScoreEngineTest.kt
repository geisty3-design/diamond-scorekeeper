package com.chadgeist.diamondscorekeeper

import com.chadgeist.diamondscorekeeper.domain.GameEvent
import com.chadgeist.diamondscorekeeper.domain.GameModel
import com.chadgeist.diamondscorekeeper.domain.GameSideSetup
import com.chadgeist.diamondscorekeeper.domain.LineupSlot
import com.chadgeist.diamondscorekeeper.domain.Presets
import com.chadgeist.diamondscorekeeper.domain.ScoreEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertTrue(insights.practiceFocus.isNotEmpty())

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
}
