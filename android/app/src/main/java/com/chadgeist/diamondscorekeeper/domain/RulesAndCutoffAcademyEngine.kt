package com.chadgeist.diamondscorekeeper.domain

import java.util.Locale
import kotlin.math.hypot
import kotlin.math.roundToInt

data class RulesQuizScenario(
    val id: Int,
    val sportCategory: String, // "BASEBALL" | "FASTPITCH" | "BOTH"
    val topicBadge: String,
    val situationQuestion: String,
    val choices: List<String>,
    val correctChoiceIndex: Int,
    val officialCitation: String,
    val explanation: String,
)

data class StolenBaseBatteryAttribution(
    val basepathFeet: Int,
    val slideStepSec: Double,
    val catcherPopSec: Double,
    val totalBatteryTimeSec: Double,
    val benchmarkRunnerSec: Double,
    val pitcherSharePct: Int,
    val catcherSharePct: Int,
    val primaryAttributionHeadline: String,
    val coachingCue: String,
)

data class CutoffQuizScenario(
    val id: String,
    val title: String,
    val situationText: String,
    val idealCoordsByPos: Map<String, Pair<Float, Float>>, // Normalized 0..1 diamond coords (0.5, 0.85 = Home)
    val dutyByPos: Map<String, String>,
)

data class CutoffDragGrade(
    val positionCode: String,
    val scoreOutOf100: Int,
    val gradeBadge: String,
    val distanceNorm: Float,
    val idealCoord: Pair<Float, Float>,
    val dutyExplanation: String,
)

data class ThirdBaseSignSystem(
    val indicatorTouch: String = "Left Forearm",
    val stealTouch: String = "Belt",
    val buntTouch: String = "Cap Brim",
    val takeTouch: String = "Right Shoulder",
    val hitAndRunTouch: String = "Chest Letters",
    val wipeOffTouch: String = "Brush Both Hands",
)

data class SignFlashcardChallenge(
    val sequenceTouches: List<String>,
    val correctCall: String, // "NO PLAY (DECOY)" | "STEAL" | "BUNT" | "TAKE" | "HIT & RUN" | "WIPED OFF (NO PLAY)"
    val options: List<String>,
    val explanation: String,
)

data class PitcherMoundTempoRow(
    val pitcherId: String,
    val pitcherLabel: String,
    val timedIntervalsBasesEmpty: Int,
    val avgSecBasesEmptyText: String,
    val timedIntervalsRunnersOn: Int,
    val avgSecRunnersOnText: String,
    val tempoCoachingNote: String,
)

/**
 * Wave 8 (`v28.3.0`):
 * 1. Interactive 50-Scenario Baseball & Fastpitch Rules Quiz Academy (`OBR / LL / NFHS / USA Softball`)
 * 2. Stolen-Base Battery Attribution (`Pitcher Delivery vs. Catcher Pop Time`)
 * 3. "Drag Your Position" Cutoff & Bunt-Defense Chalkboard Quiz
 * 4. 3B Coach Sign-System Builder & Athlete Flashcard Trainer
 * 5. Pitcher Mound Tempo & Rhythm Monitor (`Avg Seconds Between Pitches`)
 */
object RulesAndCutoffAcademyEngine {

    val FIFTY_RULES_SCENARIOS: List<RulesQuizScenario> = listOf(
        RulesQuizScenario(1, "BOTH", "Infield Fly", "R1 & R2, 1 out. Batter pops a high fair fly near SS; umpire calls 'Infield Fly!' The ball drops untouched in fair territory. What is the ruling?", listOf("Live ball; batter is OUT, runners advance at their own risk without tagging up", "Dead ball; runners must stay", "Batter is safe on error"), 0, "OBR Def. Infield Fly / LL 2.00 / NFHS 2-19", "On an uncaught Infield Fly that stays fair, the batter is out immediately, the ball remains LIVE, and runners need not tag up to advance at their own risk."),
        RulesQuizScenario(2, "BOTH", "Infield Fly Bunt", "R1 & R2, 0 outs. Batter pops up an attempted bunt right over the pitcher's mound. Is this an Infield Fly?", listOf("No — a bunt attempt can NEVER be an Infield Fly", "Yes, if easily catchable", "Only in MLB"), 0, "OBR Def. Infield Fly / USA Softball 1-Infield Fly", "Both baseball and fastpitch explicitly exclude bunts and line drives from the Infield Fly rule."),
        RulesQuizScenario(3, "BOTH", "Infield Fly Foul", "R1, R2 & R3, 1 out. Umpire calls 'Infield Fly, if fair!' near 3B line. Ball lands untouched in fair territory, then spins foul before 3B. Ruling?", listOf("Foul ball — NOT an Infield Fly", "Batter is out anyway", "Dead-ball single"), 0, "OBR Def. Infield Fly / LL 2.00", "Like any batted ball before passing 1B/3B, fair/foul is judged where it settles or is first touched; foul nullifies the Infield Fly."),
        RulesQuizScenario(4, "BOTH", "Batting Out of Order", "Slot #5 bats in Slot #3's turn and singles. Defense appeals BEFORE a pitch is thrown to the next batter. Who is out and who bats next?", listOf("Proper batter (#3) is OUT; #4 bats next", "Improper batter (#5) is out; #3 bats", "#5 stays on 1B; #6 bats"), 0, "OBR 6.03(b) / LL 6.07 / NFHS 7-1-2", "Timely appeal before the next pitch puts the PROPER batter (#3) out, nullifies #5's single, and #4 (following #3) bats next."),
        RulesQuizScenario(5, "BOTH", "BOOO Legalized", "Slot #5 bats in Slot #3's turn and singles. One pitch is thrown to the next hitter BEFORE the defense notices. Who is the proper batter now?", listOf("Slot #6 — #5's turn was legalized by the pitch!", "Slot #3 is still out", "Slot #4"), 0, "OBR 6.03(b)(3) / USA Softball 7-2", "Once a pitch or play occurs, the improper batter (#5) is legalized, and the batting order picks up with #6!"),
        RulesQuizScenario(6, "BASEBALL", "Dropped 3rd Strike", "1 out, R1 on first base. Batter swings and misses Strike 3 in the dirt and the catcher misses it. May the batter run to 1B?", listOf("No — batter is automatically OUT (1B occupied with <2 outs)", "Yes, force play at 2B", "Dead ball"), 0, "OBR 5.05(a)(2) / LL 6.05(b)", "With first base occupied and fewer than 2 outs, the batter is out immediately to prevent a deliberate double-play drop."),
        RulesQuizScenario(7, "BASEBALL", "D3K With 2 Outs", "Bases loaded, 2 outs, 3-2 count. Batter swings at Strike 3 in the dirt; catcher boots it. How can defense record the 3rd out?", listOf("Step on Home Plate (force!) OR tag/throw to 1B", "Must throw to 1B only", "Batter was already out"), 0, "OBR 5.09(b)(6) / LL 6.09(b)", "With 2 outs, batter becomes a runner even with 1B occupied, creating a force at every base including Home Plate!"),
        RulesQuizScenario(8, "BOTH", "Obstruction vs Interference", "R1 rounding 2B collides with SS who does NOT have the ball and is not fielding a batted ball. What is called?", listOf("Defensive Obstruction", "Offensive Interference — R1 is out", "Play on, incidental contact"), 0, "OBR 6.01(h) / NFHS 2-22 / USA Softball 8-5-B", "A fielder without possession of the ball (and not in the act of fielding a batted ball) impeding a runner commits Defensive Obstruction."),
        RulesQuizScenario(9, "BOTH", "Batted Ball Hits Runner", "Fair grounder strikes R1 standing in fair territory BEFORE passing an infielder (other than pitcher), with no other infielder having a play.", listOf("Dead ball immediately; R1 is OUT, batter awarded 1B", "Live ball, play on", "Batter is out"), 0, "OBR 5.09(b)(7) / LL 7.08(f) / USA Softball 8-7-K", "A runner hit in fair territory by an untouched fair batted ball before passing an infielder causes an immediate dead ball; runner out, batter gets 1B."),
        RulesQuizScenario(10, "BOTH", "Overthrow Into Dugout", "Batter hits grounder to SS, whose wild throw to 1B goes into the dead-ball dugout. SS threw AFTER releasing cleanly as first play by an infielder. Award?", listOf("2 bases from position of runners at TIME OF PITCH (Batter gets 2B)", "1 base from time of throw", "2 bases from time of throw"), 0, "OBR 5.06(b)(4)(G) / LL 7.05(g)", "First play by an infielder thrown out of play awards two bases from the runners' positions at the TIME OF THE PITCH."),
        RulesQuizScenario(11, "BOTH", "Outfielder Overthrow", "Right fielder's throw to 3B sails out of play into the stands. How are bases awarded?", listOf("2 bases from runner positions at TIME OF THROW", "2 bases from time of pitch", "1 base only"), 0, "OBR 5.06(b)(4)(G) / NFHS 8-3-3c", "Any throw by an outfielder (or second play by an infielder) going out of play awards 2 bases from the TIME OF THE THROW release."),
        RulesQuizScenario(12, "FASTPITCH", "DP/FLEX Full 10", "In a Fastpitch DP/FLEX lineup, Slot #4 is DP and Slot #10 is FLEX (Pitcher). Coach puts DP into LF to play defense while FLEX keeps pitching. How many are batting?", listOf("Still 9 batting (10 playing defense — legal, nobody left the game!)", "10 batting", "Illegal substitution"), 0, "NFHS 3-3-6 / USA Softball 4-3 / NCAA 8.2", "The DP may play defense for any player OTHER than the FLEX without removing anyone — 10 play defense while the same 9 bat!"),
        RulesQuizScenario(13, "FASTPITCH", "FLEX Bats for DP", "Fastpitch coach sends the FLEX (#10) to bat in the DP's (#4) spot. What happens to the lineup?", listOf("Lineup compresses from 10 to 9 players; DP has left the game (may re-enter once)", "Illegal sub — FLEX is out", "Both bat"), 0, "NFHS 3-3-6d / USA Softball 4-3-D", "FLEX may bat/run ONLY in the DP's slot, which temporarily reduces the active lineup to 9 players and charges DP with leaving."),
        RulesQuizScenario(14, "FASTPITCH", "Look-Back Circle Rule", "Batter walks and rounds 1B toward 2B while the pitcher holds the ball inside the 8-ft circle. What may the batter-runner do?", listOf("May stop ONCE, then must immediately commit toward 2B or return to 1B", "May dance back and forth indefinitely", "Must stop on 1B immediately without rounding"), 0, "NFHS 8-7-1 / USA Softball 8-7-T", "Under the Look-Back Rule, once the pitcher controls the ball in the circle, a runner off base may stop once and must immediately advance or return."),
        RulesQuizScenario(15, "FASTPITCH", "ITB Ghost Runner ERA", "8th inning International Tiebreaker places last batter on 2B. Two groundouts move and score that runner (0 errors). Earned or unearned run?", listOf("UNEARNED run — ITB placed runner never counts as an earned run against ERA", "Earned run", "Half earned"), 0, "USA Softball / NFHS / OBR Extra-Inning Runner Rule", "The automatic tiebreaker runner placed at 2B to start an extra inning is always scored as an UNEARNED run."),
        RulesQuizScenario(16, "BASEBALL", "LL Pitch-to-Catcher 41+", "Little League 12U starter throws pitch #41 to finish a batter at 38 threshold? Wait — starter came out after 39 pitches (no threshold lock) vs 41 pitches without starting batter <=40.", listOf("If a pitcher delivers 41+ pitches (not threshold-locked <=40), ineligible to play Catcher that day", "Limit is 50 pitches", "No catcher limit"), 0, "Little League Reg VI(a) & VI(c) Exception", "Throwing 41 or more pitches locks a Little League player out of playing Catcher for the remainder of the day (unless threshold-locked at 40 or fewer)."),
        RulesQuizScenario(17, "BASEBALL", "LL Catcher-to-Pitcher 4 Inn", "A Little League catcher catches 3.1 innings (into the 4th inning), then coach moves him to the mound. Legal?", listOf("ILLEGAL — any player who catches in 4 or more innings may NOT pitch that calendar day", "Legal up to 50 pitches", "Legal if 0 throws to 2B"), 0, "Little League Reg VI(a)", "Receiving even 1 pitch in a 4th inning counts as catching 4 innings, making the player ineligible to pitch that day."),
        RulesQuizScenario(18, "BASEBALL", "LL Finish-Batter Lock", "11U pitcher starts a batter at 33 pitches and throws 5 pitches to retire him (38 total). How many mandatory rest days under Reg VI(c)?", listOf("1 calendar day rest (threshold locked at 35-pitch tier!)", "2 calendar days rest", "0 rest days"), 0, "Little League Reg VI(c) Threshold Exception", "Because the pitcher reached the 35-pitch threshold mid-batter and was removed before the next batter, official rest locks at 35 (1 day)."),
        RulesQuizScenario(19, "BASEBALL", "LL Mandatory Play", "Under Little League Reg IV(i) regular season continuous batting, what is every rostered player's minimum participation?", listOf("6 defensive outs AND 1 at-bat", "3 defensive outs only", "2 innings on bench max"), 0, "Little League Reg IV(i)", "Every present rostered player must record at least 6 defensive outs and bat at least once."),
        RulesQuizScenario(20, "BOTH", "Foul Tip vs Foul Ball", "Batter swings and tips pitch sharply and directly into catcher's mitt, where it is caught cleanly on Strike 2. R1 was stealing 2B!", listOf("Foul Tip = LIVE BALL! Strike 3 (batter out) AND R1's steal of 2B stands!", "Dead ball, R1 returns to 1B", "Foul ball, stay 2 strikes"), 0, "OBR Def. Foul Tip / NFHS 2-16-2", "A caught foul tip is always a strike and a LIVE ball — runners may steal without tagging up!"),
        RulesQuizScenario(21, "BOTH", "Uncaught Foul Tip", "Pitch nicked by bat hits catcher's chest protector first, then pops up and catcher grabs it before hitting dirt.", listOf("Dead-ball FOUL (not a legal catch — hit protector before hand/glove)", "Caught foul tip strike", "Flyout"), 0, "OBR Def. Foul Tip / USA Softball 1-Foul Tip", "To be a legal foul tip or catch, the ball must strike the catcher's hand or mitt first before rebounding off body/equipment."),
        RulesQuizScenario(22, "BOTH", "Tagging Up First Touch", "Deep fly to RF; RF bobbles the ball at the warning track and secures it 2 seconds later. When may R3 legally leave 3B to tag and score?", listOf("The instant RF FIRST touches the ball!", "Only after RF secures full control", "After umpire signals out"), 0, "OBR 5.09(c)(1) / LL 7.10(a) / NFHS 8-4-1", "Runners may leave their base the moment a fielder FIRST touches a fly ball — fielders can't juggle a ball toward the infield to trap runners!"),
        RulesQuizScenario(23, "BOTH", "Missed Base Appeal", "Batter hits triple, cutting inside 1B without touching it. How must defense appeal in OBR / Little League?", listOf("Live-ball appeal: tag runner or 1B with ball before next pitch/play", "Just shout to umpire with dead ball", "Automatic out without appeal"), 0, "OBR 5.09(c) / LL 7.10", "In OBR and Little League, missed-base appeals require a live ball and touching the runner or missed bag (NFHS also permits verbal dead-ball appeal)."),
        RulesQuizScenario(24, "BOTH", "Fourth Out Appeal", "R2 & R3, 2 outs. Batter singles: R3 scores, R2 is thrown out at 3B for Out #3 — AFTER R3 crossed home. Defense knows R3 left 3B early if fly? Suppose R3 missed Home or R3 missed 3B! Can defense appeal R3 for an advantageous '4th out'?", listOf("Yes — appealing R3 as the advantageous 3rd out nullifies the run!", "No, 3 outs ends everything", "Only on Mondays"), 0, "OBR 5.09(c) Fourth-Out Rule", "The defense may make an advantageous 4th-out appeal before leaving the infield to supersede the original 3rd out and erase a run."),
        RulesQuizScenario(25, "BOTH", "Time Play Run Scoring", "R1 & R3, 2 outs. Batter hits grounder; R3 crosses Home 0.5s BEFORE R1 is forced out at 2B for the 3rd out. Does R3's run count?", listOf("NO — no run can score when the 3rd out is a FORCE out!", "Yes, crossed before tag", "Umpire discretion"), 0, "OBR 5.08(a) Exception / LL 4.09", "No run scores when the 3rd out is made on the batter-runner before touching 1B or on ANY runner forced out."),
        RulesQuizScenario(26, "BOTH", "Non-Force Time Play", "R2 & R3, 2 outs. Batter singles to CF; R3 crosses Home 0.5s BEFORE R2 is tagged out trying to stretch to Home/3B (not a force!). Does R3's run count?", listOf("YES — non-force 3rd out is a Time Play, so R3's run counts!", "No, 3rd out erases all runs", "Replay the pitch"), 0, "OBR 5.08(a) / USA Softball 5-5", "Because R2 was NOT forced (only R1/Batter was), it is a Time Play: runs crossing home BEFORE the tag count!"),
        RulesQuizScenario(27, "BOTH", "Two Runners Same Base", "R2 holds on 2B while R1 runs all the way to 2B. Both stand touching 2B while SS tags BOTH runners with the ball. Who is out?", listOf("Trail runner (R1) is OUT; lead runner (R2) is entitled to 2B (unless forced)", "Lead runner R2 is out", "Both runners are out"), 0, "OBR 5.06(a)(2) / LL 7.03", "Two runners may not occupy a base; the lead runner owns the base unless forced to advance, so the trail runner is out when tagged."),
        RulesQuizScenario(28, "BOTH", "Passing Preceding Runner", "Batter hits deep drive off the wall; R1 pauses thinking it was caught, and Batter sprints past R1 between 1B and 2B. Ruling?", listOf("Batter (passing runner) is immediately OUT; ball stays LIVE for R1!", "Dead ball, both out", "R1 is out"), 0, "OBR 5.09(b)(9) / USA Softball 8-7-D", "The trailing runner who physically passes an unobstructed preceding runner is immediately out, while the ball remains live."),
        RulesQuizScenario(29, "BOTH", "Running Lane Interference", "Batter bunts up 1B line and runs completely in fair grass inside the 45-ft running lane, causing catcher's throw to 1B to hit his back.", listOf("Dead ball; Batter-Runner is OUT for Running Lane Interference, runners return", "Live ball, play on", "Obstruction on 1B"), 0, "OBR 5.09(a)(11) / NFHS 8-4-1g", "Running outside the 3-foot lane in the last half to 1B and interfering with the fielder taking the throw at 1B puts the batter-runner out."),
        RulesQuizScenario(30, "BOTH", "Batter Interference With Catcher", "R1 stealing 2B; batter swings and misses Strike 2, and his follow-through carries across the plate striking the catcher's throwing arm.", listOf("Batter Interference; with <2 strikes/3rd strike check: R1 returned (or out if Strike 3!)", "Catcher interference, award 1B", "Live ball"), 0, "OBR 6.01(a)(1) & 5.09(b)(8) / LL 6.06(c)", "Follow-through contact that hinders the catcher's throw puts the batter out (or runner out if batter already struck out on Strike 3) and returns runners."),
        RulesQuizScenario(31, "BOTH", "Catcher's Interference", "Batter swings and his bat ticks the catcher's mitt reaching over the zone, yet he still lines a clean RBI single to CF! What happens?", listOf("Offensive manager may take the PLAY (RBI 1B) instead of the CI penalty!", "Dead ball immediately, force CI", "Foul ball"), 0, "OBR 5.05(b)(3) / NFHS 8-1-1e", "Catcher's interference is delayed dead ball; if the batter and all runners advance at least one base safely, the play stands (or offense may elect the result)."),
        RulesQuizScenario(32, "BOTH", "Checked Swing HBP", "Pitch inside hits batter's hand while the batter swings through the pitch (umpire rules he DID swing, count was 1-1).", listOf("Dead ball immediately; Strike 2 on batter (no runners advance)!", "Award 1B on HBP", "Live ball foul"), 0, "OBR 5.05(b)(2) / USA Softball 8-1-F", "Whenever a pitch hits the batter, the ball is dead immediately; if the batter swung (or pitch was in strike zone), it is a dead-ball strike!"),
        RulesQuizScenario(33, "BOTH", "Hands Are Part of What?", "Pitch hits batter's fingers wrapped around the bat handle while the batter pulls back (NO swing, out of strike zone).", listOf("Hit By Pitch (hands are part of the BODY, never part of the bat!)", "Foul ball — hands are part of the bat", "Live ball"), 0, "OBR Def. Person / LL 2.00 / USA Softball", "One of baseball's biggest myths: the hands are ALWAYS part of the batter's person, NEVER part of the bat!"),
        RulesQuizScenario(34, "BOTH", "Home Run Over Fence Missed Bag", "Batter hits clean ball over the CF fence, celebrates, and steps over Home Plate without touching it before entering the dugout, then defense appeals.", listOf("On proper appeal before next pitch, batter is OUT (credited with 3B)", "Automatic HR no matter what", "Warning only"), 0, "OBR 5.09(c)(2) / NFHS 8-2-2", "Even on an out-of-the-park home run, every base must be touched in legal order; once in dead-ball dugout territory after passing home, runner cannot return."),
        RulesQuizScenario(35, "BOTH", "Spectator Reach Over Fence", "Fly ball down RF line: a fan reaches OVER the railing into the playing field and knocks the ball away from RF's glove.", listOf("Spectator Interference: dead ball, umpire imposes outs/bases that would have occurred", "Automatic home run", "Always a ground-rule double"), 0, "OBR 6.01(e) / LL 3.16", "Spectator interference occurs ONLY when a fan reaches into the field plane; if RF reaches into the stands, there is no interference."),
        RulesQuizScenario(36, "BOTH", "Lodged Ball in Fence Padding", "Line drive wedges firmly under the outfield chain-link fence or wall padding.", listOf("Fielder raises hands -> Dead ball, 2-base award from time of pitch (Ground-Rule Double)", "Dig it out first while runners sprint", "Automatic triple"), 0, "OBR 5.06(b)(4)(F)", "Raise both hands immediately before pulling the ball out so the umpire verifies it is lodged and awards two bases."),
        RulesQuizScenario(37, "BASEBALL", "Balk With Runner", "OBR / High School: R1 on 1B. Right-handed pitcher comes set on the rubber, then fakes a throw to 1B without stepping off.", listOf("Balk! R1 awarded 2B (faking to occupied 1B from the rubber is illegal)", "Legal pickoff fake", "Ball on batter only"), 0, "OBR 6.02(a)(2) / NFHS 6-2-4", "From the rubber, a pitcher must complete a throw when stepping toward 1B (cannot fake to 1B without disengaging the pivot foot back first)."),
        RulesQuizScenario(38, "BASEBALL", "Dropped Ball on Rubber", "R2 on 2B. Pitcher standing on the rubber accidentally drops the ball out of his glove onto the mound dirt (doesn't cross foul line).", listOf("Balk in OBR/NFHS (in Little League Majors/Minors with no balks: no play / ball check)", "Play on free steal", "Strike on batter"), 0, "OBR 6.02(a)(11) / NFHS 6-1-4", "With runners on base in balk rulebooks, accidentally dropping the ball while in contact with the pitcher's plate is a balk."),
        RulesQuizScenario(39, "FASTPITCH", "Fastpitch Illegal Pitch Award", "Under current NFHS / USA Softball / NCAA fastpitch rules, pitcher commits an illegal pitch (e.g., crow-hop / replant outside 24-in lane). Award?", listOf("Delayed dead ball: Ball on batter ONLY (runners do NOT auto-advance unless Ball 4 forces!)", "Immediate dead ball + all runners advance 1 base", "Pitcher ejected"), 0, "NFHS 6-1 / USA Softball 6-11 / NCAA 10.8 (Modern Rule)", "Modern NFHS, USA Softball, and NCAA fastpitch unified the illegal pitch penalty to a delayed-dead-ball BALL on the batter (no free runner advance unless forced by Ball 4)."),
        RulesQuizScenario(40, "FASTPITCH", "Fastpitch Courtesy Runner", "Under NFHS / USA Softball fastpitch, who is eligible to be a Courtesy Runner (CR) for the Pitcher or Catcher?", listOf("A rostered player who has NOT yet participated in the game (and cannot CR for both P & C in same half-inning)", "The last batted out", "Any active starter"), 0, "NFHS 8-9 / USA Softball 8-10", "Fastpitch CRs must come from bench players who have not yet been in the game, and one CR cannot run for both P and C in the same inning."),
        RulesQuizScenario(41, "BOTH", "Coach Physical Assistance", "R2 rounds 3B too wide, stumbles, and the 3B Coach grabs his jersey to pull him back onto 3B while the ball is live!", listOf("Runner R2 is immediately OUT for physical coach assistance (ball stays live!)", "Dead ball warning", "Play on"), 0, "OBR 6.01(a)(8) / LL 7.09(h) / USA Softball 8-7-F", "Physically assisting a runner in returning to or leaving a base while the ball is in play renders that runner immediately out (high-fives after a HR are fine)."),
        RulesQuizScenario(42, "BOTH", "Thrown Glove Touches Ball", "Line drive is just out of 3B's reach, so 3B tosses his glove in the air and hits the fair batted ball!", listOf("Delayed dead ball — 3-BASE AWARD to batter and runners (4 bases if it prevented a HR over fence!)", "1-base error", "Out if caught after"), 0, "OBR 5.06(b)(4)(C) / LL 7.05(c) / NFHS 8-3-3", "Touching a fair batted ball with a detached glove or cap carries an automatic 3-base award (or 4 bases if it would have cleared the fence)."),
        RulesQuizScenario(43, "BOTH", "Detach Equipment Thrown Ball", "Catcher uses his detached mask on the ground to scoop/trap a live thrown ball rolling near home plate.", listOf("2-BASE AWARD on a thrown ball touched by detached mask/cap!", "3-base award", "Legal scoop"), 0, "OBR 5.06(b)(4)(E) / NFHS 8-3-3c", "Detached equipment touching a BATTED ball = 3 bases; touching a THROWN ball = 2 bases; touching a PITCHED ball = 1 base!"),
        RulesQuizScenario(44, "BOTH", "Batting Out of Box", "Batter steps forward and contacts a pitch while one foot is completely on the ground OUTSIDE the batter's box lines (or touching Home Plate).", listOf("Dead ball immediately; Batter is OUT!", "Foul ball strike", "Live ball"), 0, "OBR 6.03(a)(1) / LL 6.06(a) / USA Softball 7-6-A", "Contacting the pitch (fair or foul) with an entire foot on the ground outside the box or any part of the foot touching Home Plate puts the batter out."),
        RulesQuizScenario(45, "BOTH", "Double Hit Bat in Box", "Batter swings weakly inside the batter's box and his moving bat accidentally strikes the ball a second time in fair territory (no intent).", listOf("Dead ball FOUL (as long as batter is still in the batter's box with zero intent)", "Batter is out immediately", "Live fair ball"), 0, "OBR 5.09(a)(8) Comment / NFHS 7-3-3", "Unintentional double contact while the batter is still inside the batter's box is simply a dead-ball foul; outside the box it puts the batter out."),
        RulesQuizScenario(46, "BOTH", "Fair or Foul Over Bag", "Hard grounder bounces inside 3B, hits the outfield edge of the 3B bag, and kicks sharply into foul territory past 3B.", listOf("FAIR BALL — touching 1B or 3B bag makes it permanently fair!", "Foul ball", "Dead ball"), 0, "OBR Def. Fair Ball / USA Softball 1-Fair Ball", "First, second, and third base bags sit entirely in fair territory — any batted ball touching 1B or 3B is a fair ball regardless of where it rolls afterward."),
        RulesQuizScenario(47, "BOTH", "Infielder Touch Over Foul Ground", "Pop-up drifts near 1B dugout; 1B stands with BOTH feet in fair territory, reaches his glove 6 inches over the foul line, and drops it.", listOf("FOUL BALL — judged solely by the position of the BALL when touched, not the fielder's feet!", "Fair ball because feet were fair", "Infield fly"), 0, "OBR Def. Foul Ball Comment", "Fair or foul is ALWAYS determined by the position of the ball relative to the foul line at first touch — never the fielder's feet!"),
        RulesQuizScenario(48, "BOTH", "Slide & Force-Play Slide Rule", "Under NFHS / Little League / USA Softball force-play slide rules, R1 slides into 2B on a 6-4-3 attempt and pops up or slides wide outside reach of the bag into 2B's legs.", listOf("Interference! Both R1 AND the Batter-Runner are declared OUT (automatic double play)!", "Only R1 is out", "Legal hard takeout slide"), 0, "NFHS 8-4-2b / LL 7.09(j) / USA Softball 8-7-Q", "Youth, high school, and OBR 6.01(j) require a bona fide slide directly to the bag on force plays; illegal contact awards the double play."),
        RulesQuizScenario(49, "BOTH", "Substituted Starter Re-Entry", "Under NFHS / Little League / USA Softball re-entry rules, Starter #7 (batting 3rd) was replaced in the 4th inning. Where may #7 re-enter in the 6th?", listOf("ONLY in his original #3 spot in the batting order!", "Anywhere in the order", "Only as pitcher"), 0, "NFHS 3-1-3 / LL 3.03 / USA Softball 4-5", "Starters (and subs where allowed) are married to their exact slot in the batting order upon re-entry."),
        RulesQuizScenario(50, "BOTH", "Formal Rule Protest Timing", "Manager believes the umpire misapplied an official rule (not a judgment call). When MUST the formal protest be lodged to be valid?", listOf("BEFORE the next pitch, play, or attempted play (or before umpires leave field on game-ending play)!", "Within 24 hours by email", "At the end of the inning"), 0, "OBR 7.04 / LL 4.19 / USA Softball 4-11", "A rulebook protest must be declared before the very next pitch or play so the exact game state (inning, outs, count, runners, pitch count) is recorded."),
    )

    // =========================================================================
    // WAVE 8.2: STOLEN-BASE BATTERY ATTRIBUTION (PITCHER DELIVERY VS CATCHER POP)
    // =========================================================================

    fun evaluateStolenBaseBatteryAttribution(
        slideStepSec: Double,
        catcherPopSec: Double,
        basepathFeet: Int = 90, // 90 (HS/MLB), 70 (Intermediate 50/70), 60 (LL / Fastpitch)
    ): StolenBaseBatteryAttribution {
        val cleanSlide = slideStepSec.coerceIn(0.85, 2.50)
        val cleanPop = catcherPopSec.coerceIn(1.35, 3.40)
        val total = cleanSlide + cleanPop
        val runnerBenchmark = when {
            basepathFeet <= 60 -> 3.05 // Fastpitch / 60-ft steal lead/jump window
            basepathFeet <= 75 -> 3.25
            else -> 3.40 // Classic 90-ft 1.35s delivery + 2.00s pop = 3.35s benchmark
        }
        val idealSlide = if (basepathFeet <= 60) 1.15 else 1.32
        val idealPop = if (basepathFeet <= 60) 1.85 else 2.00

        val slideOver = (cleanSlide - idealSlide).coerceAtLeast(0.0)
        val popOver = (cleanPop - idealPop).coerceAtLeast(0.0)
        val pPct = ((cleanSlide / total) * 100.0).roundToInt().coerceIn(20, 80)
        val cPct = 100 - pPct

        val headline = when {
            total <= runnerBenchmark ->
                String.format(Locale.US, "CS RANGE (%.2fs Total vs %.2fs Benchmark) — Elite Battery Sync!", total, runnerBenchmark)
            slideOver > popOver + 0.08 ->
                String.format(Locale.US, "STOLEN ON THE MOUND (%.2fs Delivery vs %.2fs Pop)", cleanSlide, cleanPop)
            popOver > slideOver + 0.08 ->
                String.format(Locale.US, "THROW/EXCHANGE WINDOW (%.2fs Pop vs %.2fs Delivery)", cleanPop, cleanSlide)
            else ->
                String.format(Locale.US, "SHARED MARGIN (%.2fs Delivery + %.2fs Pop = %.2fs)", cleanSlide, cleanPop, total)
        }

        val cue = when {
            slideOver > popOver + 0.08 ->
                "Catcher's ${String.format(Locale.US, "%.2fs", cleanPop)} pop gave a real chance — vary hold times, mix a look/step-off, and trim leg lift toward ${String.format(Locale.US, "%.2fs", idealSlide)}."
            popOver > slideOver + 0.08 ->
                "Pitcher gave a quick ${String.format(Locale.US, "%.2fs", cleanSlide)} look — focus catcher open-day footwork on gaining ground under the hips during the glove-to-ear transfer."
            else ->
                "Balanced battery timing ($pPct% mound / $cPct% throw). Shaving 0.08s off both slide-step and exchange flips close bangs at 2B into outs."
        }

        return StolenBaseBatteryAttribution(
            basepathFeet = basepathFeet,
            slideStepSec = cleanSlide,
            catcherPopSec = cleanPop,
            totalBatteryTimeSec = total,
            benchmarkRunnerSec = runnerBenchmark,
            pitcherSharePct = pPct,
            catcherSharePct = cPct,
            primaryAttributionHeadline = headline,
            coachingCue = cue,
        )
    }

    // =========================================================================
    // WAVE 8.3: "DRAG YOUR POSITION" CUTOFF & BUNT-DEFENSE CHALKBOARD QUIZ
    // =========================================================================

    val CUTOFF_QUIZ_SCENARIOS: List<CutoffQuizScenario> = listOf(
        CutoffQuizScenario(
            id = "rcf_double_r1",
            title = "Gap Double to RCF (Runner on 1B, <2 Outs)",
            situationText = "Ball splits RCF toward wall with fast R1 trying to score! Where does every defender sprint?",
            idealCoordsByPos = mapOf(
                "CF" to (0.64f to 0.16f),
                "RF" to (0.72f to 0.18f),
                "2B" to (0.61f to 0.36f), // Lead Relay!
                "SS" to (0.55f to 0.44f), // Trailer double-cut!
                "1B" to (0.54f to 0.67f), // Trail cutoff to Home after watching BR touch 1B!
                "3B" to (0.29f to 0.57f), // Cover 3B bag
                "LF" to (0.21f to 0.55f), // Back up 3B!
                "P" to (0.46f to 0.90f),  // Back up Home Plate!
                "C" to (0.50f to 0.84f),  // Guard Home & call 'Cut 4!'
            ),
            dutyByPos = mapOf(
                "2B" to "Lead Relay out into RCF grass — arms up, lined up straight with Home Plate!",
                "SS" to "Trailer 25 ft behind 2B (double-cut insurance) or cover 2B if no double-cut used.",
                "1B" to "Watch batter-runner touch 1B, then hustle inside diamond as cutoff to Home Plate!",
                "P" to "Sprint behind Home Plate (between 3B & Home until throw commits, then deep behind C)!",
                "LF" to "Sprint in along foul territory to back up 3B on any relay throw!",
                "3B" to "Straddle 3B bag ready for a 'Cut 3!' redirect.",
                "C" to "Protect Home Plate and loudly direct the cutoff ('Cut 3!' / 'Let it through!').",
                "CF" to "Field or back up RF cleanly at the RCF wall.",
                "RF" to "Hit the 2B relay chest-high on a line — never rainbow a 280-ft throw!",
            ),
        ),
        CutoffQuizScenario(
            id = "lf_single_r2",
            title = "Sharp Single to LF (Runner on 2B, 1 Out)",
            situationText = "Hard ground single through 5-6 hole into LF with R2 rounding 3B for Home!",
            idealCoordsByPos = mapOf(
                "LF" to (0.25f to 0.30f),
                "CF" to (0.29f to 0.23f), // Back up LF!
                "3B" to (0.37f to 0.68f), // Cutoff to Home!
                "SS" to (0.30f to 0.56f), // Cover 3B bag!
                "2B" to (0.50f to 0.43f), // Cover 2B bag!
                "1B" to (0.71f to 0.57f), // Cover 1B bag
                "RF" to (0.68f to 0.42f), // Back up 2B!
                "P" to (0.52f to 0.92f),  // Deep behind Home Plate!
                "C" to (0.50f to 0.84f),  // Home Plate
            ),
            dutyByPos = mapOf(
                "3B" to "Become the Home-Plate Cutoff ~45 ft up the 3B-to-LF line!",
                "SS" to "Rotate over to cover 3B bag behind the rounding runner!",
                "2B" to "Cover 2B bag in case Catcher yells 'Cut 2!' to nab the batter-runner advancing.",
                "P" to "Sprint 30 ft behind Home Plate in line with LF's throw!",
                "CF" to "Angle hard behind LF to prevent a multi-base bobble.",
                "RF" to "Sprint toward 2B/1B side to back up any 'Cut 2!' redirect throw.",
                "1B" to "Check batter-runner touching 1B and protect back-pick.",
                "LF" to "Charge ball on glove side and hit 3B head-high so ball skips once to Home.",
                "C" to "Stay clear of lane until ball arrives; yell 'Let it go!' or 'Cut 2!' early.",
            ),
        ),
        CutoffQuizScenario(
            id = "sac_bunt_r1_r2",
            title = "Sacrifice Bunt Wheel / Crash (R1 & R2, 0 Outs)",
            situationText = "Offense squares to bunt with runners on 1B & 2B! Who crashes and who covers?",
            idealCoordsByPos = mapOf(
                "3B" to (0.39f to 0.72f), // Crash hard!
                "1B" to (0.61f to 0.71f), // Crash hard!
                "P" to (0.48f to 0.70f),  // Charge front of mound
                "2B" to (0.71f to 0.57f), // Cover 1B!
                "SS" to (0.30f to 0.57f), // Wheel/Rotate to 3B (or hold R2 then 3B)!
                "CF" to (0.50f to 0.36f), // Cover/Back up 2B!
                "LF" to (0.18f to 0.56f), // Back up 3B!
                "RF" to (0.83f to 0.56f), // Back up 1B!
                "C" to (0.50f to 0.82f),  // Call which base!
            ),
            dutyByPos = mapOf(
                "3B" to "Crash on bunt down 3B side; only peel back to 3B if P fields it cleanly and calls you off!",
                "1B" to "Crash hard down 1B line to take away push bunt.",
                "2B" to "Cheat inside and sprint to cover 1B bag!",
                "SS" to "Hold R2 until pitch reaches plate, then break to cover 3B when 3B fields the bunt!",
                "P" to "Field middle/3B bunts and listen to Catcher ('Three!' vs 'One!').",
                "C" to "Field anything within 8 ft of plate — whole field is in front of you, call the base loudly!",
                "LF" to "Sprint down foul territory to back up any force throw to 3B!",
                "RF" to "Sprint down RF foul territory to back up 2B taking the throw at 1B!",
                "CF" to "Charge straight in to cover/back up the vacated 2B bag!",
            ),
        ),
    )

    fun gradeCutoffDragPosition(
        scenarioId: String,
        positionCode: String,
        userNormX: Float,
        userNormY: Float,
    ): CutoffDragGrade {
        val sc = CUTOFF_QUIZ_SCENARIOS.firstOrNull { it.id == scenarioId } ?: CUTOFF_QUIZ_SCENARIOS.first()
        val pos = positionCode.trim().uppercase()
        val ideal = sc.idealCoordsByPos[pos] ?: (0.50f to 0.50f)
        val dist = hypot(userNormX - ideal.first, userNormY - ideal.second)
        val score = (100f - dist * 230f).roundToInt().coerceIn(0, 100)
        val badge = when {
            score >= 88 -> "GOLD GLOVE SPOT ($score/100)"
            score >= 70 -> "SOLID ANGLE ($score/100)"
            else -> "OUT OF LINE ($score/100) — Check Ideal Marker"
        }
        return CutoffDragGrade(
            positionCode = pos,
            scoreOutOf100 = score,
            gradeBadge = badge,
            distanceNorm = dist,
            idealCoord = ideal,
            dutyExplanation = sc.dutyByPos[pos] ?: "Line up between ball and target base.",
        )
    }

    // =========================================================================
    // WAVE 8.4: 3B COACH SIGN-SYSTEM BUILDER & ATHLETE FLASHCARD TRAINER
    // =========================================================================

    fun generateSignFlashcardChallenge(
        system: ThirdBaseSignSystem,
        seed: Int,
    ): SignFlashcardChallenge {
        val decoys = listOf("Clap Hands", "Left Ear", "Chin", "Thigh", "Jersey Sleeve")
        val mode = ((seed.coerceAtLeast(0)) % 6)
        val d1 = decoys[seed.coerceAtLeast(0) % decoys.size]
        val d2 = decoys[(seed.coerceAtLeast(0) + 2) % decoys.size]

        val (seq, ans, why) = when (mode) {
            0 -> Triple(
                listOf(d1, system.stealTouch, d2, system.buntTouch),
                "NO PLAY (DECOY)",
                "Coach never touched the Indicator (${system.indicatorTouch}) — every touch was a decoy!",
            )
            1 -> Triple(
                listOf(d1, system.indicatorTouch, system.stealTouch, d2),
                "STEAL",
                "Indicator (${system.indicatorTouch}) was followed immediately by ${system.stealTouch} = STEAL!",
            )
            2 -> Triple(
                listOf(system.indicatorTouch, system.buntTouch, d1, d2),
                "BUNT",
                "Indicator (${system.indicatorTouch}) followed immediately by ${system.buntTouch} = BUNT!",
            )
            3 -> Triple(
                listOf(d2, d1, system.indicatorTouch, system.takeTouch),
                "TAKE",
                "Indicator (${system.indicatorTouch}) followed immediately by ${system.takeTouch} = TAKE PITCH!",
            )
            4 -> Triple(
                listOf(d1, system.indicatorTouch, system.hitAndRunTouch, d2),
                "HIT & RUN",
                "Indicator (${system.indicatorTouch}) followed immediately by ${system.hitAndRunTouch} = HIT & RUN!",
            )
            else -> Triple(
                listOf(system.indicatorTouch, system.stealTouch, d1, system.wipeOffTouch),
                "WIPED OFF (NO PLAY)",
                "Steal was given after Indicator, BUT coach finished with Wipe-Off (${system.wipeOffTouch})!",
            )
        }

        return SignFlashcardChallenge(
            sequenceTouches = seq,
            correctCall = ans,
            options = listOf("NO PLAY (DECOY)", "STEAL", "BUNT", "TAKE", "HIT & RUN", "WIPED OFF (NO PLAY)"),
            explanation = why,
        )
    }

    // =========================================================================
    // WAVE 8.5: PITCHER MOUND TEMPO & RHYTHM MONITOR (AVG SECONDS BETWEEN PITCHES)
    // =========================================================================

    fun computePitcherMoundTempoReport(game: GameModel): List<PitcherMoundTempoRow> {
        val st = ScoreEngine.deriveGameState(game)
        class Acc(val label: String) {
            val emptyDeltasSec = mutableListOf<Double>()
            val runnersDeltasSec = mutableListOf<Double>()
        }

        val accByPitcher = linkedMapOf<String, Acc>()
        listOf(st.away, st.home).forEach { side ->
            side.pitcherOrder.forEach { pid ->
                val ps = side.pitcherStats[pid]
                if (ps != null) {
                    accByPitcher[pid] = Acc("[${side.shortName}] #${ps.number} ${ps.name}")
                }
            }
        }

        var prevPitchEpochMs = 0L
        var prevPitcherId = ""
        var prevHalfTag = ""
        val running = mutableListOf<GameEvent>()

        game.events.forEach { ev ->
            val before = ScoreEngine.deriveGameState(game.copy(events = running.toList()))
            val halfTag = "${before.inning}_${before.half}"
            if (halfTag != prevHalfTag) {
                prevHalfTag = halfTag
                prevPitchEpochMs = 0L
                prevPitcherId = ""
            }
            if (ev.type in setOf("PITCH", "PLAY") && ev.epochMs > 0L) {
                val pid = before.currentPitcher?.playerId.orEmpty()
                if (pid.isNotBlank() && pid == prevPitcherId && prevPitchEpochMs > 0L) {
                    val deltaSec = (ev.epochMs - prevPitchEpochMs) / 1000.0
                    // Realistic live pitch-to-pitch cadence window (5s .. 45s)
                    if (deltaSec in 4.0..50.0) {
                        val anyRunners = before.bases.values.any { it != null }
                        val bucket = accByPitcher[pid]
                        if (bucket != null) {
                            if (anyRunners) bucket.runnersDeltasSec.add(deltaSec)
                            else bucket.emptyDeltasSec.add(deltaSec)
                        }
                    }
                }
                prevPitchEpochMs = ev.epochMs
                prevPitcherId = pid
            }
            running.add(ev)
        }

        return accByPitcher.map { (pid, acc) ->
            val emptyAvg = acc.emptyDeltasSec.takeIf { it.isNotEmpty() }?.average()
            val runAvg = acc.runnersDeltasSec.takeIf { it.isNotEmpty() }?.average()
            val note = when {
                emptyAvg == null && runAvg == null -> "No timestamped pitch intervals logged yet (—)."
                emptyAvg != null && runAvg != null && runAvg < emptyAvg - 2.5 ->
                    "Rushing from stretch (${String.format(Locale.US, "%.1fs", runAvg)} w/ runners vs ${String.format(Locale.US, "%.1fs", emptyAvg)} empty) — take a breath on the rubber."
                runAvg != null && runAvg > 24.0 ->
                    "Deliberate stretch pace (${String.format(Locale.US, "%.1fs", runAvg)}) — keep infielders on their toes."
                else -> "Steady mound rhythm across counts."
            }
            PitcherMoundTempoRow(
                pitcherId = pid,
                pitcherLabel = acc.label,
                timedIntervalsBasesEmpty = acc.emptyDeltasSec.size,
                avgSecBasesEmptyText = emptyAvg?.let { String.format(Locale.US, "%.1fs", it) } ?: "—",
                timedIntervalsRunnersOn = acc.runnersDeltasSec.size,
                avgSecRunnersOnText = runAvg?.let { String.format(Locale.US, "%.1fs", it) } ?: "—",
                tempoCoachingNote = note,
            )
        }
    }
}
