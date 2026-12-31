package com.chadgeist.diamondscorekeeper.domain

import androidx.compose.ui.geometry.Offset

data class RuleDisputeTopic(
    val id: String,
    val category: String,
    val title: String,
    val situationSummary: String,
    val mlbRuling: String,
    val littleLeagueRuling: String,
    val usssaTravelRuling: String,
    val nfhsHighSchoolRuling: String,
    val fastpitchRuling: String,
)

data class BatLegalityResult(
    val isLegal: Boolean,
    val headline: String,
    val explanation: String,
    val penaltyIfIllegal: String,
)

data class RelayCutScenario(
    val id: String,
    val title: String,
    val coachingCue: String,
    val ballPos: Offset,             // Normalized 0..1 on diamond canvas
    val throwChain: List<Offset>,    // Dotted throw vector chain
    val defenderPositions: Map<String, Pair<Offset, String>>, // PosCode -> (NormCoord, RoleNote)
    val runnerRoutes: List<Pair<Offset, Offset>> = emptyList(), // (StartBaseCoord -> TargetBaseCoord)
    val isBuntOrStealOrigin: Boolean = false,
)

object FieldOpsReference {

    val RULE_TOPICS: List<RuleDisputeTopic> = listOf(
        RuleDisputeTopic(
            id = "infield_fly",
            category = "Baserunning & Outs",
            title = "Infield Fly Rule",
            situationSummary = "Fair fly ball (not line drive or bunt) catchable by an infielder with ordinary effort with runners on 1B & 2B or Bases Loaded and LESS than 2 outs.",
            mlbRuling = "Rule 5.09(a)(12): Batter is out whether caught or dropped. Ball remains LIVE — runners may tag up if caught or advance at their own risk without tagging if dropped.",
            littleLeagueRuling = "Rule 2.00 / 6.05(d): Identical to MLB in Majors & up (check local Minors/Coach-Pitch bylaws where Infield Fly is often disabled).",
            usssaTravelRuling = "Rule 2.00: Identical to MLB (disabled in 8U Coach/Machine Pitch divisions).",
            nfhsHighSchoolRuling = "Rule 2-19 / 8-4-2j: Identical — ball is live, runners advance at own risk.",
            fastpitchRuling = "Rule 8: Identical — must have runners on 1B & 2B (or loaded) and < 2 outs.",
        ),
        RuleDisputeTopic(
            id = "dropped_third",
            category = "Batter-Runner",
            title = "Uncaught / Dropped 3rd Strike",
            situationSummary = "3rd strike is not legally caught in flight (or bounces in the dirt before catcher gloves it).",
            mlbRuling = "Rule 5.05(a)(2): Batter may run to 1B ONLY when 1B is unoccupied (< 2 outs) OR anytime with 2 outs (even if 1B/bases are occupied).",
            littleLeagueRuling = "Rule 6.05(b)(2): Enforced in Majors (10-12), 50/70, Junior & Senior. NOT enforced in Little League Minors/Coach Pitch — batter is automatically out.",
            usssaTravelRuling = "Enforced in 9U+ Open/Kid-Pitch divisions (same 1B occupancy & 2-out rules as MLB).",
            nfhsHighSchoolRuling = "Rule 8-1-1b: Enforced. Batter is out once they enter dead-ball dugout/bench area.",
            fastpitchRuling = "Enforced in 10U/12U+ travel & HS fastpitch under identical 1B occupancy / 2-out rules.",
        ),
        RuleDisputeTopic(
            id = "time_play_third_out",
            category = "Scoring Runs",
            title = "Timing Play — Does Run Score on 3rd Out?",
            situationSummary = "Runner from 3B crosses home plate just before a trailing runner is tagged out for the 3rd out.",
            mlbRuling = "Rule 5.08(a) Exception: Run DOES NOT score if the 3rd out is (1) batter-runner before reaching 1B, (2) a FORCE out at any base, or (3) a preceding runner failing to touch a base. On a NON-FORCE tag out, run counts if plate was touched BEFORE the tag!",
            littleLeagueRuling = "Rule 4.09(a): Identical to MLB — watch ump's timing signal on non-force tags at 2B/3B.",
            usssaTravelRuling = "Identical to MLB Official Baseball Rules.",
            nfhsHighSchoolRuling = "Rule 9-1-1: Identical — force-out or appeal of missed base for 3rd out wipes run; non-force tag is pure timing.",
            fastpitchRuling = "Identical across USA, USSSA, and NFHS Fastpitch.",
        ),
        RuleDisputeTopic(
            id = "obstruction_interference",
            category = "Contact & Right-of-Way",
            title = "Obstruction (Defense) vs. Interference (Offense)",
            situationSummary = "Fielder without the ball blocks baseline/bag (Obstruction) vs. runner hinders fielder making a play on a batted ball (Interference).",
            mlbRuling = "Rule 6.01(h): Type 1 (play being made on obstructed runner) = IMMEDIATE DEAD BALL, minimum 1 base beyond last legally touched. Type 2 (no play on that runner) = delayed dead ball, umpire awards bases to nullify obstruction.",
            littleLeagueRuling = "Rule 7.06(a)/(b): Same Type A (dead ball, min 1 base) vs. Type B (delayed dead ball) distinction. Fielder CANNOT block bag without possession of ball!",
            usssaTravelRuling = "Follows OBR Type 1 / Type 2 Obstruction.",
            nfhsHighSchoolRuling = "Rule 8-3-2: ALL obstruction in NFHS is Delayed Dead Ball AND carries a MANDATORY minimum 1-base award beyond runner's position at time of obstruction!",
            fastpitchRuling = "Delayed dead ball on obstruction; runner cannot be put out between the two bases where obstructed.",
        ),
        RuleDisputeTopic(
            id = "batting_out_of_order",
            category = "Lineup & Appeals",
            title = "Batting Out of Order (BOO)",
            situationSummary = "Wrong batter steps in and completes a plate appearance.",
            mlbRuling = "Rule 6.03(b): If appealed BEFORE improper batter finishes AB -> proper batter simply takes over current count! If appealed AFTER improper batter finishes AB but BEFORE next pitch -> PROPER batter is declared OUT, runners return, and player following the PROPER batter bats next. If 1 pitch is thrown to next batter, improper batter is legalized!",
            littleLeagueRuling = "Rule 6.07: Identical to MLB ('B.O.O. = Proper Batter is Out, Next in order after Proper Batter hits').",
            usssaTravelRuling = "Identical to OBR 6.03(b).",
            nfhsHighSchoolRuling = "Rule 7-1-1 / 7-1-2: Identical mechanics and timing window.",
            fastpitchRuling = "Identical — always check lineup card order immediately before throwing next pitch!",
        ),
        RuleDisputeTopic(
            id = "pitcher_catcher_trap",
            category = "Pitching & Arm Safety",
            title = "Pitcher ↔ Catcher Same-Day Eligibility",
            situationSummary = "Moving a player from Catcher to Pitcher or Pitcher to Catcher in the same game/day.",
            mlbRuling = "Allowed (though team loses DH if DH/Pitcher moves to a defensive position under Rule 5.11).",
            littleLeagueRuling = "Reg VI(a) & (c): (1) Any player who catches in 4 OR MORE innings (even 1 pitch in the 4th inning!) is INELIGIBLE to pitch that calendar day. (2) Any pitcher who throws 41+ pitches CANNOT move to Catcher that day. (3) Catcher <=3 inn who then throws 21+ pitches CANNOT return to Catcher!",
            usssaTravelRuling = "No P<->C restriction in standard USSSA rulebook, only daily/weekend inning limits (check state tournament director packet).",
            nfhsHighSchoolRuling = "PIAA / State Pitch-Count policy governs max daily pitches & rest days; no automatic 4-inning catcher ban unless state supplement specifies.",
            fastpitchRuling = "No Pitch Smart P<->C lock in fastpitch; free re-entry governed by DP/FLEX & sub rules.",
        ),
        RuleDisputeTopic(
            id = "balks_feint_third",
            category = "Pitching Mechanics",
            title = "Balks & Fake-to-3B / Turn-to-1B Move",
            situationSummary = "Pitcher flinches from set without coming to a complete stop, drops ball on rubber, or fakes throw to 3B.",
            mlbRuling = "Rule 6.02(a): Immediate/delayed dead ball (unless all runners & batter advance 1 base on pitch). Faking to 3B from the rubber is a BALK in MLB!",
            littleLeagueRuling = "NO BALKS in LL Minors or Majors (46/60) — illegal pitch is simply called a BALL (Rule 8.05). Balks ARE enforced in Intermediate 50/70, Junior, and Senior League (3B feint is a balk in 50/70+).",
            usssaTravelRuling = "Balks enforced in 9U+ Open (often 1 warning per pitcher in 9U/10U). Follows OBR — 3B feint from rubber is a balk.",
            nfhsHighSchoolRuling = "Rule 6-2-4: Immediate DEAD BALL on all balks in High School! NOTE: The fake-to-3B / throw-to-1B move IS STILL LEGAL in NFHS High School rules!",
            fastpitchRuling = "Illegal Pitch (leaping/crow-hop rules updated to allow replant-free drive; penalty is Ball on batter, no automatic runner advance in updated NFHS/USA).",
        ),
        RuleDisputeTopic(
            id = "overthrow_out_of_play",
            category = "Base Awards",
            title = "Overthrow Into Dead-Ball Territory (2-Base Award)",
            situationSummary = "Fielder throws ball over 1B fence or into open dugout.",
            mlbRuling = "Rule 5.06(b)(4)(G): 2 bases awarded. Measured from TIME OF PITCH ONLY if it is the FIRST play made by an INFIELDER after the pitch. All subsequent plays by infielders, or ANY throw by an outfielder, are 2 bases from runner's position at TIME OF THROW!",
            littleLeagueRuling = "Rule 7.05(g): Identical to MLB (1st play by infielder = 2 bases from Time of Pitch; otherwise Time of Throw).",
            usssaTravelRuling = "Identical to MLB 5.06(b)(4)(G).",
            nfhsHighSchoolRuling = "Rule 8-3-3c / 8-3-5: Identical Time-of-Pitch vs. Time-of-Throw rule.",
            fastpitchRuling = "2 bases from Time of Throw on all fielding throws (check specific tournament ground rules).",
        ),
        RuleDisputeTopic(
            id = "headfirst_slide_contact",
            category = "Sliding & Safety",
            title = "Head-First Slides & Home-Plate Collisions",
            situationSummary = "Runner slides head-first advancing to a base or collides with catcher without sliding.",
            mlbRuling = "Head-first slides legal everywhere. Rule 6.01(i): Runner may not deviate from direct pathway to initiate home-plate collision; catcher cannot block pathway without the ball.",
            littleLeagueRuling = "Rule 7.08(a)(4): In LL Majors & below, a runner is AUTOMATICALLY OUT if they slide HEAD-FIRST while ADVANCING to a base! (Diving head-first BACK to a base IS legal. Head-first slides advancing ARE legal in 50/70, Junior & Senior).",
            usssaTravelRuling = "Head-first slides ARE LEGAL at all bases unless wearing a batting helmet with C-flap/chinstrap prohibition in local park rules.",
            nfhsHighSchoolRuling = "Head-first slides legal. Rule 2-32 / 8-4-2b: Force-play slide rule requires sliding directly into bag; malicious contact = immediate Out + Ejection.",
            fastpitchRuling = "Head-first slides legal; malicious contact / hurdle rules strictly enforced.",
        ),
        RuleDisputeTopic(
            id = "courtesy_runner",
            category = "Substitutions",
            title = "Courtesy Runners for Pitcher & Catcher",
            situationSummary = "Putting a speed runner on base for the current Pitcher or Catcher to speed up gear changes.",
            mlbRuling = "Not permitted in MLB/MiLB (must use official pinch-runner substitution).",
            littleLeagueRuling = "Rule 7.14(b): Permitted for Pitcher and/or Catcher of record when there are 2 OUTS. In Continuous Batting Order, courtesy runner MUST be the player who made the LAST OUT!",
            usssaTravelRuling = "Allowed anytime for Pitcher/Catcher of record: must use an unused substitute, or if batting continuous roster, the LAST recorded out.",
            nfhsHighSchoolRuling = "Speed-Up Rules: Allowed anytime for P and C using a player who has NOT participated in the game yet (same courtesy runner cannot run for both P and C in same game).",
            fastpitchRuling = "Allowed for Pitcher & Catcher per USA/USSSA/NFHS courtesy-runner eligibility.",
        ),
        RuleDisputeTopic(
            id = "missed_base_appeal",
            category = "Lineup & Appeals",
            title = "Missed Base or Left Early on Tag-Up Appeal",
            situationSummary = "Runner misses 1B/2B/3B/Home or leaves bag before fly ball is first touched.",
            mlbRuling = "Rule 5.09(c): LIVE-BALL appeal ONLY! Defense must hold live ball and tag the runner or missed base unmistakably before the next pitch/play.",
            littleLeagueRuling = "Rule 7.10: Live-ball appeal only (pitcher steps off rubber and throws to base or fielder tags base while ball is live).",
            usssaTravelRuling = "Live-ball appeal per OBR (note: some 8U/rec leagues permit dead-ball verbal).",
            nfhsHighSchoolRuling = "Rule 8-2-5 / 8-2-6: NFHS allows EITHER a live-ball physical appeal OR a DEAD-BALL VERBAL appeal by the coach or defensive player!",
            fastpitchRuling = "Dead-ball verbal OR live-ball appeal permitted in NFHS/USA Fastpitch before next pitch.",
        ),
        RuleDisputeTopic(
            id = "runner_hit_by_batted_ball",
            category = "Contact & Right-of-Way",
            title = "Runner Hit by Fair Batted Ball",
            situationSummary = "Baserunner in fair territory is struck by a teammate's ground ball.",
            mlbRuling = "Rule 5.09(b)(7): Dead ball, runner is OUT and batter awarded 1B (1B hit) UNLESS ball has passed a non-pitcher infielder and NO OTHER infielder had a play on the ball.",
            littleLeagueRuling = "Rule 7.08(f): Identical — note that touching the bag does NOT protect the runner (except Infield Fly!).",
            usssaTravelRuling = "Identical to OBR.",
            nfhsHighSchoolRuling = "Rule 8-4-2k: Identical — base is NOT a sanctuary from a fair batted ball.",
            fastpitchRuling = "Identical (exception if runner is on bag and closest infielder is playing in front of the bag in specific fastpitch codes).",
        ),
    )

    fun checkBatLegality(
        leagueCode: String,   // "LL_MAJORS" | "LL_5070_JR" | "CAL_RIPKEN" | "PONY" | "USSSA" | "NFHS_HS" | "WOOD_ONLY" | "FASTPITCH"
        stampCode: String,    // "USABAT" | "USSSA_115" | "BBCOR" | "WOOD" | "FP_120"
        dropWeight: Int,      // e.g. -10, -8, -5, -3
        barrelCode: String = "2_5_8", // "2_1_4" | "2_5_8" | "2_3_4"
    ): BatLegalityResult {
        if (barrelCode == "2_3_4" && leagueCode in setOf("LL_MAJORS", "LL_5070_JR", "CAL_RIPKEN", "PONY", "NFHS_HS", "FASTPITCH")) {
            return BatLegalityResult(
                isLegal = false,
                headline = "✕ ILLEGAL 2 3/4\" BIG BARREL FOR THIS DIVISION!",
                explanation = "2 3/4\" big-barrel bats are only permitted in USSSA Travel Baseball — Little League, Cal Ripken, PONY, and NFHS cap baseball barrels at 2 5/8\" (and Fastpitch at 2 1/4\").",
                penaltyIfIllegal = "Remove bat before stepping into the batter's box to avoid automatic out / coach restriction penalties.",
            )
        }
        return when (leagueCode) {
            "LL_MAJORS", "CAL_RIPKEN" -> {
                val divTitle = if (leagueCode == "CAL_RIPKEN") "CAL RIPKEN / BABE RUTH (12U)" else "LITTLE LEAGUE (46/60)"
                val ok = stampCode == "USABAT" || stampCode == "WOOD"
                if (ok) {
                    BatLegalityResult(
                        isLegal = true,
                        headline = "✓ LEGAL FOR $divTitle",
                        explanation = "USABat and one-piece solid wood bats (up to 2 5/8\" barrel) are approved.",
                        penaltyIfIllegal = "",
                    )
                } else {
                    BatLegalityResult(
                        isLegal = false,
                        headline = "✕ ILLEGAL BAT IN $divTitle!",
                        explanation = "USSSA 1.15 BPF, BBCOR (in 12U/Majors without USABat stamp), and Fastpitch bats are strictly prohibited.",
                        penaltyIfIllegal = "Rule 6.06(d): Once batter enters box, defense may elect batter OUT or take play result; bat removed from game.",
                    )
                }
            }

            "LL_5070_JR", "PONY" -> {
                val divTitle = if (leagueCode == "PONY") "PONY BASEBALL (13U/14U)" else "LL 50/70 & JUNIOR LEAGUE"
                val ok = stampCode in setOf("USABAT", "BBCOR", "WOOD")
                if (ok) {
                    BatLegalityResult(
                        isLegal = true,
                        headline = "✓ LEGAL FOR $divTitle",
                        explanation = "USABat, BBCOR .50, and Wood bats (up to 2 5/8\" barrel, max 34\" length) are legal.",
                        penaltyIfIllegal = "",
                    )
                } else {
                    BatLegalityResult(
                        isLegal = false,
                        headline = "✕ ILLEGAL BAT IN $divTitle",
                        explanation = "USSSA 1.15 BPF thumbprint bats are NOT legal in $divTitle.",
                        penaltyIfIllegal = "Illegal bat penalty — defense option of Out or play result + bat removed.",
                    )
                }
            }

            "WOOD_ONLY" -> {
                val ok = stampCode == "WOOD"
                if (ok) {
                    BatLegalityResult(
                        isLegal = true,
                        headline = "✓ LEGAL FOR WOOD-BAT TOURNAMENT",
                        explanation = "Solid 1-piece wood (or tournament-approved composite wood with BBCOR/wood certification) is ready for play.",
                        penaltyIfIllegal = "",
                    )
                } else {
                    BatLegalityResult(
                        isLegal = false,
                        headline = "✕ ALLOY / COMPOSITE BARREL NOT PERMITTED",
                        explanation = "Wood-bat tournaments prohibit USABat, USSSA 1.15, and metal BBCOR barrels.",
                        penaltyIfIllegal = "Batter declared out upon entering box and bat removed from dugout.",
                    )
                }
            }

            "USSSA" -> {
                val okStamp = stampCode in setOf("USSSA_115", "USABAT", "BBCOR", "WOOD")
                if (okStamp) {
                    val dropNote = if (dropWeight < -5) "Note: Check 13U/14U division rules (-8/-5 cap in 13U/14U AA/AAA; 14U Majors requires BBCOR -3)." else "Approved drop weight across youth & 14U travel."
                    BatLegalityResult(
                        isLegal = true,
                        headline = "✓ LEGAL FOR USSSA TRAVEL BASEBALL",
                        explanation = "USSSA 1.15 BPF thumbprint, USABat, BBCOR .50, and Wood bats (up to 2 3/4\" barrel) are approved. $dropNote",
                        penaltyIfIllegal = "",
                    )
                } else {
                    BatLegalityResult(
                        isLegal = false,
                        headline = "✕ ILLEGAL BAT IN USSSA BASEBALL",
                        explanation = "Fastpitch 1.20 BPF / 2 1/4\" softball bats cannot be used in USSSA baseball.",
                        penaltyIfIllegal = "USSSA 7.01.C: Batter declared out, runners return, bat removed from dugout.",
                    )
                }
            }

            "NFHS_HS" -> {
                val ok = (stampCode == "BBCOR" && dropWeight >= -3) || stampCode == "WOOD"
                if (ok) {
                    BatLegalityResult(
                        isLegal = true,
                        headline = "✓ LEGAL FOR NFHS HIGH SCHOOL / LEGION",
                        explanation = "Certified BBCOR .50 (max -3 drop, max 2 5/8\" barrel) and solid Wood bats meet all PIAA / NFHS High School requirements.",
                        penaltyIfIllegal = "",
                    )
                } else {
                    BatLegalityResult(
                        isLegal = false,
                        headline = "✕ ILLEGAL IN HIGH SCHOOL (BBCOR -3 REQUIRED)",
                        explanation = "Any drop lighter than -3 (${dropWeight}) or lacking the BBCOR .50 stamp (including USABat and USSSA 1.15) is illegal in NFHS play.",
                        penaltyIfIllegal = "NFHS 7-4-1a / 4-1-3b: Batter is IMMEDIATELY OUT upon entering batter's box, runners return, and head coach is restricted to the dugout!",
                    )
                }
            }

            else -> { // FASTPITCH
                val ok = stampCode == "FP_120"
                if (ok) {
                    BatLegalityResult(
                        isLegal = true,
                        headline = "✓ LEGAL FASTPITCH SOFTBALL BAT",
                        explanation = "Certified USA/ASA & USSSA 1.20 BPF Fastpitch bats (2 1/4\" barrel) are approved for 10U/12U/14U/HS fastpitch.",
                        penaltyIfIllegal = "",
                    )
                } else {
                    BatLegalityResult(
                        isLegal = false,
                        headline = "✕ ILLEGAL IN FASTPITCH SOFTBALL",
                        explanation = "Baseball bats (2 5/8\" / 2 3/4\" barrel USABat, USSSA 1.15, or BBCOR) are illegal in fastpitch softball.",
                        penaltyIfIllegal = "Batter declared out upon entering box and bat removed from game.",
                    )
                }
            }
        }
    }

    val BASE_DEFENSIVE_ALIGNMENT: Map<String, Offset> = mapOf(
        "P" to Offset(0.50f, 0.61f),
        "C" to Offset(0.50f, 0.87f),
        "1B" to Offset(0.68f, 0.54f),
        "2B" to Offset(0.59f, 0.40f),
        "SS" to Offset(0.41f, 0.40f),
        "3B" to Offset(0.32f, 0.54f),
        "LF" to Offset(0.24f, 0.25f),
        "CF" to Offset(0.50f, 0.19f),
        "RF" to Offset(0.76f, 0.25f),
    )

    val RELAY_SCENARIOS: List<RelayCutScenario> = listOf(
        RelayCutScenario(
            id = "rf_single_r1",
            title = "Single to RF (Runner on 1B → 3B)",
            coachingCue = "SS (or 3B/SS league system: 1B/SS) cuts to 3B • 2B covers 1B/2B • P backs up behind 3B in foul ground!",
            ballPos = Offset(0.78f, 0.30f),
            throwChain = listOf(Offset(0.78f, 0.30f), Offset(0.48f, 0.49f), Offset(0.30f, 0.58f)),
            runnerRoutes = listOf(
                Offset(0.70f, 0.58f) to Offset(0.30f, 0.58f), // R1 -> 3B
                Offset(0.50f, 0.86f) to Offset(0.70f, 0.58f), // BR -> 1B
            ),
            defenderPositions = mapOf(
                "RF" to (Offset(0.78f, 0.30f) to "Charge cleanly & hit cutoff chest-high toward 3B"),
                "CF" to (Offset(0.66f, 0.19f) to "Sprint over to back up RF"),
                "LF" to (Offset(0.18f, 0.54f) to "Back up overthrow behind 3B"),
                "SS" to (Offset(0.48f, 0.49f) to "CUT TO 3B (line up RF-to-3B string)"),
                "2B" to (Offset(0.50f, 0.36f) to "Cover 2B bag for back-pick on BR"),
                "3B" to (Offset(0.30f, 0.58f) to "Straddle 3B bag & call 'BALL!'"),
                "1B" to (Offset(0.70f, 0.58f) to "Watch BR touch 1B, then trail toward 2B"),
                "P" to (Offset(0.20f, 0.63f) to "BACK UP 3B IN FOUL TERRITORY"),
                "C" to (Offset(0.50f, 0.85f) to "Protect open Home Plate"),
            ),
        ),
        RelayCutScenario(
            id = "lf_single_r2",
            title = "Single to LF (Runner on 2B → Home)",
            coachingCue = "SS cuts Home • 3B covers 3rd • 2B covers 2B • P backs up Home Plate!",
            ballPos = Offset(0.20f, 0.30f),
            throwChain = listOf(Offset(0.20f, 0.30f), Offset(0.38f, 0.60f), Offset(0.50f, 0.86f)),
            runnerRoutes = listOf(
                Offset(0.50f, 0.36f) to Offset(0.50f, 0.86f), // R2 -> Home
                Offset(0.50f, 0.86f) to Offset(0.70f, 0.58f), // BR -> 1B
            ),
            defenderPositions = mapOf(
                "LF" to (Offset(0.20f, 0.30f) to "Charge & hit SS chest-high"),
                "CF" to (Offset(0.34f, 0.18f) to "Back up LF"),
                "RF" to (Offset(0.76f, 0.34f) to "Back up 2B throws"),
                "SS" to (Offset(0.38f, 0.60f) to "CUT TO HOME (hands up)"),
                "3B" to (Offset(0.30f, 0.58f) to "Cover 3B bag"),
                "2B" to (Offset(0.50f, 0.38f) to "Cover 2B bag"),
                "1B" to (Offset(0.70f, 0.58f) to "Watch batter-runner turn"),
                "P" to (Offset(0.50f, 0.94f) to "BACK UP HOME BEHIND C"),
                "C" to (Offset(0.50f, 0.85f) to "Call 'Cut 2!' or 'Let it go!'"),
            ),
        ),
        RelayCutScenario(
            id = "lcf_double_r1",
            title = "Double to LCF Gap (R1 & R2 Tandem Relay)",
            coachingCue = "SS leads Tandem Relay • 2B trails SS by 15 ft • 1B cuts bottom to Home • P backs up Home!",
            ballPos = Offset(0.30f, 0.13f),
            throwChain = listOf(Offset(0.30f, 0.13f), Offset(0.37f, 0.36f), Offset(0.50f, 0.86f)),
            runnerRoutes = listOf(
                Offset(0.70f, 0.58f) to Offset(0.50f, 0.86f), // R1 -> Home
                Offset(0.50f, 0.86f) to Offset(0.50f, 0.36f), // BR -> 2B
            ),
            defenderPositions = mapOf(
                "CF" to (Offset(0.31f, 0.13f) to "Field & hit lead relay (SS)"),
                "LF" to (Offset(0.20f, 0.19f) to "Communicate & back up CF"),
                "RF" to (Offset(0.68f, 0.36f) to "Rotate in to back up 2B"),
                "SS" to (Offset(0.37f, 0.36f) to "LEAD RELAY out in grass"),
                "2B" to (Offset(0.42f, 0.46f) to "TRAIL RELAY / cover 2B"),
                "3B" to (Offset(0.30f, 0.58f) to "Hold 3B bag"),
                "1B" to (Offset(0.53f, 0.67f) to "CUT TO HOME in front of mound"),
                "P" to (Offset(0.42f, 0.93f) to "Split 3B & Home backup"),
                "C" to (Offset(0.50f, 0.85f) to "Direct tandem & bottom cut"),
            ),
        ),
        RelayCutScenario(
            id = "rf_corner_triple",
            title = "Deep Corner Hit to RF Line",
            coachingCue = "2B goes out as Lead Relay • SS trails/covers 2B • 1B cuts Home • P backs up 3B/Home!",
            ballPos = Offset(0.86f, 0.24f),
            throwChain = listOf(Offset(0.86f, 0.24f), Offset(0.68f, 0.40f), Offset(0.30f, 0.58f)),
            runnerRoutes = listOf(
                Offset(0.50f, 0.86f) to Offset(0.30f, 0.58f), // BR -> 3B
            ),
            defenderPositions = mapOf(
                "RF" to (Offset(0.85f, 0.24f) to "Barehand/glove & hit 2B"),
                "CF" to (Offset(0.72f, 0.18f) to "Sprint over to back up RF"),
                "LF" to (Offset(0.22f, 0.48f) to "Back up overthrow behind 3B!"),
                "2B" to (Offset(0.68f, 0.40f) to "LEAD RELAY down RF line"),
                "SS" to (Offset(0.50f, 0.38f) to "Cover 2B / trail relay"),
                "1B" to (Offset(0.56f, 0.66f) to "Bottom cut to Home"),
                "3B" to (Offset(0.30f, 0.58f) to "Straddle 3B bag for tag"),
                "P" to (Offset(0.20f, 0.64f) to "BACK UP 3B IN FOUL TERRITORY"),
                "C" to (Offset(0.50f, 0.85f) to "Protect Home Plate"),
            ),
        ),
        RelayCutScenario(
            id = "first_third_bunt",
            title = "1st & 3rd Bunt Defense",
            coachingCue = "P & 1B charge bunt • 3B protects 3B until P commits, then retreats to 3B • 2B covers 1B • SS covers 2B!",
            ballPos = Offset(0.55f, 0.74f),
            throwChain = listOf(Offset(0.55f, 0.74f), Offset(0.50f, 0.85f), Offset(0.70f, 0.58f)),
            runnerRoutes = listOf(
                Offset(0.70f, 0.58f) to Offset(0.50f, 0.36f), // R1 -> 2B
                Offset(0.50f, 0.86f) to Offset(0.70f, 0.58f), // BR -> 1B
            ),
            defenderPositions = mapOf(
                "P" to (Offset(0.52f, 0.73f) to "Field bunt, freeze/check R3 first, then fire to 1B (2B covering)"),
                "1B" to (Offset(0.58f, 0.71f) to "Charge hard down 1B line for push/drag"),
                "2B" to (Offset(0.70f, 0.58f) to "COVER 1B BAG (inside edge)"),
                "SS" to (Offset(0.50f, 0.38f) to "Cover 2B bag to hold R1"),
                "3B" to (Offset(0.31f, 0.60f) to "Hold R3 close & cover 3B bag"),
                "C" to (Offset(0.50f, 0.85f) to "Protect Home Plate & call 'FOUR!' or 'ONE!'"),
                "RF" to (Offset(0.84f, 0.56f) to "Sprint in to back up throw to 1B"),
                "CF" to (Offset(0.50f, 0.22f) to "Back up 2B"),
                "LF" to (Offset(0.20f, 0.56f) to "Back up 3B"),
            ),
        ),
        RelayCutScenario(
            id = "first_third_steal",
            title = "1st & 3rd Double-Steal Defense",
            coachingCue = "C throws hard through to SS in front of 2B • SS checks R3 break & cuts Home if R3 commits!",
            ballPos = Offset(0.50f, 0.85f),
            throwChain = listOf(Offset(0.50f, 0.85f), Offset(0.50f, 0.46f), Offset(0.50f, 0.85f)),
            runnerRoutes = listOf(
                Offset(0.70f, 0.58f) to Offset(0.50f, 0.36f),
            ),
            isBuntOrStealOrigin = true,
            defenderPositions = mapOf(
                "C" to (Offset(0.50f, 0.85f) to "Look R3 back, fire 2B line"),
                "P" to (Offset(0.50f, 0.62f) to "Duck throw cleanly!"),
                "SS" to (Offset(0.50f, 0.46f) to "SHORT CUT 12ft in front of 2B"),
                "2B" to (Offset(0.50f, 0.36f) to "Take tag at 2B if R3 holds"),
                "3B" to (Offset(0.30f, 0.58f) to "Yell 'HOME! HOME!' if R3 breaks"),
                "1B" to (Offset(0.70f, 0.58f) to "Trail R1"),
                "CF" to (Offset(0.50f, 0.20f) to "Back up 2B throw"),
                "LF" to (Offset(0.26f, 0.30f) to "Back up 3B rundown"),
                "RF" to (Offset(0.74f, 0.30f) to "Back up 1B/2B rundown"),
            ),
        ),
        RelayCutScenario(
            id = "bunt_wheel",
            title = "1st & 2nd Bunt Coverage / Wheel Play",
            coachingCue = "P & 1B crash bunt • 3B crashes & SS rotates early to 3B bag on Wheel!",
            ballPos = Offset(0.45f, 0.74f),
            throwChain = listOf(Offset(0.45f, 0.74f), Offset(0.30f, 0.58f)),
            runnerRoutes = listOf(
                Offset(0.50f, 0.36f) to Offset(0.30f, 0.58f),
                Offset(0.70f, 0.58f) to Offset(0.50f, 0.36f),
            ),
            defenderPositions = mapOf(
                "P" to (Offset(0.46f, 0.73f) to "Attack 3B-side bunt & listen to C"),
                "1B" to (Offset(0.60f, 0.70f) to "Crash 1B-side bunt lane"),
                "2B" to (Offset(0.70f, 0.58f) to "COVER 1B BAG"),
                "SS" to (Offset(0.30f, 0.58f) to "WHEEL TO 3B BAG (or cover 2B)"),
                "3B" to (Offset(0.38f, 0.68f) to "Crash hard on Wheel signal"),
                "CF" to (Offset(0.50f, 0.36f) to "Sprint in to cover open 2B"),
                "LF" to (Offset(0.18f, 0.56f) to "Back up throw at 3B!"),
                "RF" to (Offset(0.82f, 0.56f) to "Back up throw at 1B!"),
                "C" to (Offset(0.50f, 0.85f) to "Quarterback play ('THREE!' / 'ONE!')"),
            ),
        ),
    )

    val SPORTS_MERIT_BADGE_REQUIREMENTS: List<MeritBadgeRequirementDef> = listOf(
        MeritBadgeRequirementDef(
            id = "sp_1a",
            code = "Req 1a",
            title = "Health Hazards, Heat/Hydration & Concussion Safety",
            detail = "Explain ways to prevent heat illness, dehydration, and overuse injuries, and describe concussion warning signs and mandatory removal from play.",
        ),
        MeritBadgeRequirementDef(
            id = "sp_1b",
            code = "Req 1b",
            title = "First Aid for Sprains, Strains, Blisters & Bruises",
            detail = "Demonstrate first-aid steps for sprains, strains, contusions, abrasions, and blisters, plus pre-season medical exam verification.",
        ),
        MeritBadgeRequirementDef(
            id = "sp_2",
            code = "Req 2",
            title = "Warm-Up, Cool-Down & Open-Day Training Plan",
            detail = "Explain dynamic warm-up and cool-down importance and maintain a personal training chart (scheduled strictly on open Mon/Tue/Sat days).",
        ),
        MeritBadgeRequirementDef(
            id = "sp_3",
            code = "Req 3",
            title = "Official Rules, Equipment Care & Scout Law Sportsmanship",
            detail = "Discuss official sport rules, officiating signals, safe equipment inspection (NOCSAE helmets, bats, throat guards), and Scout Oath/Law sportsmanship.",
        ),
        MeritBadgeRequirementDef(
            id = "sp_4",
            code = "Req 4",
            title = "Organized Team Season Participation & Practice Habits",
            detail = "Take part in organized competitive team play, demonstrating consistent attendance, hustle, teamwork, and respect for coaches and officials.",
        ),
        MeritBadgeRequirementDef(
            id = "sp_5",
            code = "Req 5",
            title = "Personal Skill & Conditioning Improvement Review",
            detail = "Review real Baseline-to-Current skill and sprint logs with your Merit Badge Counselor and discuss personal growth over the season.",
        ),
    )

    val ATHLETICS_MERIT_BADGE_REQUIREMENTS: List<MeritBadgeRequirementDef> = listOf(
        MeritBadgeRequirementDef(
            id = "ath_1",
            code = "Req 1",
            title = "First Aid, Heat Safety & Warm-Up / Cool-Down Routine",
            detail = "Show first aid for athletic injuries and demonstrate a safe dynamic warm-up and post-workout cool-down routine.",
        ),
        MeritBadgeRequirementDef(
            id = "ath_2",
            code = "Req 2",
            title = "Healthy Nutrition, Hydration & Daily Fitness Habits",
            detail = "Track healthy hydration, sleep, and physical conditioning habits across the training period.",
        ),
        MeritBadgeRequirementDef(
            id = "ath_3",
            code = "Req 3",
            title = "Four Event Groups Baseline & Multi-Month Improvement",
            detail = "Record real baseline and follow-up marks across sprinting (Home-to-1B / 60-Yd), agility/jumping, throwing/core, and endurance on open practice days.",
        ),
        MeritBadgeRequirementDef(
            id = "ath_4",
            code = "Req 4",
            title = "Track & Field / Athletic Competition Rules & Signals",
            detail = "Explain rules of athletic events, false starts, lane/exchange rules, and fair competition standards.",
        ),
        MeritBadgeRequirementDef(
            id = "ath_5",
            code = "Req 5",
            title = "Plan & Help Conduct an Athletic Clinic or Meet",
            detail = "Help organize and run a youth diamond/athletic station workout or friendly skills competition.",
        ),
        MeritBadgeRequirementDef(
            id = "ath_6",
            code = "Req 6",
            title = "Scout Oath & Scout Law Character Reflection",
            detail = "Discuss with your Counselor how fair play, perseverance, and helping younger teammates reflect the Scout Oath and Scout Law.",
        ),
    )

    val DEFAULT_COACH_GEAR_CHECKLIST: List<Pair<String, String>> = listOf(
        "med_ice" to "🩺 Instant Cold Packs (x4) & Elastic Wrap",
        "med_gauze" to "🩺 Sterile Gauze, Bandages, Tape & Antiseptic Wipes",
        "balls_game" to "⚾ Official Game Baseballs / Softballs (New + Dry Backups)",
        "lineup_cards" to "📋 Lineup Cards, Dugout Fence Sheet & Pens",
        "catcher_gear" to "🛡️ Catcher Helmet, Throat Guard, Chest Protector & Guards",
        "bats_helmets" to "🏏 Verified Legal Bats & Chinstrap/Faceguard Check",
        "water_shade" to "💧 Team Cooler, Electrolytes & Cooling Towels",
        "warmup_gear" to "🎯 Tee, Heavy Balls / Wiffles & Throw-Down Bases",
    )

    val PLATE_MEETING_GROUND_RULES_CHECKLIST: List<Pair<String, String>> = listOf(
        "pm_homebook" to "📖 Official Homebook & Pitch-Count Book Designated",
        "pm_lineups" to "📋 Lineup Cards Exchanged (Numbers, Subs & Resting Pitchers)",
        "pm_clock" to "⏱️ Official Time Limit Confirmed (No New Inning vs. Drop-Dead)",
        "pm_bats" to "🏏 Bat Stamp Confirmed (USABat / USSSA 1.15 / BBCOR -3 / FP 1.20)",
        "pm_courtesy" to "🏃 Courtesy Runner Rule Confirmed (P & C • 2 Outs / Last Out)",
        "pm_deadball" to "🚧 Out-of-Play Lines Confirmed (Dugouts, Fence Gaps, Overhang)",
        "pm_mercy" to "⚖️ Per-Inning Run Cap & Mercy Rule Confirmed (15/3 • 10/4 • 8/5)",
    )

    val PRE_GAME_EQUIPMENT_SAFETY_CHECKLIST: List<Pair<String, String>> = listOf(
        "safe_helmets" to "⛑️ Batting Helmets: NOCSAE stamp intact, double earflaps, zero cracks/missing foam, C-flaps factory-mounted",
        "safe_catcher" to "🛡️ Catcher Gear: Dangling throat guard attached (mandatory in LL/youth even on hockey masks!), ear coverage & chest protector",
        "safe_bats" to "🏏 Bat Rack Inspection: Correct league barrel stamp, no dents/rattles/flat spots, tight endcaps & intact grip tape",
        "safe_cleats" to "👟 Footwear Check: Molded/rubber cleats only for 12U & 46/60 turf mounds (metal spikes only in 13U+ where permitted)",
        "safe_bases" to "⬜ Field & Bases: Breakaway/disengaging bases seated flush, double 1B (if used), zero exposed anchor stakes",
        "safe_jewelry" to "⌚ Player Check: Dangling jewelry removed, medical alert tags taped, hard casts/splints padded & cleared",
        "safe_cup" to "🧤 Protective Cup & Heart Guard: Verified for all catchers & youth infielders/pitchers per league safety code",
        "safe_aed" to "🚑 Emergency Readiness: First-aid ice packs in dugout, complex AED location & lightning shelter noted",
    )
}
