// Deterministic Event-Sourced Baseball & Softball Game Engine (Youth, Fastpitch Softball, MiLB & MLB Pro Rules)
import { DEFAULT_PITCH_RULES, POSITIONS, RULE_PRESETS } from './constants.js';

export function localDateISO(dt = new Date()) {
  const y = dt.getFullYear();
  const m = String(dt.getMonth() + 1).padStart(2, '0');
  const d = String(dt.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export function createNewGameObject({
  sport = 'baseball',
  presetId = 'bb-ll-majors',
  rules = null,
  date = localDateISO(),
  location = '',
  awayTeam,
  homeTeam
}) {
  const preset = RULE_PRESETS.find(p => p.id === presetId) || RULE_PRESETS[0];
  const mergedRules = rules ? structuredClone(rules) : structuredClone(preset.rules);

  return {
    id: `game_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 7)}`,
    sport,
    presetId,
    rules: mergedRules,
    date,
    startTime: new Date().toISOString(),
    location,
    status: 'live',
    away: normalizeSideSetup(awayTeam, mergedRules),
    home: normalizeSideSetup(homeTeam, mergedRules),
    events: [],
    redoStack: []
  };
}

function normalizePlayerObj(p, idx) {
  return {
    playerId: p.playerId || p.id || `pl_${idx}_${Math.random().toString(36).slice(2, 6)}`,
    number: p.number ?? String(idx + 1),
    name: p.name || `Player ${idx + 1}`,
    age: Number(p.age) || 11,
    bats: p.bats || 'R',
    throws: p.throws || 'R',
    primaryPos: p.primaryPos || p.startPos || '',
    secondaryPos: p.secondaryPos || '',
    startPos: p.startPos || p.primaryPos || '',
    isFlexOnly: Boolean(p.isFlexOnly),
    isTwoWay: Boolean(p.isTwoWay)
  };
}

function normalizeSideSetup(teamInput, rules) {
  const lineupPlayers = (teamInput.lineup || teamInput.players || []).map(normalizePlayerObj);
  const fullRosterRaw = teamInput.roster?.length ? teamInput.roster.map(normalizePlayerObj) : [...lineupPlayers];

  // Ensure every lineup player is also present in full roster pool
  const rosterMap = new Map(fullRosterRaw.map(p => [p.playerId, p]));
  for (const lp of lineupPlayers) {
    if (!rosterMap.has(lp.playerId)) rosterMap.set(lp.playerId, lp);
  }
  const roster = Array.from(rosterMap.values());

  const defense = { ...(teamInput.defense || {}) };
  const maxFielders = rules?.fourOutfielders ? 10 : 9;
  const posCodes = POSITIONS.slice(0, maxFielders).map(p => p.code);

  const assignedIds = new Set(Object.values(defense).filter(Boolean));
  // First assign from lineup startPos (excluding DH)
  for (const code of posCodes) {
    if (!defense[code]) {
      const match = lineupPlayers.find(p => p.startPos === code && !assignedIds.has(p.playerId));
      if (match) {
        defense[code] = match.playerId;
        assignedIds.add(match.playerId);
      }
    }
  }
  // For Universal DH, assign Pitcher from non-lineup roster pitchers if P is still open
  if (!defense.P && rules?.lineupMode === 'dh') {
    const sp = roster.find(p => p.primaryPos === 'P' && !assignedIds.has(p.playerId));
    if (sp) {
      defense.P = sp.playerId;
      assignedIds.add(sp.playerId);
    }
  }
  // Fallback remaining open defensive spots
  for (const code of posCodes) {
    if (!defense[code]) {
      const fallback = lineupPlayers.find(p => p.startPos !== 'DH' && !assignedIds.has(p.playerId))
        || roster.find(p => !assignedIds.has(p.playerId));
      if (fallback) {
        defense[code] = fallback.playerId;
        assignedIds.add(fallback.playerId);
      }
    }
  }

  return {
    teamId: teamInput.teamId || teamInput.id || null,
    name: teamInput.name || 'Team',
    shortName: (teamInput.shortName || teamInput.name || 'TEAM').slice(0, 8).toUpperCase(),
    color: teamInput.color || '#1d4ed8',
    lineup: lineupPlayers,
    roster,
    defense
  };
}

function emptyBatterStats(player) {
  return {
    playerId: player.playerId,
    number: player.number,
    name: player.name,
    PA: 0, AB: 0, R: 0, H: 0,
    '1B': 0, '2B': 0, '3B': 0, HR: 0,
    RBI: 0, BB: 0, IBB: 0, HBP: 0,
    K: 0, KC: 0, SAC: 0, SF: 0,
    ROE: 0, FC: 0, SB: 0, CS: 0,
    pitchesSeen: 0
  };
}

function emptyPitcherStats(player) {
  return {
    playerId: player.playerId,
    number: player.number,
    name: player.name,
    age: player.age || 11,
    throws: player.throws || 'R',
    outsRecorded: 0,
    BF: 0,
    pitches: 0,
    strikes: 0,
    balls: 0,
    H: 0, R: 0, ER: 0,
    BB: 0, IBB: 0, HBP: 0,
    K: 0, HR: 0, WP: 0, BK: 0,
    officialPitchOverride: null
  };
}

export function findSidePlayer(side, playerId) {
  if (!playerId) return null;
  return side.lineup.find(p => p.playerId === playerId)
    || (side.roster || []).find(p => p.playerId === playerId)
    || null;
}

/**
 * Replays all events in `game.events` and returns complete derived state.
 */
export function deriveGameState(game) {
  const rules = game.rules || {};
  const regInnings = Number(rules.innings) || 6;

  function initSideRuntime(rawSide) {
    const cloned = structuredClone(rawSide);
    if (!cloned.roster || !cloned.roster.length) {
      cloned.roster = structuredClone(cloned.lineup || []);
    }
    return {
      ...cloned,
      runs: 0,
      hits: 0,
      errors: 0,
      inningRuns: {},
      batterIdx: 0,
      batterStats: {},
      pitcherStats: {},
      pitcherOrder: [],
      fairPlay: {},
      scorebook: {},
      burnedIds: [],
      burnedPitcherIds: [],
      stintBF: 0,
      stintCompletedHalf: false,
      moundVisitsLeft: Number(rules.moundVisitLimit) || 0,
      moundVisitsUsed: 0,
      absChallengesLeft: Number(rules.absChallengeLimit) || 0,
      absChallengesUsed: 0,
      replayChallengesLeft: Number(rules.replayChallengeLimit) || 0,
      replayChallengesUsed: 0
    };
  }

  const sides = {
    away: initSideRuntime(game.away),
    home: initSideRuntime(game.home)
  };

  for (const sideKey of ['away', 'home']) {
    const s = sides[sideKey];
    s.lineup.forEach((p, idx) => {
      s.batterStats[p.playerId] = emptyBatterStats(p);
      s.fairPlay[p.playerId] = { BENCH: 0, INFIELD: 0, OUTFIELD: 0, positions: {} };
      s.scorebook[idx] = {};
    });
    for (const rp of s.roster) {
      if (!s.fairPlay[rp.playerId]) {
        s.fairPlay[rp.playerId] = { BENCH: 0, INFIELD: 0, OUTFIELD: 0, positions: {} };
      }
    }
    ensureCurrentPitcherRegistered(s);
    advancePastFlexIfNeeded(s);
  }

  let inning = 1;
  let half = 'top';
  let outs = 0;
  let balls = 0;
  let strikes = 0;
  let halfRuns = 0;
  let disengagements = 0; // Resets each PA or whenever a runner advances (MLB Rule 5.07(f))
  let isOver = game.status === 'final';
  let endReason = '';
  let finishBatterLocks = {};
  let fairPlayCreditedHalf = new Set();
  let extraInningMoundVisitGranted = new Set();

  let bases = { 1: null, 2: null, 3: null };
  const playLog = [];

  function offKey() { return half === 'top' ? 'away' : 'home'; }
  function defKey() { return half === 'top' ? 'home' : 'away'; }

  function ensureInningBucket(sideObj, inn) {
    if (sideObj.inningRuns[inn] === undefined) sideObj.inningRuns[inn] = 0;
  }

  function grantExtraInningResourcesIfNeeded(inn) {
    if (inn <= regInnings || extraInningMoundVisitGranted.has(inn)) return;
    extraInningMoundVisitGranted.add(inn);
    if (Number(rules.moundVisitLimit) > 0) {
      // MLB/MiLB awards 1 additional mound visit in extra innings
      sides.away.moundVisitsLeft += 1;
      sides.home.moundVisitsLeft += 1;
    }
    if (Number(rules.replayChallengeLimit) > 0) {
      if (sides.away.replayChallengesLeft === 0) sides.away.replayChallengesLeft = 1;
      if (sides.home.replayChallengesLeft === 0) sides.home.replayChallengesLeft = 1;
    }
  }

  function creditFairPlayForHalf() {
    const key = `${inning}_${half}`;
    if (fairPlayCreditedHalf.has(key)) return;
    fairPlayCreditedHalf.add(key);
    const def = sides[defKey()];
    const activeFielders = new Map();
    for (const [posCode, pid] of Object.entries(def.defense || {})) {
      if (pid) activeFielders.set(pid, posCode);
    }
    for (const p of def.lineup) {
      if (!def.fairPlay[p.playerId]) {
        def.fairPlay[p.playerId] = { BENCH: 0, INFIELD: 0, OUTFIELD: 0, positions: {} };
      }
      const fp = def.fairPlay[p.playerId];
      const pos = activeFielders.get(p.playerId);
      if (pos) {
        fp.positions[pos] = (fp.positions[pos] || 0) + 1;
        if (['LF', 'CF', 'RF', 'SF'].includes(pos)) fp.OUTFIELD += 1;
        else fp.INFIELD += 1;
      } else {
        fp.BENCH += 1;
      }
    }
  }

  function placeTiebreakerRunnerIfApplicable() {
    if (!rules.tiebreakerRunnerOn2nd || inning <= regInnings) return;
    const off = sides[offKey()];
    if (!off.lineup.length) return;
    let prevIdx = (off.batterIdx - 1 + off.lineup.length) % off.lineup.length;
    if (off.lineup[prevIdx]?.isFlexOnly && off.lineup.length > 1) {
      prevIdx = (prevIdx - 1 + off.lineup.length) % off.lineup.length;
    }
    const runner = off.lineup[prevIdx];
    if (runner) {
      bases[2] = {
        playerId: runner.playerId,
        slotIdx: prevIdx,
        pitcherId: sides[defKey()].defense.P || null,
        earnedPossible: false
      };
      pushScorebookCell(off, prevIdx, inning, {
        code: 'ITB',
        notation: 'ITB 2B',
        maxBase: 2,
        scored: false,
        outNum: 0,
        balls: 0,
        strikes: 0,
        runsOnPlay: 0
      });
    }
  }

  function transitionHalfInning() {
    creditFairPlayForHalf();
    // Completing a half-inning satisfies the MLB/MiLB 3-batter minimum for the active pitcher
    sides[defKey()].stintCompletedHalf = true;

    outs = 0;
    balls = 0;
    strikes = 0;
    halfRuns = 0;
    disengagements = 0;
    bases = { 1: null, 2: null, 3: null };

    const completedInningForHome = half === 'top' ? inning - 1 : inning;
    if (Array.isArray(rules.mercyRules)) {
      for (const mr of rules.mercyRules) {
        if (half === 'top' && inning >= mr.inning && (sides.home.runs - sides.away.runs) >= mr.diff) {
          isOver = true;
          endReason = `Mercy Rule (${mr.diff} runs after ${mr.inning} inn)`;
          return;
        }
        if (half === 'bottom' && completedInningForHome >= mr.inning && Math.abs(sides.home.runs - sides.away.runs) >= mr.diff) {
          isOver = true;
          endReason = `Mercy Rule (${mr.diff} runs after ${inning} inn)`;
          return;
        }
      }
    }

    if (half === 'top') {
      if (inning >= regInnings && sides.home.runs > sides.away.runs) {
        isOver = true;
        endReason = 'Final';
        return;
      }
      half = 'bottom';
      ensureInningBucket(sides.home, inning);
      placeTiebreakerRunnerIfApplicable();
    } else {
      if (inning >= regInnings && sides.home.runs !== sides.away.runs) {
        isOver = true;
        endReason = 'Final';
        return;
      }
      inning += 1;
      half = 'top';
      grantExtraInningResourcesIfNeeded(inning);
      ensureInningBucket(sides.away, inning);
      placeTiebreakerRunnerIfApplicable();
    }
  }

  function addRunForRunner(runnerObj, isEarned, rbiBatterId = null) {
    const off = sides[offKey()];
    const def = sides[defKey()];
    ensureInningBucket(off, inning);

    const capActive = rules.runCapPerInning > 0 && !(rules.uncappedFinalInning && inning >= regInnings);
    if (capActive && halfRuns >= rules.runCapPerInning) {
      return false;
    }

    off.runs += 1;
    off.inningRuns[inning] += 1;
    halfRuns += 1;

    if (runnerObj?.playerId) {
      if (!off.batterStats[runnerObj.playerId]) {
        const pl = findSidePlayer(off, runnerObj.playerId) || { playerId: runnerObj.playerId, number: '?', name: 'Runner' };
        off.batterStats[runnerObj.playerId] = emptyBatterStats(pl);
      }
      off.batterStats[runnerObj.playerId].R += 1;
    }
    if (runnerObj?.slotIdx !== undefined) {
      markScorebookCellBase(off, runnerObj.slotIdx, inning, 4, true);
    }

    const respPitcherId = runnerObj?.pitcherId || def.defense.P;
    if (respPitcherId && def.pitcherStats[respPitcherId]) {
      def.pitcherStats[respPitcherId].R += 1;
      if (isEarned && runnerObj?.earnedPossible !== false) {
        def.pitcherStats[respPitcherId].ER += 1;
      }
    }

    if (rbiBatterId && off.batterStats[rbiBatterId]) {
      off.batterStats[rbiBatterId].RBI += 1;
    }
    return true;
  }

  function advanceBatterPointer(offSide, defSide) {
    disengagements = 0;
    if (defSide) defSide.stintBF += 1;
    if (!offSide.lineup.length) return;
    offSide.batterIdx = (offSide.batterIdx + 1) % offSide.lineup.length;
    advancePastFlexIfNeeded(offSide);
  }

  function recordPitchOnPitcher(defSide, isStrike, offBatterStats = null) {
    const pid = defSide.defense.P;
    if (pid) {
      ensureCurrentPitcherRegistered(defSide);
      const ps = defSide.pitcherStats[pid];
      ps.pitches += 1;
      if (isStrike) ps.strikes += 1;
      else ps.balls += 1;
    }
    if (offBatterStats) {
      offBatterStats.pitchesSeen += 1;
    }
  }

  function checkAutoHalfEnd() {
    if (isOver) return;
    if (half === 'bottom' && inning >= regInnings && sides.home.runs > sides.away.runs) {
      isOver = true;
      endReason = 'Walk-off Final';
      return;
    }
    const capActive = rules.runCapPerInning > 0 && !(rules.uncappedFinalInning && inning >= regInnings);
    if (outs >= 3) {
      transitionHalfInning();
    } else if (capActive && halfRuns >= rules.runCapPerInning) {
      transitionHalfInning();
    }
  }

  function enforceBalkAdvance(evIndex, off, def, pStats, labelText) {
    if (pStats) pStats.BK += 1;
    const nextBases = { 1: null, 2: null, 3: null };
    let runsAdded = 0;
    for (const bNum of [3, 2, 1]) {
      const occ = bases[bNum];
      if (!occ) continue;
      if (bNum === 3) {
        if (addRunForRunner(occ, true, null)) runsAdded += 1;
      } else {
        nextBases[bNum + 1] = occ;
        markScorebookCellBase(off, occ.slotIdx, inning, bNum + 1, false);
      }
    }
    bases = nextBases;
    disengagements = 0;
    playLog.push({
      evIndex, inning, half,
      summary: `${labelText}${runsAdded ? ` (${runsAdded} R)` : ''}`
    });
    checkAutoHalfEnd();
  }

  ensureInningBucket(sides.away, 1);

  (game.events || []).forEach((ev, evIndex) => {
    const off = sides[offKey()];
    const def = sides[defKey()];
    ensureInningBucket(off, inning);
    ensureCurrentPitcherRegistered(def);

    const batterSlotIdx = off.batterIdx;
    const batter = off.lineup[batterSlotIdx] || { playerId: 'unk', name: 'Batter', number: '0' };
    const bStats = off.batterStats[batter.playerId];
    const pitcherId = def.defense.P;
    const pStats = pitcherId ? def.pitcherStats[pitcherId] : null;

    if (ev.type === 'PITCH') {
      creditFairPlayForHalf();
      const isStrikeCall = ev.call !== 'BALL';
      recordPitchOnPitcher(def, isStrikeCall, bStats);

      if (ev.call === 'BALL') {
        balls += 1;
        if (balls >= 4 && rules.allowWalks !== false && !rules.coachPitch) {
          applyForceWalkOrHBP({
            code: 'BB',
            label: 'Walk (4 Balls)',
            evIndex,
            off, def, batter, batterSlotIdx, bStats, pStats, pitcherId
          });
        } else {
          playLog.push({
            evIndex, inning, half,
            summary: `Ball ${balls} to #${batter.number} ${batter.name} (${balls}-${strikes})`
          });
        }
      } else if (ev.call === 'FOUL') {
        if (strikes < 2) strikes += 1;
        playLog.push({
          evIndex, inning, half,
          summary: `Foul by #${batter.number} ${batter.name} (${balls}-${strikes})`
        });
      } else {
        strikes += 1;
        if (strikes >= 3) {
          const kCode = ev.call === 'CALLED_STRIKE' ? 'KC' : 'K';
          applySimpleStrikeout({
            code: kCode,
            evIndex,
            off, def, batter, batterSlotIdx, bStats, pStats
          });
        } else {
          const callName = ev.call === 'CALLED_STRIKE' ? 'Called strike' : 'Swinging strike';
          playLog.push({
            evIndex, inning, half,
            summary: `${callName} on #${batter.number} ${batter.name} (${balls}-${strikes})`
          });
        }
      }
      return;
    }

    if (ev.type === 'DISENGAGEMENT') {
      creditFairPlayForHalf();
      disengagements += 1;
      const limit = Number(rules.disengagementLimit) || 0;
      if (limit > 0 && disengagements > limit && (bases[1] || bases[2] || bases[3])) {
        enforceBalkAdvance(evIndex, off, def, pStats, `3rd Disengagement Violation — Automatic Balk!`);
      } else {
        playLog.push({
          evIndex, inning, half,
          summary: `Pitcher disengagement / pickoff throw (${disengagements}${limit ? '/' + limit : ''})`
        });
      }
      return;
    }

    if (ev.type === 'PRO_EVENT') {
      if (ev.action === 'MOUND_VISIT') {
        const target = sides[ev.side] || def;
        target.moundVisitsUsed += 1;
        target.moundVisitsLeft = Math.max(0, target.moundVisitsLeft - 1);
        playLog.push({
          evIndex, inning, half,
          summary: `Mound visit by ${target.shortName} (${target.moundVisitsLeft} remaining)`
        });
      } else if (ev.action === 'ABS_CHALLENGE') {
        const target = sides[ev.side] || off;
        target.absChallengesUsed += 1;
        if (!ev.overturned) {
          target.absChallengesLeft = Math.max(0, target.absChallengesLeft - 1);
        }
        playLog.push({
          evIndex, inning, half,
          summary: `ABS Challenge (${target.shortName}): ${ev.overturned ? 'OVERTURNED — Challenge retained' : `UPHELD — ${target.absChallengesLeft} left`}`
        });
      } else if (ev.action === 'REPLAY_CHALLENGE') {
        const target = sides[ev.side] || off;
        target.replayChallengesUsed += 1;
        if (!ev.overturned) {
          target.replayChallengesLeft = Math.max(0, target.replayChallengesLeft - 1);
        }
        playLog.push({
          evIndex, inning, half,
          summary: `Replay Review (${target.shortName}): ${ev.overturned ? 'OVERTURNED — Challenge retained' : `UPHELD / STANDS — ${target.replayChallengesLeft} left`}`
        });
      } else if (ev.action === 'PITCH_CLOCK_VIOLATION') {
        creditFairPlayForHalf();
        if (ev.violator === 'pitcher') {
          balls += 1;
          if (balls >= 4 && rules.allowWalks !== false) {
            applyForceWalkOrHBP({
              code: 'BB',
              label: 'Walk (Pitch Clock Violation — Auto Ball 4)',
              evIndex,
              off, def, batter, batterSlotIdx, bStats, pStats, pitcherId
            });
          } else {
            playLog.push({
              evIndex, inning, half,
              summary: `Pitch Clock Violation on pitcher — Automatic Ball ${balls} (${balls}-${strikes})`
            });
          }
        } else {
          strikes += 1;
          if (strikes >= 3) {
            applySimpleStrikeout({
              code: 'KC',
              evIndex,
              off, def, batter, batterSlotIdx, bStats, pStats,
              customLabel: 'Strikeout (Batter Pitch Clock Violation — Auto Strike 3)'
            });
          } else {
            playLog.push({
              evIndex, inning, half,
              summary: `Pitch Clock Violation on batter — Automatic Strike ${strikes} (${balls}-${strikes})`
            });
          }
        }
      }
      return;
    }

    if (ev.type === 'FINISH_BATTER_LOCK') {
      const lockKey = `${defKey()}_${ev.pitcherId}`;
      finishBatterLocks[lockKey] = ev.lockedCount;
      if (def.pitcherStats[ev.pitcherId]) {
        def.pitcherStats[ev.pitcherId].officialPitchOverride = ev.lockedCount;
      }
      playLog.push({
        evIndex, inning, half,
        summary: `Pitch threshold locked at ${ev.lockedCount} pitches to finish current batter`
      });
      return;
    }

    if (ev.type === 'PLAY') {
      creditFairPlayForHalf();
      const code = ev.code;
      const isZeroPitchIBB = code === 'IBB' && rules.autoIBBZeroPitches !== false;
      const pitchesToAdd = isZeroPitchIBB ? 0 : Number(ev.pitchesAdded ?? (ev.fromQuickMode ? 0 : 1));
      const strikesToAdd = isZeroPitchIBB ? 0 : Number(ev.strikesAdded ?? (ev.fromQuickMode ? 0 : (['BB', 'IBB', 'HBP', 'CI'].includes(code) ? 0 : 1)));
      for (let i = 0; i < pitchesToAdd; i++) {
        recordPitchOnPitcher(def, i < strikesToAdd, bStats);
      }

      const startBalls = balls;
      const startStrikes = strikes;
      let outsOnPlay = 0;
      let runsOnPlay = 0;

      if (bStats) {
        bStats.PA += 1;
        const nonAB = ['BB', 'IBB', 'HBP', 'CI', 'SAC', 'SF'].includes(code);
        if (!nonAB) bStats.AB += 1;

        if (['1B', 'BUNT1B', '2B', '3B', 'HR'].includes(code)) {
          bStats.H += 1;
          off.hits += 1;
          if (pStats) pStats.H += 1;
          const hitKey = code === 'BUNT1B' ? '1B' : code;
          bStats[hitKey] = (bStats[hitKey] || 0) + 1;
          if (code === 'HR' && pStats) pStats.HR += 1;
        } else if (code === 'BB' || code === 'IBB') {
          bStats.BB += 1;
          if (code === 'IBB') bStats.IBB += 1;
          if (pStats) {
            pStats.BB += 1;
            if (code === 'IBB') pStats.IBB += 1;
          }
        } else if (code === 'HBP') {
          bStats.HBP += 1;
          if (pStats) pStats.HBP += 1;
        } else if (code === 'K' || code === 'KC' || code === 'D3K') {
          bStats.K += 1;
          if (code === 'KC') bStats.KC += 1;
          if (pStats) pStats.K += 1;
        } else if (code === 'SAC') {
          bStats.SAC += 1;
        } else if (code === 'SF') {
          bStats.SF += 1;
        } else if (code === 'ROE') {
          bStats.ROE += 1;
        } else if (code === 'FC') {
          bStats.FC += 1;
        }
      }
      if (pStats) pStats.BF += 1;

      if (code === 'ROE' || Number(ev.errors) > 0) {
        def.errors += Number(ev.errors) || 1;
      }

      const nextBases = { 1: null, 2: null, 3: null };
      const movesMap = new Map((ev.runnerMoves || []).map(m => [Number(m.from), m]));

      for (const bNum of [3, 2, 1]) {
        const occ = bases[bNum];
        if (!occ) continue;
        const mv = movesMap.get(bNum);
        if (!mv || mv.to === bNum) {
          nextBases[bNum] = occ;
        } else if (mv.out) {
          outsOnPlay += 1;
          if (pStats) pStats.outsRecorded += 1;
          markScorebookOut(off, occ.slotIdx, inning, outs + outsOnPlay);
        } else if (mv.to === 4 || mv.scored) {
          const giveRbi = mv.rbi !== undefined ? mv.rbi : !['ROE', 'DP'].includes(code);
          const isEarned = mv.earned !== undefined ? mv.earned : code !== 'ROE';
          const counted = addRunForRunner(occ, isEarned, giveRbi ? batter.playerId : null);
          if (counted) runsOnPlay += 1;
        } else if ([1, 2, 3].includes(Number(mv.to))) {
          nextBases[Number(mv.to)] = occ;
          markScorebookCellBase(off, occ.slotIdx, inning, Number(mv.to), false);
        }
      }

      let batterMaxBase = 0;
      let batterScored = false;
      let batterOutNum = 0;

      if (ev.batterOut) {
        outsOnPlay += 1;
        batterOutNum = outs + outsOnPlay;
        if (pStats) pStats.outsRecorded += 1;
      } else {
        const dest = Number(ev.batterTo ?? 0);
        if (dest === 4) {
          batterMaxBase = 4;
          batterScored = true;
          const batterRunner = {
            playerId: batter.playerId,
            slotIdx: batterSlotIdx,
            pitcherId,
            earnedPossible: code !== 'ROE'
          };
          const giveRbi = ev.batterRbi !== undefined ? ev.batterRbi : code !== 'ROE';
          const counted = addRunForRunner(batterRunner, code !== 'ROE', giveRbi ? batter.playerId : null);
          if (counted) runsOnPlay += 1;
        } else if ([1, 2, 3].includes(dest)) {
          batterMaxBase = dest;
          nextBases[dest] = {
            playerId: batter.playerId,
            slotIdx: batterSlotIdx,
            pitcherId,
            earnedPossible: code !== 'ROE' && code !== 'CI'
          };
        }
      }

      bases = nextBases;
      outs += outsOnPlay;
      balls = 0;
      strikes = 0;

      pushScorebookCell(off, batterSlotIdx, inning, {
        code: code === 'BUNT1B' ? '1B' : code,
        notation: ev.notation || code,
        maxBase: batterMaxBase,
        scored: batterScored,
        outNum: batterOutNum,
        balls: startBalls,
        strikes: startStrikes,
        runsOnPlay
      });

      const runNote = runsOnPlay > 0 ? ` (${runsOnPlay} R)` : '';
      const outNote = outsOnPlay > 0 ? ` [${outs} out]` : '';
      playLog.push({
        evIndex,
        inning,
        half,
        summary: `#${batter.number} ${batter.name}: ${ev.notation || (isZeroPitchIBB ? 'Auto IBB (0 P)' : code)}${ev.location ? ' to ' + ev.location : ''}${runNote}${outNote}`
      });

      advanceBatterPointer(off, def);
      checkAutoHalfEnd();
      return;
    }

    if (ev.type === 'RUNNER_EVENT') {
      creditFairPlayForHalf();
      if (ev.action === 'COURTESY_RUNNER' || ev.action === 'PINCH_RUNNER') {
        const bNum = Number(ev.base);
        const occ = bases[bNum];
        const rep = findSidePlayer(off, ev.replacementPlayerId);
        if (occ && rep) {
          if (ev.action === 'PINCH_RUNNER' && occ.slotIdx !== undefined && off.lineup[occ.slotIdx]) {
            const oldPl = off.lineup[occ.slotIdx];
            if (rules.allowReEntry === false && !off.burnedIds.includes(oldPl.playerId)) {
              off.burnedIds.push(oldPl.playerId);
            }
            off.lineup[occ.slotIdx] = { ...oldPl, ...rep, startPos: oldPl.startPos };
            if (!off.batterStats[rep.playerId]) off.batterStats[rep.playerId] = emptyBatterStats(rep);
            for (const [pos, pid] of Object.entries(off.defense)) {
              if (pid === oldPl.playerId) off.defense[pos] = rep.playerId;
            }
          }
          bases[bNum] = {
            ...occ,
            courtesyForId: occ.playerId,
            playerId: rep.playerId
          };
          if (!off.batterStats[rep.playerId]) off.batterStats[rep.playerId] = emptyBatterStats(rep);
          playLog.push({
            evIndex, inning, half,
            summary: `${ev.action === 'PINCH_RUNNER' ? 'Pinch runner' : 'Courtesy runner'} #${rep.number} ${rep.name} on ${bNum}B`
          });
        }
        return;
      }

      const nextBases = { ...bases };
      let outsAdded = 0;
      let runsAdded = 0;
      let anyRunnerAdvanced = false;

      if (ev.action === 'WP' && pStats) pStats.WP += 1;
      if (ev.action === 'BK' && pStats) pStats.BK += 1;

      const sortedMoves = [...(ev.moves || [])].sort((a, b) => Number(b.from) - Number(a.from));
      for (const mv of sortedMoves) {
        const fromB = Number(mv.from);
        const occ = nextBases[fromB];
        if (!occ) continue;
        nextBases[fromB] = null;

        const rStats = off.batterStats[occ.playerId];
        if (ev.action === 'SB' && rStats && !mv.out) rStats.SB += 1;
        if (ev.action === 'CS' && rStats && mv.out) rStats.CS += 1;

        if (mv.out) {
          outsAdded += 1;
          if (pStats) pStats.outsRecorded += 1;
          markScorebookOut(off, occ.slotIdx, inning, outs + outsAdded);
        } else if (Number(mv.to) === 4 || mv.scored) {
          anyRunnerAdvanced = true;
          const isEarned = ev.action !== 'PB';
          if (addRunForRunner(occ, isEarned, null)) runsAdded += 1;
        } else if ([1, 2, 3].includes(Number(mv.to))) {
          if (Number(mv.to) > fromB) anyRunnerAdvanced = true;
          nextBases[Number(mv.to)] = occ;
          markScorebookCellBase(off, occ.slotIdx, inning, Number(mv.to), false);
        }
      }

      // MLB Rule 5.07(f): If a runner advances during the PA, pitcher disengagement count resets to 0
      if (anyRunnerAdvanced) disengagements = 0;

      bases = nextBases;
      outs += outsAdded;

      const labelMap = {
        SB: 'Stolen Base',
        CS: 'Caught Stealing',
        PO: 'Pickoff',
        WP: 'Wild Pitch',
        PB: 'Passed Ball',
        BK: game.sport === 'softball' ? 'Illegal Pitch' : 'Balk',
        ADV: 'Runner Advance',
        OUT_BASE: 'Runner Out on Base'
      };
      playLog.push({
        evIndex, inning, half,
        summary: `${labelMap[ev.action] || ev.action}${runsAdded ? ` (${runsAdded} R)` : ''}${outsAdded ? ` [${outs} out]` : ''}`
      });
      checkAutoHalfEnd();
      return;
    }

    if (ev.type === 'DEF_SUB') {
      const targetSide = sides[ev.side];
      if (targetSide && ev.defense) {
        const prevP = targetSide.defense.P;
        const nextP = ev.defense.P;
        if (prevP && nextP && prevP !== nextP) {
          // Reset 3-batter minimum stint counter for incoming pitcher
          targetSide.stintBF = 0;
          targetSide.stintCompletedHalf = false;
          if (rules.allowReEntry === false) {
            if (!targetSide.burnedPitcherIds.includes(prevP)) {
              targetSide.burnedPitcherIds.push(prevP);
            }
            // Under Ohtani two-way rule, if prevP is actively batting as DH, keep them eligible to bat; otherwise burn from game
            const isBattingDH = rules.twoWayDH && targetSide.lineup.some(lp => lp.playerId === prevP);
            if (!isBattingDH && !targetSide.burnedIds.includes(prevP)) {
              targetSide.burnedIds.push(prevP);
            }
          }
        }
        targetSide.defense = { ...targetSide.defense, ...ev.defense };
        ensureCurrentPitcherRegistered(targetSide);
      }
      playLog.push({
        evIndex, inning, half,
        summary: `${targetSide?.shortName || ev.side} defense/bullpen updated${ev.note ? ': ' + ev.note : ''}`
      });
      return;
    }

    if (ev.type === 'LINEUP_ADD_OR_SUB') {
      const targetSide = sides[ev.side];
      if (targetSide) {
        const incoming = normalizePlayerObj(ev.player, targetSide.roster.length);
        if (!targetSide.roster.some(r => r.playerId === incoming.playerId)) {
          targetSide.roster.push(incoming);
        }

        if (ev.mode === 'add') {
          const newIdx = targetSide.lineup.length;
          targetSide.lineup.push(incoming);
          targetSide.batterStats[incoming.playerId] = emptyBatterStats(incoming);
          targetSide.fairPlay[incoming.playerId] = { BENCH: 0, INFIELD: 0, OUTFIELD: 0, positions: {} };
          targetSide.scorebook[newIdx] = {};
          playLog.push({
            evIndex, inning, half,
            summary: `Added #${incoming.number} ${incoming.name} to ${targetSide.shortName} batting order`
          });
        } else if (ev.mode === 'sub' && targetSide.lineup[ev.slotIdx]) {
          const oldPl = targetSide.lineup[ev.slotIdx];
          if (rules.allowReEntry === false && !targetSide.burnedIds.includes(oldPl.playerId)) {
            targetSide.burnedIds.push(oldPl.playerId);
          }
          const newPl = {
            ...oldPl,
            ...incoming,
            startPos: ev.newPos || oldPl.startPos
          };
          targetSide.lineup[ev.slotIdx] = newPl;
          if (!targetSide.batterStats[newPl.playerId]) {
            targetSide.batterStats[newPl.playerId] = emptyBatterStats(newPl);
          }
          if (!targetSide.fairPlay[newPl.playerId]) {
            targetSide.fairPlay[newPl.playerId] = { BENCH: 0, INFIELD: 0, OUTFIELD: 0, positions: {} };
          }
          for (const [pos, pid] of Object.entries(targetSide.defense)) {
            if (pid === oldPl.playerId) targetSide.defense[pos] = newPl.playerId;
          }
          playLog.push({
            evIndex, inning, half,
            summary: `Substitution (${targetSide.shortName}): #${newPl.number} ${newPl.name} in for #${oldPl.number} ${oldPl.name}`
          });
        }
      }
      return;
    }

    if (ev.type === 'END_HALF') {
      playLog.push({
        evIndex, inning, half,
        summary: `End of ${half === 'top' ? 'Top' : 'Bottom'} ${inning}${ev.reason ? ' (' + ev.reason + ')' : ''}`
      });
      transitionHalfInning();
      return;
    }

    if (ev.type === 'BOOTH_ADJUST') {
      const d = Number(ev.delta ?? 1);
      if (ev.target === 'BALL') balls = Math.max(0, Math.min(3, balls + d));
      else if (ev.target === 'STRIKE') strikes = Math.max(0, Math.min(2, strikes + d));
      else if (ev.target === 'OUT') {
        outs = Math.max(0, outs + d);
        if (outs >= 3) transitionHalfInning();
      } else if (ev.target === 'RESET_COUNT') {
        balls = 0; strikes = 0;
      } else if (ev.target === 'AWAY_RUN') {
        ensureInningBucket(sides.away, inning);
        sides.away.runs = Math.max(0, sides.away.runs + d);
        sides.away.inningRuns[inning] = Math.max(0, (sides.away.inningRuns[inning] || 0) + d);
      } else if (ev.target === 'HOME_RUN') {
        ensureInningBucket(sides.home, inning);
        sides.home.runs = Math.max(0, sides.home.runs + d);
        sides.home.inningRuns[inning] = Math.max(0, (sides.home.inningRuns[inning] || 0) + d);
      } else if (ev.target === 'AWAY_HIT') sides.away.hits = Math.max(0, sides.away.hits + d);
      else if (ev.target === 'HOME_HIT') sides.home.hits = Math.max(0, sides.home.hits + d);
      else if (ev.target === 'AWAY_ERR') sides.away.errors = Math.max(0, sides.away.errors + d);
      else if (ev.target === 'HOME_ERR') sides.home.errors = Math.max(0, sides.home.errors + d);
      else if (ev.target === 'NEXT_HALF') transitionHalfInning();

      playLog.push({
        evIndex, inning, half,
        summary: `Booth adjustment: ${ev.target} (${d >= 0 ? '+' + d : d})`
      });
      return;
    }

    if (ev.type === 'MANUAL_OVERRIDE') {
      if (typeof ev.outs === 'number') outs = Math.max(0, Math.min(2, ev.outs));
      if (typeof ev.balls === 'number') balls = Math.max(0, Math.min(3, ev.balls));
      if (typeof ev.strikes === 'number') strikes = Math.max(0, Math.min(2, ev.strikes));
      if (typeof ev.batterIdx === 'number' && off.lineup[ev.batterIdx]) {
        off.batterIdx = ev.batterIdx;
      }
      if (ev.bases) {
        const rebuilt = { 1: null, 2: null, 3: null };
        for (const bNum of [1, 2, 3]) {
          const pid = ev.bases[bNum];
          if (pid) {
            const sIdx = off.lineup.findIndex(p => p.playerId === pid);
            rebuilt[bNum] = {
              playerId: pid,
              slotIdx: sIdx >= 0 ? sIdx : 0,
              pitcherId,
              earnedPossible: true
            };
          }
        }
        bases = rebuilt;
      }
      if (typeof ev.awayRunsDelta === 'number' && ev.awayRunsDelta !== 0) {
        ensureInningBucket(sides.away, inning);
        sides.away.runs = Math.max(0, sides.away.runs + ev.awayRunsDelta);
        sides.away.inningRuns[inning] = Math.max(0, (sides.away.inningRuns[inning] || 0) + ev.awayRunsDelta);
      }
      if (typeof ev.homeRunsDelta === 'number' && ev.homeRunsDelta !== 0) {
        ensureInningBucket(sides.home, inning);
        sides.home.runs = Math.max(0, sides.home.runs + ev.homeRunsDelta);
        sides.home.inningRuns[inning] = Math.max(0, (sides.home.inningRuns[inning] || 0) + ev.homeRunsDelta);
      }
      playLog.push({
        evIndex, inning, half,
        summary: `Manual situation override${ev.note ? ': ' + ev.note : ''}`
      });
      return;
    }

    if (ev.type === 'END_GAME') {
      creditFairPlayForHalf();
      isOver = true;
      endReason = ev.reason || 'Final';
      playLog.push({ evIndex, inning, half, summary: `Game marked Final (${endReason})` });
    }
  });

  function applyForceWalkOrHBP({ code, label, evIndex, off, def, batter, batterSlotIdx, bStats, pStats, pitcherId }) {
    const startBalls = balls;
    const startStrikes = strikes;
    if (bStats) {
      bStats.PA += 1;
      if (code === 'BB') bStats.BB += 1;
      if (code === 'HBP') bStats.HBP += 1;
    }
    if (pStats) {
      pStats.BF += 1;
      if (code === 'BB') pStats.BB += 1;
      if (code === 'HBP') pStats.HBP += 1;
    }

    let runsScored = 0;
    const nextBases = { ...bases };
    if (bases[1] && bases[2] && bases[3]) {
      if (addRunForRunner(bases[3], true, batter.playerId)) runsScored += 1;
      nextBases[3] = bases[2];
      markScorebookCellBase(off, bases[2].slotIdx, inning, 3, false);
      nextBases[2] = bases[1];
      markScorebookCellBase(off, bases[1].slotIdx, inning, 2, false);
    } else if (bases[1] && bases[2]) {
      nextBases[3] = bases[2];
      markScorebookCellBase(off, bases[2].slotIdx, inning, 3, false);
      nextBases[2] = bases[1];
      markScorebookCellBase(off, bases[1].slotIdx, inning, 2, false);
    } else if (bases[1]) {
      nextBases[2] = bases[1];
      markScorebookCellBase(off, bases[1].slotIdx, inning, 2, false);
    }
    nextBases[1] = {
      playerId: batter.playerId,
      slotIdx: batterSlotIdx,
      pitcherId,
      earnedPossible: true
    };

    bases = nextBases;
    balls = 0;
    strikes = 0;

    pushScorebookCell(off, batterSlotIdx, inning, {
      code,
      notation: code,
      maxBase: 1,
      scored: false,
      outNum: 0,
      balls: startBalls,
      strikes: startStrikes,
      runsOnPlay: runsScored
    });

    playLog.push({
      evIndex, inning, half,
      summary: `#${batter.number} ${batter.name}: ${label}${runsScored ? ' (1 R)' : ''}`
    });
    advanceBatterPointer(off, def);
    checkAutoHalfEnd();
  }

  function applySimpleStrikeout({ code, evIndex, off, def, batter, batterSlotIdx, bStats, pStats, customLabel = '' }) {
    const startBalls = balls;
    const startStrikes = strikes;
    if (bStats) {
      bStats.PA += 1;
      bStats.AB += 1;
      bStats.K += 1;
      if (code === 'KC') bStats.KC += 1;
    }
    if (pStats) {
      pStats.BF += 1;
      pStats.K += 1;
      pStats.outsRecorded += 1;
    }
    outs += 1;
    balls = 0;
    strikes = 0;

    pushScorebookCell(off, batterSlotIdx, inning, {
      code,
      notation: code === 'KC' ? 'ꓘ' : 'K',
      maxBase: 0,
      scored: false,
      outNum: outs,
      balls: startBalls,
      strikes: startStrikes,
      runsOnPlay: 0
    });

    playLog.push({
      evIndex, inning, half,
      summary: `#${batter.number} ${batter.name}: ${customLabel || `Strikeout (${code === 'KC' ? 'looking' : 'swinging'})`} [${outs} out]`
    });
    advanceBatterPointer(off, def);
    checkAutoHalfEnd();
  }

  const offense = sides[offKey()];
  const defense = sides[defKey()];
  const currentBatter = offense.lineup[offense.batterIdx] || null;
  const onDeckIdx = offense.lineup.length ? (offense.batterIdx + 1) % offense.lineup.length : 0;
  const onDeckBatter = offense.lineup[onDeckIdx] || null;
  const currentPitcherId = defense.defense.P;
  const currentPitcher = findSidePlayer(defense, currentPitcherId);
  const currentPitcherStats = currentPitcherId ? defense.pitcherStats[currentPitcherId] : null;

  const threeBatterStatus = rules.threeBatterMinimum ? {
    active: true,
    bf: defense.stintBF,
    completedHalf: defense.stintCompletedHalf,
    met: defense.stintBF >= 3 || defense.stintCompletedHalf
  } : null;

  const maxInning = Math.max(
    regInnings,
    inning,
    ...Object.keys(sides.away.inningRuns).map(Number),
    ...Object.keys(sides.home.inningRuns).map(Number)
  );

  const d3kEligible = Boolean(rules.droppedThirdStrike) && (!bases[1] || outs === 2);

  return {
    sport: game.sport,
    rules,
    regInnings,
    maxInning,
    inning,
    half,
    outs,
    balls,
    strikes,
    halfRuns,
    disengagements,
    bases,
    isOver,
    endReason,
    d3kEligible,
    threeBatterStatus,
    finishBatterLocks,
    away: sides.away,
    home: sides.home,
    offenseKey: offKey(),
    defenseKey: defKey(),
    offense,
    defense,
    currentBatter,
    onDeckBatter,
    currentPitcher,
    currentPitcherStats,
    playLog
  };
}

function ensureCurrentPitcherRegistered(side) {
  const pid = side.defense?.P;
  if (!pid) return;
  if (!side.pitcherStats[pid]) {
    const pl = findSidePlayer(side, pid) || { playerId: pid, number: '?', name: 'Pitcher', age: 25, throws: 'R' };
    side.pitcherStats[pid] = emptyPitcherStats(pl);
    side.pitcherOrder.push(pid);
  }
}

function advancePastFlexIfNeeded(side) {
  if (!side.lineup.length) return;
  let guard = 0;
  while (side.lineup[side.batterIdx]?.isFlexOnly && guard < side.lineup.length) {
    side.batterIdx = (side.batterIdx + 1) % side.lineup.length;
    guard++;
  }
}

function pushScorebookCell(side, slotIdx, inning, cell) {
  if (!side.scorebook[slotIdx]) side.scorebook[slotIdx] = {};
  if (!side.scorebook[slotIdx][inning]) side.scorebook[slotIdx][inning] = [];
  side.scorebook[slotIdx][inning].push(cell);
}

function markScorebookCellBase(side, slotIdx, inning, baseNum, scored) {
  const arr = side.scorebook[slotIdx]?.[inning];
  if (!arr || !arr.length) return;
  const last = arr[arr.length - 1];
  last.maxBase = Math.max(last.maxBase || 0, baseNum);
  if (scored) last.scored = true;
}

function markScorebookOut(side, slotIdx, inning, outNum) {
  const arr = side.scorebook[slotIdx]?.[inning];
  if (!arr || !arr.length) return;
  const last = arr[arr.length - 1];
  last.outNum = outNum;
}

export function getSmartRunnerDefaults(code, bases, outs) {
  const moves = [];
  let batterTo = 0;
  let batterOut = false;

  if (['K', 'KC', 'FO', 'LO', 'PO', 'IFF'].includes(code)) {
    batterOut = true;
    for (const b of [3, 2, 1]) {
      if (bases[b]) moves.push({ from: b, to: b, out: false, rbi: false });
    }
  } else if (code === 'GO') {
    batterOut = true;
    for (const b of [3, 2, 1]) {
      if (bases[b]) {
        const nextB = Math.min(4, b + 1);
        moves.push({ from: b, to: outs < 2 ? nextB : b, out: false, rbi: outs < 2 && nextB === 4 });
      }
    }
  } else if (code === 'SAC') {
    batterOut = true;
    for (const b of [3, 2, 1]) {
      if (bases[b]) {
        const nextB = Math.min(4, b + 1);
        moves.push({ from: b, to: nextB, out: false, rbi: nextB === 4 });
      }
    }
  } else if (code === 'SF') {
    batterOut = true;
    for (const b of [3, 2, 1]) {
      if (bases[b]) {
        moves.push({ from: b, to: b === 3 ? 4 : b, out: false, rbi: b === 3 });
      }
    }
  } else if (code === 'DP') {
    batterOut = true;
    let leadForcedOutDone = false;
    for (const b of [1, 2, 3]) {
      if (bases[b]) {
        if (!leadForcedOutDone) {
          moves.push({ from: b, to: b + 1, out: true, rbi: false });
          leadForcedOutDone = true;
        } else {
          moves.push({ from: b, to: b, out: false, rbi: false });
        }
      }
    }
  } else if (['BB', 'IBB', 'HBP', 'CI'].includes(code)) {
    batterTo = 1;
    const forced2 = Boolean(bases[1]);
    const forced3 = Boolean(bases[1] && bases[2]);
    const forced4 = Boolean(bases[1] && bases[2] && bases[3]);
    if (bases[3]) moves.push({ from: 3, to: forced4 ? 4 : 3, out: false, rbi: forced4 });
    if (bases[2]) moves.push({ from: 2, to: forced3 ? 3 : 2, out: false, rbi: false });
    if (bases[1]) moves.push({ from: 1, to: forced2 ? 2 : 1, out: false, rbi: false });
  } else if (['1B', 'BUNT1B', 'ROE', 'D3K'].includes(code)) {
    batterTo = 1;
    const giveRbi = !['ROE', 'D3K'].includes(code);
    for (const b of [3, 2, 1]) {
      if (bases[b]) {
        const dest = Math.min(4, b + 1);
        moves.push({ from: b, to: dest, out: false, rbi: giveRbi && dest === 4 });
      }
    }
  } else if (code === 'FC') {
    batterTo = 1;
    let outAssigned = false;
    for (const b of [1, 2, 3]) {
      if (bases[b]) {
        if (!outAssigned) {
          moves.push({ from: b, to: b + 1, out: true, rbi: false });
          outAssigned = true;
        } else {
          const dest = Math.min(4, b + 1);
          moves.push({ from: b, to: dest, out: false, rbi: dest === 4 });
        }
      }
    }
  } else if (code === '2B') {
    batterTo = 2;
    for (const b of [3, 2, 1]) {
      if (bases[b]) {
        const dest = Math.min(4, b + 2);
        moves.push({ from: b, to: dest, out: false, rbi: dest === 4 });
      }
    }
  } else if (code === '3B') {
    batterTo = 3;
    for (const b of [3, 2, 1]) {
      if (bases[b]) moves.push({ from: b, to: 4, out: false, rbi: true });
    }
  } else if (code === 'HR') {
    batterTo = 4;
    for (const b of [3, 2, 1]) {
      if (bases[b]) moves.push({ from: b, to: 4, out: false, rbi: true });
    }
  }

  return { batterTo, batterOut, moves: moves.sort((a, b) => b.from - a.from) };
}

export function computePitchStatus(pitches, leagueAge = 11, pitchRules = DEFAULT_PITCH_RULES, officialOverride = null) {
  const effectiveForRest = officialOverride ?? pitches;
  const ageRow = (pitchRules.ageMaxes || DEFAULT_PITCH_RULES.ageMaxes).find(
    r => leagueAge >= r.minAge && leagueAge <= r.maxAge
  ) || { maxPitches: 105, label: `Age ${leagueAge}` };

  const tiers = pitchRules.restTiers || DEFAULT_PITCH_RULES.restTiers;
  const currentTier = tiers.find(t => effectiveForRest >= t.min && effectiveForRest <= t.max) || { restDays: 0, max: 20 };
  const nextTier = tiers.find(t => t.min > effectiveForRest) || null;
  const buffer = pitchRules.warnBuffer ?? 5;

  const remainingToMax = Math.max(0, ageRow.maxPitches - pitches);
  const remainingToNextTier = nextTier ? Math.max(0, nextTier.min - pitches) : null;

  let level = 'ok';
  let alertText = `${currentTier.restDays}d rest`;

  if (pitches >= ageRow.maxPitches) {
    level = 'danger';
    alertText = `DAILY MAX REACHED (${ageRow.maxPitches}) — Finish batter only`;
  } else if (remainingToMax <= buffer) {
    level = 'danger';
    alertText = `${remainingToMax} pitch${remainingToMax === 1 ? '' : 'es'} to Daily Max (${ageRow.maxPitches})`;
  } else if (remainingToNextTier !== null && remainingToNextTier <= buffer) {
    level = 'warn';
    alertText = `${remainingToNextTier} pitch${remainingToNextTier === 1 ? '' : 'es'} to ${nextTier.restDays}d rest tier (${nextTier.min})`;
  }

  return {
    pitches,
    effectiveForRest,
    maxPitches: ageRow.maxPitches,
    restDays: currentTier.restDays,
    currentTierMax: currentTier.max,
    nextTierMin: nextTier?.min ?? null,
    remainingToMax,
    level,
    alertText
  };
}

export function calculateEligibleReturnDate(gameDateStr, restDays) {
  if (!gameDateStr) return '';
  const [y, m, d] = gameDateStr.split('-').map(Number);
  const dt = new Date(y, m - 1, d);
  const addDays = restDays === 0 ? 1 : restDays + 1;
  dt.setDate(dt.getDate() + addDays);
  return localDateISO(dt);
}

export function formatIP(outsRecorded) {
  const full = Math.floor(outsRecorded / 3);
  const rem = outsRecorded % 3;
  return `${full}.${rem}`;
}
