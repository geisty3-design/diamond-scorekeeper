// Season Stats Aggregator, Pitcher Rest-Day Eligibility Board & BAND/Chat Recap Formatter
import {
  deriveGameState,
  computePitchStatus,
  calculateEligibleReturnDate,
  formatIP,
  localDateISO
} from './engine.js';

export function fmtRate(num, den) {
  if (!den) return '.000';
  const val = num / den;
  return val >= 1 ? val.toFixed(3) : val.toFixed(3).replace(/^0/, '');
}

export function aggregateTeamSeasonStats(team, allGames) {
  const batting = {};
  const pitching = {};
  const fairPlay = {};
  let wins = 0;
  let losses = 0;
  let ties = 0;
  let runsFor = 0;
  let runsAgainst = 0;
  let eraInningsBase = team.sport === 'softball' ? 7 : 6;

  for (const p of team.players || []) {
    batting[p.id] = {
      playerId: p.id, number: p.number, name: p.name,
      GP: 0, PA: 0, AB: 0, R: 0, H: 0,
      '1B': 0, '2B': 0, '3B': 0, HR: 0,
      RBI: 0, BB: 0, HBP: 0, K: 0, SAC: 0, SF: 0, ROE: 0, SB: 0, CS: 0
    };
    pitching[p.id] = {
      playerId: p.id, number: p.number, name: p.name, age: p.age || 11,
      APP: 0, outsRecorded: 0, BF: 0, pitches: 0, strikes: 0,
      H: 0, R: 0, ER: 0, BB: 0, K: 0, HBP: 0, HR: 0, WP: 0
    };
    fairPlay[p.id] = {
      playerId: p.id, number: p.number, name: p.name,
      INFIELD: 0, OUTFIELD: 0, BENCH: 0, positions: {}
    };
  }

  const teamGames = [];

  for (const g of allGames) {
    const isAway = g.away?.teamId === team.id;
    const isHome = g.home?.teamId === team.id;
    if (!isAway && !isHome) continue;

    const st = deriveGameState(g);
    eraInningsBase = st.regInnings || eraInningsBase;
    const mySide = isAway ? st.away : st.home;
    const oppSide = isAway ? st.home : st.away;

    teamGames.push({ game: g, state: st, mySide, oppSide, isAway });

    runsFor += mySide.runs;
    runsAgainst += oppSide.runs;
    if (st.isOver || g.status === 'final') {
      if (mySide.runs > oppSide.runs) wins += 1;
      else if (mySide.runs < oppSide.runs) losses += 1;
      else ties += 1;
    }

    for (const [pid, bs] of Object.entries(mySide.batterStats || {})) {
      if (!batting[pid]) {
        batting[pid] = {
          playerId: pid, number: bs.number, name: bs.name,
          GP: 0, PA: 0, AB: 0, R: 0, H: 0,
          '1B': 0, '2B': 0, '3B': 0, HR: 0,
          RBI: 0, BB: 0, HBP: 0, K: 0, SAC: 0, SF: 0, ROE: 0, SB: 0, CS: 0
        };
      }
      const dst = batting[pid];
      dst.GP += 1;
      for (const k of ['PA', 'AB', 'R', 'H', '1B', '2B', '3B', 'HR', 'RBI', 'BB', 'HBP', 'K', 'SAC', 'SF', 'ROE', 'SB', 'CS']) {
        dst[k] += bs[k] || 0;
      }
    }

    for (const [pid, ps] of Object.entries(mySide.pitcherStats || {})) {
      if (ps.pitches === 0 && ps.BF === 0 && ps.outsRecorded === 0) continue;
      if (!pitching[pid]) {
        pitching[pid] = {
          playerId: pid, number: ps.number, name: ps.name, age: ps.age || 11,
          APP: 0, outsRecorded: 0, BF: 0, pitches: 0, strikes: 0,
          H: 0, R: 0, ER: 0, BB: 0, K: 0, HBP: 0, HR: 0, WP: 0
        };
      }
      const dst = pitching[pid];
      dst.APP += 1;
      for (const k of ['outsRecorded', 'BF', 'pitches', 'strikes', 'H', 'R', 'ER', 'BB', 'K', 'HBP', 'HR', 'WP']) {
        dst[k] += ps[k] || 0;
      }
    }

    for (const [pid, fp] of Object.entries(mySide.fairPlay || {})) {
      if (!fairPlay[pid]) {
        const pl = mySide.lineup.find(x => x.playerId === pid) || { number: '?', name: 'Player' };
        fairPlay[pid] = { playerId: pid, number: pl.number, name: pl.name, INFIELD: 0, OUTFIELD: 0, BENCH: 0, positions: {} };
      }
      const dst = fairPlay[pid];
      dst.INFIELD += fp.INFIELD || 0;
      dst.OUTFIELD += fp.OUTFIELD || 0;
      dst.BENCH += fp.BENCH || 0;
      for (const [pos, cnt] of Object.entries(fp.positions || {})) {
        dst.positions[pos] = (dst.positions[pos] || 0) + cnt;
      }
    }
  }

  const battingRows = Object.values(batting).map(b => {
    const tb = (b['1B'] || 0) + 2 * (b['2B'] || 0) + 3 * (b['3B'] || 0) + 4 * (b.HR || 0);
    const obpDen = b.AB + b.BB + b.HBP + b.SF;
    const avgVal = b.AB ? b.H / b.AB : 0;
    const obpVal = obpDen ? (b.H + b.BB + b.HBP) / obpDen : 0;
    const slgVal = b.AB ? tb / b.AB : 0;
    return {
      ...b,
      AVG: fmtRate(b.H, b.AB),
      OBP: fmtRate(b.H + b.BB + b.HBP, obpDen),
      SLG: fmtRate(tb, b.AB),
      OPS: fmtRate(obpVal + slgVal, 1),
      avgVal
    };
  });

  const pitchingRows = Object.values(pitching)
    .filter(p => p.APP > 0)
    .map(p => {
      const ipFloat = p.outsRecorded / 3;
      const era = ipFloat > 0 ? ((p.ER * eraInningsBase) / ipFloat).toFixed(2) : (p.ER > 0 ? 'INF' : '0.00');
      const whip = ipFloat > 0 ? ((p.BB + p.H) / ipFloat).toFixed(2) : '0.00';
      const strikePct = p.pitches > 0 ? Math.round((p.strikes / p.pitches) * 100) + '%' : '—';
      return {
        ...p,
        IP: formatIP(p.outsRecorded),
        ERA: era,
        WHIP: whip,
        strikePct
      };
    });

  return {
    record: `${wins}-${losses}${ties ? '-' + ties : ''}`,
    wins, losses, ties, runsFor, runsAgainst,
    gamesCount: teamGames.length,
    battingRows,
    pitchingRows,
    fairPlayRows: Object.values(fairPlay),
    eraInningsBase
  };
}

export function buildPitcherRestBoard(allGames, pitchRules, todayStr = localDateISO()) {
  // Latest appearance per pitcher across baseball games (or games with trackPitchLimits enabled)
  const latestByPitcher = new Map();

  // Sort chronological oldest -> newest so latest overwrites cleanly
  const chronological = [...allGames].sort((a, b) => (a.date || '').localeCompare(b.date || ''));

  for (const g of chronological) {
    if (g.sport !== 'baseball' && !g.rules?.trackPitchLimits) continue;
    const st = deriveGameState(g);
    for (const sideKey of ['away', 'home']) {
      const side = st[sideKey];
      const opp = st[sideKey === 'away' ? 'home' : 'away'];
      for (const pid of side.pitcherOrder || []) {
        const ps = side.pitcherStats[pid];
        if (!ps || ps.pitches === 0) continue;
        const status = computePitchStatus(ps.pitches, ps.age || 11, pitchRules, ps.officialPitchOverride);
        const eligibleDate = calculateEligibleReturnDate(g.date, status.restDays);
        const isEligibleToday = todayStr >= eligibleDate;
        latestByPitcher.set(`${side.teamId || side.name}_${pid}`, {
          pitcherId: pid,
          number: ps.number,
          name: ps.name,
          age: ps.age || 11,
          teamName: side.name,
          opponentName: opp.name,
          gameDate: g.date,
          actualPitches: ps.pitches,
          officialPitches: status.effectiveForRest,
          restDays: status.restDays,
          eligibleDate,
          isEligibleToday
        });
      }
    }
  }

  return Array.from(latestByPitcher.values()).sort((a, b) => b.eligibleDate.localeCompare(a.eligibleDate));
}

export function formatChatGameRecap(game, st = null) {
  const state = st || deriveGameState(game);
  const away = state.away;
  const home = state.home;
  const sportEmoji = game.sport === 'softball' ? '🥎' : '⚾';
  const statusTag = state.isOver ? 'FINAL' : `LIVE (${state.half === 'top' ? 'Top' : 'Bot'} ${state.inning})`;

  const lines = [
    `${sportEmoji} ${away.name} ${away.runs}, ${home.name} ${home.runs} — ${statusTag}`,
    `📍 ${game.date}${game.location ? ' • ' + game.location : ''}`,
    `R/H/E: ${away.shortName} ${away.runs}-${away.hits}-${away.errors} | ${home.shortName} ${home.runs}-${home.hits}-${home.errors}`,
    ''
  ];

  for (const side of [away, home]) {
    const standoutBatters = Object.values(side.batterStats)
      .filter(b => b.H > 0 || b.RBI > 0 || b.R > 0 || b.BB > 1)
      .sort((a, b) => (b.H * 3 + b.RBI * 2 + b.R) - (a.H * 3 + a.RBI * 2 + a.R))
      .slice(0, 5)
      .map(b => {
        const extras = [];
        if (b.HR) extras.push(b.HR > 1 ? `${b.HR} HR` : 'HR');
        if (b['3B']) extras.push(b['3B'] > 1 ? `${b['3B']} 3B` : '3B');
        if (b['2B']) extras.push(b['2B'] > 1 ? `${b['2B']} 2B` : '2B');
        if (b.RBI) extras.push(`${b.RBI} RBI`);
        if (b.R) extras.push(`${b.R} R`);
        if (b.SB) extras.push(`${b.SB} SB`);
        return `• #${b.number} ${b.name}: ${b.H}-for-${b.AB}${extras.length ? ' (' + extras.join(', ') + ')' : ''}`;
      });

    const pitchers = (side.pitcherOrder || [])
      .map(pid => side.pitcherStats[pid])
      .filter(p => p && (p.outsRecorded > 0 || p.pitches > 0))
      .map(p => `• #${p.number} ${p.name}: ${formatIP(p.outsRecorded)} IP, ${p.K} K, ${p.pitches} pitches (${p.strikes} S)`);

    if (standoutBatters.length || pitchers.length) {
      lines.push(`--- ${side.name} Highlights ---`);
      if (standoutBatters.length) lines.push(...standoutBatters);
      if (pitchers.length) {
        lines.push('Pitching:');
        lines.push(...pitchers);
      }
      lines.push('');
    }
  }

  return lines.join('\n').trim();
}
