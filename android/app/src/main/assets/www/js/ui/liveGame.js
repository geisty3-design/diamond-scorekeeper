// Live Game Workspace: Pitch-by-Pitch, Quick At-Bat, Booth Scoreboard & Full MLB/MiLB Pro Rule Controls
import { getGame, saveGame, getPitchRules, uid } from '../db.js';
import { POSITIONS, PLAY_OUTCOMES, HIT_LOCATIONS } from '../constants.js';
import {
  deriveGameState,
  findSidePlayer,
  getSmartRunnerDefaults,
  computePitchStatus,
  formatIP
} from '../engine.js';
import { icon } from '../icons.js';

function esc(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

const NOTATION_PRESETS = {
  GO: ['6-3', '4-3', '5-3', '1-3', '3U', '2-3'],
  FO: ['F8', 'F7', 'F9', 'F6', 'F4'],
  LO: ['L6', 'L4', 'L5', 'L3', 'L1', 'L8'],
  PO: ['P2', 'P3', 'P4', 'P5', 'P6', 'P1'],
  IFF: ['IFF F6', 'IFF F4', 'IFF F5', 'IFF F3'],
  DP: ['6-4-3 DP', '4-6-3 DP', '5-4-3 DP', '1-6-3 DP', '3-6-3 DP', 'L6-3 DP'],
  SAC: ['SAC 1-3', 'SAC 2-4', 'SAC 5-4', 'SAC 3-4'],
  SF: ['SF8', 'SF7', 'SF9'],
  ROE: ['E6', 'E5', 'E4', 'E3', 'E2', 'E1', 'E7', 'E8', 'E9'],
  FC: ['FC 6-4', 'FC 4-6', 'FC 5-4', 'FC 1-6', 'FC 6-5']
};

export async function renderLiveGame(container, ctx, params = {}) {
  let game = await getGame(params.gameId);
  if (!game) {
    container.innerHTML = `<div class="card"><p>Game not found.</p><button class="btn" id="back-home">Back to Games</button></div>`;
    container.querySelector('#back-home')?.addEventListener('click', () => ctx.navigate('home'));
    return;
  }

  const pitchRules = await getPitchRules();
  let mode = params.mode || 'pitch'; // 'pitch' | 'quick' | 'booth'
  let boothControlsOpen = true;
  let quickPitchAdd = 1;

  // Pitch clock timer state
  let clockTimerId = null;
  let clockSecLeft = null;

  function stopPitchClock() {
    if (clockTimerId) {
      clearInterval(clockTimerId);
      clockTimerId = null;
    }
    clockSecLeft = null;
  }

  const onExternalSync = async (msg) => {
    if (msg?.gameId === game.id) {
      game = await getGame(game.id);
      draw();
    }
  };
  ctx.setLiveSyncHandler(onExternalSync);

  async function pushEvent(ev) {
    stopPitchClock();
    game.events = [...(game.events || []), { ...ev, ts: Date.now() }];
    game.redoStack = [];
    const nextState = deriveGameState(game);
    game.status = nextState.isOver ? 'final' : 'live';
    await saveGame(game);
    ctx.broadcastGameUpdate(game.id);
    draw();
  }

  async function undoLast() {
    stopPitchClock();
    if (!game.events?.length) return;
    const popped = game.events[game.events.length - 1];
    game.events = game.events.slice(0, -1);
    game.redoStack = [...(game.redoStack || []), popped];
    const nextState = deriveGameState(game);
    game.status = nextState.isOver ? 'final' : 'live';
    await saveGame(game);
    ctx.broadcastGameUpdate(game.id);
    ctx.toast('Undid last action.');
    draw();
  }

  async function redoLast() {
    stopPitchClock();
    if (!game.redoStack?.length) return;
    const restored = game.redoStack[game.redoStack.length - 1];
    game.redoStack = game.redoStack.slice(0, -1);
    game.events = [...(game.events || []), restored];
    const nextState = deriveGameState(game);
    game.status = nextState.isOver ? 'final' : 'live';
    await saveGame(game);
    ctx.broadcastGameUpdate(game.id);
    ctx.toast('Redid action.');
    draw();
  }

  function startOrResetPitchClock(targetSeconds) {
    if (clockTimerId) {
      stopPitchClock();
      updateClockButtonText(targetSeconds);
      return;
    }
    clockSecLeft = targetSeconds;
    updateClockButtonText(targetSeconds);
    clockTimerId = setInterval(() => {
      clockSecLeft = Math.max(0, (clockSecLeft ?? 0) - 1);
      updateClockButtonText(targetSeconds);
      if (clockSecLeft <= 0) {
        clearInterval(clockTimerId);
        clockTimerId = null;
      }
    }, 1000);
  }

  function updateClockButtonText(defaultSec) {
    const btn = container.querySelector('#btn-pitch-clock');
    if (!btn) return;
    if (clockSecLeft === null) {
      btn.textContent = `⏱️ Start ${defaultSec}s Clock`;
      btn.className = 'btn btn-sm';
    } else if (clockSecLeft === 0) {
      btn.textContent = `🚨 0s EXPIRED (Tap Reset)`;
      btn.className = 'btn btn-sm btn-out';
    } else {
      btn.textContent = `⏱️ ${clockSecLeft}s (Tap Stop)`;
      btn.className = clockSecLeft <= 4 ? 'btn btn-sm btn-out' : 'btn btn-sm btn-strike';
    }
  }

  function draw() {
    const st = deriveGameState(game);
    ctx.syncLiveNotification?.(game, st);
    const pStats = st.currentPitcherStats;
    const pitchStatus = (pStats && st.rules.trackPitchLimits)
      ? computePitchStatus(pStats.pitches, st.currentPitcher?.age || 11, pitchRules, pStats.officialPitchOverride)
      : null;

    const inningsCols = [];
    for (let i = 1; i <= st.maxInning; i++) inningsCols.push(i);

    container.innerHTML = `
      <!-- Top Mode Switcher & Mistake-Proof Controls -->
      <div class="live-topbar no-print">
        <div class="mode-switcher" role="tablist" aria-label="Scoring Mode">
          <button class="mode-tab ${mode === 'pitch' ? 'active' : ''}" data-mode-switch="pitch">Pitch-by-Pitch</button>
          <button class="mode-tab ${mode === 'quick' ? 'active' : ''}" data-mode-switch="quick">Quick At-Bat</button>
          <button class="mode-tab ${mode === 'booth' ? 'active' : ''}" data-mode-switch="booth">Booth / Scoreboard</button>
        </div>

        <div class="flex-row">
          <button class="btn btn-sm" id="btn-undo" ${!game.events?.length ? 'disabled' : ''} title="Undo">${icon('undo', 15)} Undo</button>
          <button class="btn btn-sm" id="btn-redo" ${!game.redoStack?.length ? 'disabled' : ''} title="Redo">${icon('redo', 15)}</button>
          <button class="btn btn-sm" id="btn-def-sub">${icon('shield', 15)} ${st.rules.proRules ? 'Bullpen' : 'Defense'}</button>
          <button class="btn btn-sm" id="btn-bat-sub">${icon('users', 15)} ${st.rules.proRules ? 'Bench' : 'Subs'}</button>
          <button class="btn btn-sm" id="btn-override">${icon('tune', 15)} Situation</button>
          <button class="btn btn-sm" id="btn-open-book">${icon('book', 15)} Book</button>
          ${!st.isOver
            ? `<button class="btn btn-sm btn-out" id="btn-end-game">${icon('flag', 15)} Final</button>`
            : `<button class="btn btn-sm btn-ball" id="btn-reopen-game">${icon('undo', 15)} Reopen</button>`}
        </div>
      </div>

      ${st.isOver ? `
        <div class="card" style="margin-bottom: 12px; border-color: var(--ball); background: var(--ball-soft);">
          <div class="flex-row" style="justify-content: space-between;">
            <strong>🏁 GAME FINAL (${esc(st.endReason || 'Final')}) — ${esc(st.away.name)} ${st.away.runs}, ${esc(st.home.name)} ${st.home.runs}</strong>
            <button class="btn btn-sm btn-primary" id="banner-book-btn">📄 View Paper Scorebook &amp; Box Score</button>
          </div>
        </div>
      ` : ''}

      ${mode === 'booth'
        ? renderBoothScoreboard(game, st, inningsCols, pitchStatus, boothControlsOpen)
        : renderInteractiveScoringWorkspace(game, st, inningsCols, pitchStatus, mode, quickPitchAdd)}
    `;

    container.querySelectorAll('[data-mode-switch]').forEach(btn => {
      btn.addEventListener('click', () => {
        stopPitchClock();
        mode = btn.dataset.modeSwitch;
        draw();
      });
    });

    container.querySelector('#btn-undo')?.addEventListener('click', undoLast);
    container.querySelector('#btn-redo')?.addEventListener('click', redoLast);
    container.querySelector('#btn-open-book')?.addEventListener('click', () => {
      stopPitchClock();
      ctx.navigate('scorebook', { gameId: game.id });
    });
    container.querySelector('#banner-book-btn')?.addEventListener('click', () => {
      stopPitchClock();
      ctx.navigate('scorebook', { gameId: game.id });
    });

    container.querySelector('#btn-def-sub')?.addEventListener('click', () => openDefensiveSubModal(game, st, ctx, pushEvent));
    container.querySelector('#btn-change-pitcher')?.addEventListener('click', () => openDefensiveSubModal(game, st, ctx, pushEvent));
    container.querySelector('#btn-bat-sub')?.addEventListener('click', () => openLineupSubModal(game, st, ctx, pushEvent));
    container.querySelector('#btn-override')?.addEventListener('click', () => openOverrideModal(game, st, ctx, pushEvent));

    container.querySelector('#btn-end-game')?.addEventListener('click', () => {
      if (confirm('Mark this game as Final? (You can undo or reopen anytime.)')) {
        pushEvent({ type: 'END_GAME', reason: 'Final' });
      }
    });

    container.querySelector('#btn-reopen-game')?.addEventListener('click', async () => {
      if (game.events?.length && game.events[game.events.length - 1].type === 'END_GAME') {
        await undoLast();
      } else {
        game.status = 'live';
        await saveGame(game);
        draw();
      }
    });

    container.querySelector('#btn-lock-threshold')?.addEventListener('click', () => {
      if (!st.currentPitcher || !pStats) return;
      const defaultLock = pitchStatus?.currentTierMax && pitchStatus.currentTierMax < 900
        ? Math.min(pStats.pitches, pitchStatus.currentTierMax)
        : pStats.pitches;
      const val = prompt(
        `Lock official rest-tier pitch count for #${st.currentPitcher.number} ${st.currentPitcher.name} (Little League / Pitch Smart "Finish Current Batter" rule):`,
        String(defaultLock)
      );
      if (val === null) return;
      const num = Number(val);
      if (num > 0) {
        pushEvent({ type: 'FINISH_BATTER_LOCK', pitcherId: st.currentPitcher.playerId, lockedCount: num });
        ctx.toast(`Official threshold locked at ${num} pitches.`);
      }
    });

    if (mode === 'booth') {
      bindBoothEvents(container, game, ctx, pushEvent, () => {
        boothControlsOpen = !boothControlsOpen;
        draw();
      });
      return;
    }

    // Pro MLB / MiLB Rule Strip bindings
    const anyRunners = Boolean(st.bases[1] || st.bases[2] || st.bases[3]);
    const defaultClockSec = anyRunners ? (st.rules.pitchClockRunnersSec || 18) : (st.rules.pitchClockEmptySec || 15);
    container.querySelector('#btn-pitch-clock')?.addEventListener('click', () => {
      startOrResetPitchClock(defaultClockSec);
    });

    container.querySelector('#btn-clock-violation')?.addEventListener('click', () => {
      openClockViolationModal(st, ctx, pushEvent);
    });

    container.querySelector('#btn-disengage')?.addEventListener('click', () => {
      const limit = Number(st.rules.disengagementLimit) || 2;
      if (st.disengagements >= limit) {
        if (!confirm(`This is disengagement #${st.disengagements + 1} (limit ${limit}/PA). Enforce automatic MLB Disengagement Balk advancing runners?`)) return;
      }
      pushEvent({ type: 'DISENGAGEMENT' });
    });

    container.querySelector('#btn-mound-visit')?.addEventListener('click', () => {
      openMoundVisitModal(st, ctx, pushEvent);
    });

    container.querySelector('#btn-abs-challenge')?.addEventListener('click', () => {
      openABSChallengeModal(game, st, ctx, async () => {
        await saveGame(game);
        ctx.broadcastGameUpdate(game.id);
        draw();
      }, pushEvent);
    });

    container.querySelector('#btn-replay-challenge')?.addEventListener('click', () => {
      openReplayChallengeModal(st, ctx, pushEvent);
    });

    // Pitch-by-Pitch buttons
    container.querySelectorAll('[data-pitch-call]').forEach(btn => {
      btn.addEventListener('click', () => {
        const call = btn.dataset.pitchCall;
        if (call === 'HBP') {
          const def = getSmartRunnerDefaults('HBP', st.bases, st.outs);
          pushEvent({
            type: 'PLAY',
            code: 'HBP',
            notation: 'HBP',
            pitchesAdded: 1,
            strikesAdded: 0,
            batterTo: def.batterTo,
            batterOut: false,
            runnerMoves: def.moves
          });
        } else if (call === 'AUTO_IBB') {
          const def = getSmartRunnerDefaults('IBB', st.bases, st.outs);
          pushEvent({
            type: 'PLAY',
            code: 'IBB',
            notation: 'IBB',
            pitchesAdded: 0,
            strikesAdded: 0,
            batterTo: def.batterTo,
            batterOut: false,
            runnerMoves: def.moves
          });
        } else {
          pushEvent({ type: 'PITCH', call });
        }
      });
    });

    container.querySelectorAll('[data-quick-pitch-delta]').forEach(btn => {
      btn.addEventListener('click', () => {
        quickPitchAdd = Math.max(0, Math.min(12, quickPitchAdd + Number(btn.dataset.quickPitchDelta)));
        draw();
      });
    });

    container.querySelectorAll('[data-play-code]').forEach(btn => {
      btn.addEventListener('click', () => {
        const code = btn.dataset.playCode;
        openPlayConfirmModal({
          code,
          st,
          isQuickMode: mode === 'quick',
          quickPitchAdd,
          sport: game.sport,
          ctx,
          pushEvent
        });
      });
    });

    container.querySelectorAll('[data-base-click]').forEach(node => {
      node.addEventListener('click', () => {
        const bNum = Number(node.dataset.baseClick);
        if (st.bases[bNum]) {
          openRunnerActionModal(bNum, st, game, ctx, pushEvent);
        }
      });
    });

    container.querySelectorAll('[data-multi-runner]').forEach(btn => {
      btn.addEventListener('click', () => {
        const act = btn.dataset.multiRunner;
        openMultiRunnerAdvanceModal(act, st, game, ctx, pushEvent);
      });
    });
  }

  draw();
}

function renderScorestrip(st, inningsCols) {
  const capActive = st.rules.runCapPerInning > 0 && !(st.rules.uncappedFinalInning && st.inning >= st.regInnings);
  return `
    <div class="scorestrip">
      <div style="overflow-x: auto;">
        <table class="linescore-table">
          <thead>
            <tr>
              <th class="team-cell">TEAM</th>
              ${inningsCols.map(i => `<th>${i}</th>`).join('')}
              <th class="rhe-col">R</th>
              <th class="rhe-col">H</th>
              <th class="rhe-col">E</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td class="team-cell">${esc(st.away.shortName)}</td>
              ${inningsCols.map(i => `<td class="${!st.isOver && st.inning === i && st.half === 'top' ? 'active-half' : ''}">${st.away.inningRuns[i] ?? (i < st.inning || (i === st.inning && st.half === 'bottom') ? 0 : '·')}</td>`).join('')}
              <td class="rhe-col" style="color: #facc15; font-size: 1.05rem;">${st.away.runs}</td>
              <td class="rhe-col">${st.away.hits}</td>
              <td class="rhe-col">${st.away.errors}</td>
            </tr>
            <tr>
              <td class="team-cell">${esc(st.home.shortName)}</td>
              ${inningsCols.map(i => `<td class="${!st.isOver && st.inning === i && st.half === 'bottom' ? 'active-half' : ''}">${st.home.inningRuns[i] ?? (i < st.inning ? 0 : '·')}</td>`).join('')}
              <td class="rhe-col" style="color: #facc15; font-size: 1.05rem;">${st.home.runs}</td>
              <td class="rhe-col">${st.home.hits}</td>
              <td class="rhe-col">${st.home.errors}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="bso-cluster">
        <div class="inning-pill">${st.isOver ? 'FINAL' : `${st.half === 'top' ? '▲ TOP' : '▼ BOT'} ${st.inning}`}</div>
        <div class="lights-row">
          <span>B</span>
          ${[1, 2, 3].map(n => `<span class="led-dot ${st.balls >= n ? 'on-ball' : ''}"></span>`).join('')}
        </div>
        <div class="lights-row">
          <span>S</span>
          ${[1, 2].map(n => `<span class="led-dot ${st.strikes >= n ? 'on-strike' : ''}"></span>`).join('')}
        </div>
        <div class="lights-row">
          <span>O</span>
          ${[1, 2].map(n => `<span class="led-dot ${st.outs >= n ? 'on-out' : ''}"></span>`).join('')}
        </div>
        ${capActive ? `<span class="badge badge-warn">Inning Cap: ${st.halfRuns}/${st.rules.runCapPerInning}</span>` : ''}
      </div>
    </div>
  `;
}

function renderProRulesStrip(st) {
  const anyRunners = Boolean(st.bases[1] || st.bases[2] || st.bases[3]);
  const clockSec = anyRunners ? (st.rules.pitchClockRunnersSec || 18) : (st.rules.pitchClockEmptySec || 15);
  const disLimit = Number(st.rules.disengagementLimit) || 0;
  const disWarn = disLimit > 0 && st.disengagements >= disLimit;

  return `
    <div class="card card-tonal no-print" style="padding: 10px 14px; margin-bottom: 14px;">
      <div class="flex-row" style="justify-content: space-between;">
        <div class="flex-row">
          <span class="badge badge-baseball">Pro Rules</span>
          <button class="btn btn-sm" style="background: var(--surface);" id="btn-pitch-clock" ${st.isOver ? 'disabled' : ''}>${icon('clock', 15)} ${clockSec}s Clock</button>
          <button class="btn btn-sm" style="background: var(--surface);" id="btn-clock-violation" ${st.isOver ? 'disabled' : ''}>${icon('alert', 15)} Violation</button>
          ${disLimit > 0 ? `
            <button class="btn btn-sm ${disWarn ? 'btn-out' : ''}" style="${disWarn ? '' : 'background: var(--surface);'}" id="btn-disengage" ${!anyRunners || st.isOver ? 'disabled' : ''} title="Step-off or failed pickoff attempt">
              Disengage ${st.disengagements}/${disLimit}${disWarn ? ' (BALK)' : ''}
            </button>
          ` : ''}
        </div>

        <div class="flex-row">
          ${Number(st.rules.moundVisitLimit) > 0 ? `
            <button class="btn btn-sm" style="background: var(--surface);" id="btn-mound-visit" ${st.isOver ? 'disabled' : ''}>
              Visit (${esc(st.defense.shortName)} ${st.defense.moundVisitsLeft})
            </button>
          ` : ''}
          ${Number(st.rules.absChallengeLimit) > 0 ? `
            <button class="btn btn-sm btn-hit" id="btn-abs-challenge" ${st.isOver ? 'disabled' : ''}>
              ABS (${esc(st.away.shortName)} ${st.away.absChallengesLeft} · ${esc(st.home.shortName)} ${st.home.absChallengesLeft})
            </button>
          ` : ''}
          ${Number(st.rules.replayChallengeLimit) > 0 ? `
            <button class="btn btn-sm" style="background: var(--surface);" id="btn-replay-challenge" ${st.isOver ? 'disabled' : ''}>
              Replay (${esc(st.away.shortName)} ${st.away.replayChallengesLeft} · ${esc(st.home.shortName)} ${st.home.replayChallengesLeft})
            </button>
          ` : ''}
        </div>
      </div>
    </div>
  `;
}

function renderInteractiveScoringWorkspace(game, st, inningsCols, pitchStatus, mode, quickPitchAdd) {
  const batter = st.currentBatter;
  const bLine = batter ? st.offense.batterStats[batter.playerId] : null;
  const pitcher = st.currentPitcher;
  const pLine = st.currentPitcherStats;
  const anyRunners = Boolean(st.bases[1] || st.bases[2] || st.bases[3]);
  const tbm = st.threeBatterStatus;

  return `
    ${renderScorestrip(st, inningsCols)}
    ${st.rules.proRules ? renderProRulesStrip(st) : ''}

    <!-- Batter vs Pitcher Matchup + Pitch / 3-Batter Alert Banner -->
    <div class="matchup-bar">
      <div class="matchup-box">
        <div class="flex-row" style="flex-wrap: nowrap; gap: 12px;">
          <div class="jersey-avatar">${esc(batter?.number ?? '—')}</div>
          <div>
            <div class="matchup-role">At Bat • ${esc(st.offense.shortName)} (#${st.offense.batterIdx + 1})</div>
            <div class="matchup-name">${batter ? `${esc(batter.name)} <span class="muted" style="font-weight:700;">(${esc(batter.bats)}${batter.startPos ? ' · ' + esc(batter.startPos) : ''})</span>` : '—'}</div>
            <div class="matchup-sub">
              ${bLine ? `${bLine.H}-for-${bLine.AB}${bLine.RBI ? `, ${bLine.RBI} RBI` : ''}${bLine.BB ? `, ${bLine.BB} BB` : ''}` : ''}
              ${st.onDeckBatter ? ` • On Deck: #${esc(st.onDeckBatter.number)} ${esc(st.onDeckBatter.name)}` : ''}
            </div>
          </div>
        </div>
      </div>

      <div class="matchup-box">
        <div class="flex-row" style="flex-wrap: nowrap; gap: 12px;">
          <div class="jersey-avatar" style="background: var(--hit-soft); color: var(--hit);">${esc(pitcher?.number ?? 'P')}</div>
          <div>
            <div class="matchup-role">Pitching • ${esc(st.defense.shortName)}</div>
            <div class="matchup-name">${pitcher ? `${esc(pitcher.name)} <span class="muted" style="font-weight:700;">(${esc(pitcher.throws || 'R')}HP${st.rules.trackPitchLimits ? ' · Age ' + pitcher.age : ''})</span>` : 'Unassigned'}</div>
            <div class="matchup-sub">
              ${pLine ? `<strong>${pLine.pitches} P</strong> (${pLine.strikes} S) • ${formatIP(pLine.outsRecorded)} IP • ${pLine.K} K` : '0 P'}
              ${tbm ? ` • <span class="badge ${tbm.met ? 'badge-ok' : 'badge-warn'}">${tbm.met ? '3-BF Met' : `3-BF: ${tbm.bf}/3`}</span>` : ''}
              ${pitchStatus ? ` • <span class="badge badge-${pitchStatus.level}">${esc(pitchStatus.alertText)}</span>` : ''}
            </div>
          </div>
        </div>
        <div class="flex-row">
          ${pitchStatus ? `<button class="btn btn-sm" id="btn-lock-threshold" title="Finish-Current-Batter Threshold Lock">${icon('lock', 14)} Lock</button>` : ''}
          <button class="btn btn-sm" id="btn-change-pitcher">${st.rules.proRules ? 'Bullpen' : 'Swap'}</button>
        </div>
      </div>
    </div>

    <div class="scoring-grid">
      <!-- Left Column: Interactive Field Diamond & Play Log -->
      <div>
        <div class="diamond-card" style="margin-bottom: 12px;">
          ${renderDiamondSVG(st)}
          <div class="muted" style="font-size: 0.78rem; font-weight: 700; margin-top: 4px;">
            ${anyRunners ? 'Tap any yellow occupied base for Steal / CS / Pickoff / Pinch Runner' : 'Bases empty'}
          </div>
          ${anyRunners ? `
            <div class="flex-row" style="justify-content: center; margin-top: 8px;">
              ${st.rules.allowSteals !== false ? `<button class="btn btn-sm btn-hit" data-multi-runner="SB">+ Steal (SB)</button>` : ''}
              <button class="btn btn-sm" data-multi-runner="WP">Wild Pitch</button>
              <button class="btn btn-sm" data-multi-runner="PB">Passed Ball</button>
              <button class="btn btn-sm" data-multi-runner="BK">${game.sport === 'softball' ? 'Illegal Pitch' : 'Balk'}</button>
            </div>
          ` : ''}
        </div>

        <div class="card">
          <div class="card-header" style="margin-bottom: 8px;">
            <h3 class="card-title" style="font-size: 0.96rem;">Play-by-Play Log (${st.playLog.length})</h3>
          </div>
          <div class="play-log">
            ${st.playLog.length === 0
              ? `<div class="muted" style="font-size: 0.84rem; text-align: center; padding: 12px;">Ready for first pitch!</div>`
              : [...st.playLog].reverse().slice(0, 40).map(item => `
                <div class="play-log-item">
                  <span><strong>${item.half === 'top' ? '▲' : '▼'}${item.inning}</strong> ${esc(item.summary)}</span>
                </div>
              `).join('')}
          </div>
        </div>
      </div>

      <!-- Right Column: Pitch-by-Pitch OR Quick At-Bat Console -->
      <div class="card">
        ${mode === 'pitch' ? renderPitchByPitchPad(st) : renderQuickAtBatHeader(quickPitchAdd)}
        ${renderOutcomeButtonsGrid(st, mode)}
      </div>
    </div>
  `;
}

function renderPitchByPitchPad(st) {
  return `
    <div class="card-header" style="margin-bottom: 10px;">
      <h2 class="card-title">Pitch-by-Pitch Console</h2>
      <span class="badge badge-baseball">Count: ${st.balls} - ${st.strikes} • ${st.outs} Out</span>
    </div>

    <div class="pitch-pad">
      <button class="pitch-btn btn-ball" data-pitch-call="BALL" ${st.isOver ? 'disabled' : ''}>
        BALL
        <small>${st.balls === 3 && st.rules.allowWalks && !st.rules.coachPitch ? 'Ball 4 = Walk' : '+1 Ball'}</small>
      </button>
      <button class="pitch-btn btn-strike" data-pitch-call="CALLED_STRIKE" ${st.isOver ? 'disabled' : ''}>
        CALLED STRIKE
        <small>${st.strikes === 2 ? 'Strike 3 = ꓘ Out' : '+1 Strike'}</small>
      </button>
      <button class="pitch-btn btn-strike" data-pitch-call="SWINGING_STRIKE" ${st.isOver ? 'disabled' : ''}>
        SWING &amp; MISS
        <small>${st.strikes === 2 ? 'Strike 3 = K Out' : '+1 Strike'}</small>
      </button>
      <button class="pitch-btn" style="border-color: var(--border-strong); background: var(--surface-alt);" data-pitch-call="FOUL" ${st.isOver ? 'disabled' : ''}>
        FOUL BALL
        <small>${st.strikes < 2 ? '+1 Strike' : 'Holds at 2 Strikes'}</small>
      </button>
      <button class="pitch-btn btn-hit" data-pitch-call="HBP" ${st.isOver ? 'disabled' : ''}>
        HIT BY PITCH
        <small>Award 1st Base</small>
      </button>
      ${st.rules.autoIBBZeroPitches ? `
        <button class="pitch-btn btn-ball" data-pitch-call="AUTO_IBB" ${st.isOver ? 'disabled' : ''}>
          AUTO INT. WALK
          <small>0 Pitches Added</small>
        </button>
      ` : `
        <button class="pitch-btn btn-out" data-pitch-call="FOUL_BUNT" ${st.isOver ? 'disabled' : ''}>
          2-STR FOUL BUNT
          <small>Bunt Foul Strike</small>
        </button>
      `}
    </div>

    ${st.strikes === 2 && st.d3kEligible ? `
      <div style="margin-bottom: 10px; padding: 8px 10px; border-radius: 9px; background: var(--strike-soft); border: 1.5px solid var(--strike);" class="flex-row">
        <strong style="font-size: 0.84rem;">⚠️ 2 Strikes &amp; Dropped 3rd Strike Eligible:</strong>
        <button class="btn btn-sm btn-primary" data-play-code="D3K">Record D3K (Batter Safe)</button>
      </div>
    ` : ''}

    <div style="border-top: 1.5px solid var(--border); padding-top: 8px; margin-top: 4px;">
      <strong style="font-size: 0.88rem;">Ball In Play / Direct Outcome:</strong>
    </div>
  `;
}

function renderQuickAtBatHeader(quickPitchAdd) {
  return `
    <div class="card-header" style="margin-bottom: 8px;">
      <div>
        <h2 class="card-title">Quick At-Bat Mode</h2>
        <div class="muted" style="font-size: 0.8rem; font-weight: 600;">One-tap play outcomes for fast innings, coach pitch, or catching up.</div>
      </div>
      <div class="flex-row" style="background: var(--surface-alt); padding: 5px 9px; border-radius: 9px; border: 1px solid var(--border);">
        <span style="font-size: 0.78rem; font-weight: 800;">Add Pitches:</span>
        <button class="btn btn-sm" data-quick-pitch-delta="-1">−</button>
        <strong style="min-width: 18px; text-align: center;">${quickPitchAdd}</strong>
        <button class="btn btn-sm" data-quick-pitch-delta="1">+</button>
      </div>
    </div>
  `;
}

function renderOutcomeButtonsGrid(st, mode) {
  const disabled = st.isOver ? 'disabled' : '';
  return `
    <div class="outcome-section-label">Hits</div>
    <div class="outcome-grid">
      ${PLAY_OUTCOMES.hits.map(o => `
        <button class="btn btn-hit" data-play-code="${o.code}" ${disabled}><strong>${esc(o.short || o.code)}</strong>&nbsp;<small>${esc(o.label)}</small></button>
      `).join('')}
    </div>

    <div class="outcome-section-label">Outs &amp; Sacrifices</div>
    <div class="outcome-grid">
      ${PLAY_OUTCOMES.outs
        .filter(o => mode === 'quick' || !['K', 'KC'].includes(o.code))
        .filter(o => o.code !== 'IFF' || st.rules.infieldFly)
        .map(o => `
          <button class="btn btn-out" data-play-code="${o.code}" ${disabled}>${esc(o.label)}</button>
        `).join('')}
    </div>

    <div class="outcome-section-label">Walks, Errors &amp; Special</div>
    <div class="outcome-grid">
      ${PLAY_OUTCOMES.freePasses
        .filter(o => mode === 'quick' || o.code === 'IBB' || o.code === 'CI')
        .map(o => `<button class="btn btn-ball" data-play-code="${o.code}" ${disabled}>${esc(o.label)}</button>`).join('')}
      ${PLAY_OUTCOMES.reachedSpecial
        .filter(o => o.code !== 'D3K' || st.rules.droppedThirdStrike)
        .map(o => `<button class="btn btn-strike" data-play-code="${o.code}" ${disabled}>${esc(o.label)}</button>`).join('')}
    </div>
  `;
}

function renderDiamondSVG(st) {
  const getRunnerLabel = (bNum) => {
    const occ = st.bases[bNum];
    if (!occ) return '';
    const pl = findSidePlayer(st.offense, occ.playerId);
    if (!pl) return 'Runner';
    const lastName = pl.name.split(' ').slice(-1)[0];
    return `#${pl.number} ${lastName}`;
  };

  const getFielderTag = (posCode) => {
    const pid = st.defense.defense?.[posCode];
    const pl = findSidePlayer(st.defense, pid);
    return pl ? `${posCode} #${pl.number}` : posCode;
  };

  const fielderCoords = [
    { code: 'LF', x: 76, y: 92 },
    { code: 'CF', x: 180, y: 54 },
    { code: 'RF', x: 284, y: 92 },
    ...(st.rules.fourOutfielders ? [{ code: 'SF', x: 226, y: 74 }] : []),
    { code: 'SS', x: 132, y: 148 },
    { code: '2B', x: 228, y: 148 },
    { code: '3B', x: 100, y: 204 },
    { code: '1B', x: 260, y: 204 },
    { code: 'P', x: 180, y: 205 },
    { code: 'C', x: 180, y: 296 }
  ];

  return `
    <svg viewBox="0 0 360 325" class="diamond-svg" role="img" aria-label="Interactive Baseball and Softball Field">
      <path d="M180 278 L26 124 A218 218 0 0 1 334 124 Z" fill="#15803d" stroke="#166534" stroke-width="3" />
      <line x1="180" y1="278" x2="32" y2="130" stroke="#ffffff" stroke-width="2" opacity="0.85" />
      <line x1="180" y1="278" x2="328" y2="130" stroke="#ffffff" stroke-width="2" opacity="0.85" />
      <polygon points="180,126 256,202 180,278 104,202" fill="#c2834b" stroke="#a16207" stroke-width="2" />
      ${st.sport === 'softball'
        ? `<circle cx="180" cy="204" r="24" fill="none" stroke="#ffffff" stroke-width="2" stroke-dasharray="4 4" />`
        : `<polygon points="180,148 234,202 180,256 126,202" fill="#16a34a" />`}
      <circle cx="180" cy="204" r="10" fill="#c2834b" />
      <rect x="174" y="202" width="12" height="4" fill="#ffffff" />

      ${fielderCoords.map(f => `
        <g class="fielder-chip">
          <rect x="${f.x - 24}" y="${f.y - 10}" width="48" height="17" rx="8" fill="rgba(15,23,42,0.78)" stroke="#ffffff" stroke-width="1" />
          <text x="${f.x}" y="${f.y + 2}" text-anchor="middle">${esc(getFielderTag(f.code))}</text>
        </g>
      `).join('')}

      <g class="base-node ${st.bases[2] ? 'occupied' : ''}" data-base-click="2">
        <rect class="base-shape" x="169" y="115" width="22" height="22" transform="rotate(45 180 126)" />
        ${st.bases[2] ? `<text x="180" y="106" text-anchor="middle" class="runner-tag">${esc(getRunnerLabel(2))}</text>` : ''}
      </g>

      <g class="base-node ${st.bases[3] ? 'occupied' : ''}" data-base-click="3">
        <rect class="base-shape" x="93" y="191" width="22" height="22" transform="rotate(45 104 202)" />
        ${st.bases[3] ? `<text x="72" y="182" text-anchor="middle" class="runner-tag">${esc(getRunnerLabel(3))}</text>` : ''}
      </g>

      <g class="base-node ${st.bases[1] ? 'occupied' : ''}" data-base-click="1">
        <rect class="base-shape" x="245" y="191" width="22" height="22" transform="rotate(45 256 202)" />
        ${st.bases[1] ? `<text x="288" y="182" text-anchor="middle" class="runner-tag">${esc(getRunnerLabel(1))}</text>` : ''}
      </g>

      <polygon points="172,270 188,270 188,279 180,287 172,279" fill="#ffffff" stroke="#0f172a" stroke-width="2" />
    </svg>
  `;
}

function renderBoothScoreboard(game, st, inningsCols, pitchStatus, boothControlsOpen) {
  const batter = st.currentBatter;
  const pitcher = st.currentPitcher;
  const pLine = st.currentPitcherStats;

  return `
    <div class="stadium-board" id="stadium-board-el">
      <div class="stadium-header">
        <div>
          <span class="badge ${game.sport === 'softball' ? 'badge-softball' : 'badge-baseball'}">
            ${game.sport === 'softball' ? '🥎 SOFTBALL' : (st.rules.proRules ? '🏟️ PRO BASEBALL' : '⚾ BASEBALL')}
          </span>
          <strong style="margin-left: 8px; color: #94a3b8;">${esc(game.date)}${game.location ? ' • ' + esc(game.location) : ''}</strong>
        </div>
        <div class="flex-row no-print">
          ${!window.AndroidNative ? `<button class="btn btn-sm" id="booth-mirror-tab-btn" style="background:#1e293b; color:#fff; border-color:#475569;">🪟 Open Second Display Tab</button>` : ''}
          <button class="btn btn-sm" id="booth-fullscreen-btn" style="background:#1e293b; color:#fff; border-color:#475569;">⛶ Fullscreen</button>
          <button class="btn btn-sm" id="booth-toggle-ops-btn" style="background:#1e293b; color:#fff; border-color:#475569;">
            ${boothControlsOpen ? 'Hide Operator Pad' : 'Show Operator Pad'}
          </button>
        </div>
      </div>

      <div class="stadium-main-scores">
        <div>
          <div class="stadium-team-name">${esc(st.away.name)}</div>
          <div class="stadium-big-runs">${st.away.runs}</div>
          <div style="color: #94a3b8; font-weight: 800;">HITS: ${st.away.hits} &nbsp;•&nbsp; ERR: ${st.away.errors}</div>
        </div>

        <div class="stadium-bso-panel">
          <div style="font-size: 1.4rem; font-weight: 900; color: #facc15;">
            ${st.isOver ? 'FINAL' : `${st.half === 'top' ? '▲ TOP' : '▼ BOT'} ${st.inning}`}
          </div>
          <div class="lights-row" style="font-size: 1rem;">
            <span style="width: 56px; text-align:right;">BALL</span>
            ${[1, 2, 3].map(n => `<span class="led-dot ${st.balls >= n ? 'on-ball' : ''}"></span>`).join('')}
          </div>
          <div class="lights-row" style="font-size: 1rem;">
            <span style="width: 56px; text-align:right;">STRIKE</span>
            ${[1, 2].map(n => `<span class="led-dot ${st.strikes >= n ? 'on-strike' : ''}"></span>`).join('')}
          </div>
          <div class="lights-row" style="font-size: 1rem;">
            <span style="width: 56px; text-align:right;">OUT</span>
            ${[1, 2].map(n => `<span class="led-dot ${st.outs >= n ? 'on-out' : ''}"></span>`).join('')}
          </div>
          <svg width="74" height="54" viewBox="0 0 74 54" style="margin-top: 4px;">
            <rect x="30" y="6" width="14" height="14" transform="rotate(45 37 13)" fill="${st.bases[2] ? '#facc15' : '#1e293b'}" stroke="#94a3b8" stroke-width="2"/>
            <rect x="12" y="24" width="14" height="14" transform="rotate(45 19 31)" fill="${st.bases[3] ? '#facc15' : '#1e293b'}" stroke="#94a3b8" stroke-width="2"/>
            <rect x="48" y="24" width="14" height="14" transform="rotate(45 55 31)" fill="${st.bases[1] ? '#facc15' : '#1e293b'}" stroke="#94a3b8" stroke-width="2"/>
          </svg>
        </div>

        <div>
          <div class="stadium-team-name">${esc(st.home.name)}</div>
          <div class="stadium-big-runs">${st.home.runs}</div>
          <div style="color: #94a3b8; font-weight: 800;">HITS: ${st.home.hits} &nbsp;•&nbsp; ERR: ${st.home.errors}</div>
        </div>
      </div>

      <div style="overflow-x: auto; background: rgba(15,23,42,0.7); border-radius: 12px; padding: 10px; border: 1.5px solid #334155; margin-bottom: 16px;">
        <table class="linescore-table" style="font-size: 1.05rem;">
          <thead>
            <tr>
              <th class="team-cell">INNING</th>
              ${inningsCols.map(i => `<th>${i}</th>`).join('')}
              <th class="rhe-col">R</th>
              <th class="rhe-col">H</th>
              <th class="rhe-col">E</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td class="team-cell">${esc(st.away.shortName)}</td>
              ${inningsCols.map(i => `<td class="${!st.isOver && st.inning === i && st.half === 'top' ? 'active-half' : ''}">${st.away.inningRuns[i] ?? (i < st.inning || (i === st.inning && st.half === 'bottom') ? 0 : '·')}</td>`).join('')}
              <td class="rhe-col" style="color:#facc15;">${st.away.runs}</td>
              <td class="rhe-col">${st.away.hits}</td>
              <td class="rhe-col">${st.away.errors}</td>
            </tr>
            <tr>
              <td class="team-cell">${esc(st.home.shortName)}</td>
              ${inningsCols.map(i => `<td class="${!st.isOver && st.inning === i && st.half === 'bottom' ? 'active-half' : ''}">${st.home.inningRuns[i] ?? (i < st.inning ? 0 : '·')}</td>`).join('')}
              <td class="rhe-col" style="color:#facc15;">${st.home.runs}</td>
              <td class="rhe-col">${st.home.hits}</td>
              <td class="rhe-col">${st.home.errors}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="grid-2" style="background: rgba(15,23,42,0.65); border-radius: 12px; padding: 12px 16px; border: 1px solid #334155;">
        <div>
          <div style="font-size: 0.75rem; color: #94a3b8; font-weight: 800;">NOW BATTING (${esc(st.offense.shortName)})</div>
          <div style="font-size: 1.18rem; font-weight: 900;">${batter ? `#${esc(batter.number)} ${esc(batter.name)}` : '—'}</div>
        </div>
        <div>
          <div style="font-size: 0.75rem; color: #94a3b8; font-weight: 800;">PITCHING (${esc(st.defense.shortName)})</div>
          <div style="font-size: 1.18rem; font-weight: 900;">
            ${pitcher ? `#${esc(pitcher.number)} ${esc(pitcher.name)}` : '—'}
            <span style="font-size: 0.92rem; color: #facc15; margin-left: 8px;">${pLine ? `${pLine.pitches} Pitches` : ''}</span>
          </div>
        </div>
      </div>

      ${boothControlsOpen ? `
        <div class="no-print" style="margin-top: 18px; padding-top: 14px; border-top: 1.5px solid #334155;">
          <div style="font-size: 0.78rem; font-weight: 800; color: #94a3b8; margin-bottom: 8px; text-transform: uppercase;">
            Standalone Press-Box / Booth Quick Controls (Synced with Live Game)
          </div>
          <div class="flex-row">
            <button class="btn btn-ball" data-booth-op="BALL" data-delta="1">+ Ball</button>
            <button class="btn btn-strike" data-booth-op="STRIKE" data-delta="1">+ Strike</button>
            <button class="btn btn-out" data-booth-op="OUT" data-delta="1">+ Out</button>
            <button class="btn" style="background:#1e293b; color:#fff; border-color:#475569;" data-booth-op="RESET_COUNT" data-delta="0">Reset Count</button>
            <button class="btn btn-primary" data-booth-op="AWAY_RUN" data-delta="1">+1 ${esc(st.away.shortName)} Run</button>
            <button class="btn btn-primary" data-booth-op="HOME_RUN" data-delta="1">+1 ${esc(st.home.shortName)} Run</button>
            <button class="btn" style="background:#1e293b; color:#fff; border-color:#475569;" data-booth-op="AWAY_HIT" data-delta="1">+ ${esc(st.away.shortName)} Hit</button>
            <button class="btn" style="background:#1e293b; color:#fff; border-color:#475569;" data-booth-op="HOME_HIT" data-delta="1">+ ${esc(st.home.shortName)} Hit</button>
            <button class="btn" style="background:#1e293b; color:#fff; border-color:#475569;" data-booth-op="NEXT_HALF" data-delta="1">Next Half-Inning ▶</button>
          </div>
        </div>
      ` : ''}
    </div>
  `;
}

function bindBoothEvents(container, game, ctx, pushEvent, toggleOps) {
  container.querySelector('#booth-toggle-ops-btn')?.addEventListener('click', toggleOps);

  let androidImmersed = false;
  container.querySelector('#booth-fullscreen-btn')?.addEventListener('click', () => {
    if (window.AndroidNative?.setImmersiveFullscreen) {
      androidImmersed = !androidImmersed;
      window.AndroidNative.setImmersiveFullscreen(androidImmersed);
      return;
    }
    const el = container.querySelector('#stadium-board-el');
    if (!document.fullscreenElement) el?.requestFullscreen?.();
    else document.exitFullscreen?.();
  });

  container.querySelector('#booth-mirror-tab-btn')?.addEventListener('click', () => {
    const url = `${window.location.pathname}#live/${encodeURIComponent(game.id)}/booth`;
    window.open(url, '_blank');
  });

  container.querySelectorAll('[data-booth-op]').forEach(btn => {
    btn.addEventListener('click', () => {
      pushEvent({
        type: 'BOOTH_ADJUST',
        target: btn.dataset.boothOp,
        delta: Number(btn.dataset.delta || 1)
      });
    });
  });
}

function openClockViolationModal(st, ctx, pushEvent) {
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">⚠️ Pitch Clock Violation</h3>
      <button class="btn btn-sm" data-close-modal>Cancel</button>
    </div>
    <p class="muted" style="margin-top:0; font-size:0.85rem;">Awards an automatic Ball or Strike without adding a thrown pitch to the pitcher's pitch count.</p>
    <div class="grid-2">
      <button class="btn btn-lg btn-ball" id="viol-pitcher">Pitcher Violation (+Auto Ball)</button>
      <button class="btn btn-lg btn-strike" id="viol-batter">Batter Violation (+Auto Strike)</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#viol-pitcher')?.addEventListener('click', () => {
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'PITCH_CLOCK_VIOLATION', violator: 'pitcher' });
    });
    modalEl.querySelector('#viol-batter')?.addEventListener('click', () => {
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'PITCH_CLOCK_VIOLATION', violator: 'batter' });
    });
  });
}

function openMoundVisitModal(st, ctx, pushEvent) {
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">🗣️ Record Mound Visit</h3>
      <button class="btn btn-sm" data-close-modal>Cancel</button>
    </div>
    <div class="grid-2">
      <button class="btn btn-lg ${st.defenseKey === 'away' ? 'btn-primary' : ''}" id="mv-away">
        ${esc(st.away.name)} (${st.away.moundVisitsLeft} left)
      </button>
      <button class="btn btn-lg ${st.defenseKey === 'home' ? 'btn-primary' : ''}" id="mv-home">
        ${esc(st.home.name)} (${st.home.moundVisitsLeft} left)
      </button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#mv-away')?.addEventListener('click', () => {
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'MOUND_VISIT', side: 'away' });
    });
    modalEl.querySelector('#mv-home')?.addEventListener('click', () => {
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'MOUND_VISIT', side: 'home' });
    });
  });
}

function openABSChallengeModal(game, st, ctx, onMutatedAndSaved, pushEvent) {
  const lastEv = game.events?.length ? game.events[game.events.length - 1] : null;
  const canFlipLastPitch = lastEv?.type === 'PITCH' && ['BALL', 'CALLED_STRIKE'].includes(lastEv.call);
  const flipLabel = canFlipLastPitch
    ? (lastEv.call === 'BALL' ? 'Flip Ball → Called Strike' : 'Flip Called Strike → Ball')
    : 'Overturned (Retain Challenge)';

  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">🤖 ABS Ball / Strike Challenge</h3>
      <button class="btn btn-sm" data-close-modal>Cancel</button>
    </div>
    <div class="form-group">
      <label class="form-label">Challenging Team</label>
      <select class="select" id="abs-side">
        <option value="${st.offenseKey}">${esc(st.offense.name)} — Batter (${st.offense.absChallengesLeft} left)</option>
        <option value="${st.defenseKey}">${esc(st.defense.name)} — Pitcher/Catcher (${st.defense.absChallengesLeft} left)</option>
      </select>
    </div>
    <div class="grid-2">
      <button class="btn btn-lg btn-ball" id="abs-overturned">✓ OVERTURNED<br/><small>${esc(flipLabel)}</small></button>
      <button class="btn btn-lg btn-out" id="abs-upheld">✕ CALL UPHELD<br/><small>Lose 1 ABS Challenge</small></button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#abs-overturned')?.addEventListener('click', async () => {
      const side = modalEl.querySelector('#abs-side').value;
      ctx.closeModal();
      if (canFlipLastPitch) {
        lastEv.call = lastEv.call === 'BALL' ? 'CALLED_STRIKE' : 'BALL';
        game.events.push({ type: 'PRO_EVENT', action: 'ABS_CHALLENGE', side, overturned: true, ts: Date.now() });
        game.redoStack = [];
        await onMutatedAndSaved();
        ctx.toast('ABS Overturned! Pitch call flipped and challenge retained.');
      } else {
        pushEvent({ type: 'PRO_EVENT', action: 'ABS_CHALLENGE', side, overturned: true });
      }
    });

    modalEl.querySelector('#abs-upheld')?.addEventListener('click', () => {
      const side = modalEl.querySelector('#abs-side').value;
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'ABS_CHALLENGE', side, overturned: false });
    });
  });
}

function openReplayChallengeModal(st, ctx, pushEvent) {
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">📺 Manager Replay Review</h3>
      <button class="btn btn-sm" data-close-modal>Cancel</button>
    </div>
    <div class="form-group">
      <label class="form-label">Challenging Manager</label>
      <select class="select" id="rep-side">
        <option value="away">${esc(st.away.name)} (${st.away.replayChallengesLeft} left)</option>
        <option value="home">${esc(st.home.name)} (${st.home.replayChallengesLeft} left)</option>
      </select>
    </div>
    <div class="grid-2">
      <button class="btn btn-lg btn-ball" id="rep-overturned">✓ OVERTURNED (Keep Challenge)</button>
      <button class="btn btn-lg btn-out" id="rep-upheld">✕ CALL STANDS (-1 Challenge)</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#rep-overturned')?.addEventListener('click', () => {
      const side = modalEl.querySelector('#rep-side').value;
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'REPLAY_CHALLENGE', side, overturned: true });
    });
    modalEl.querySelector('#rep-upheld')?.addEventListener('click', () => {
      const side = modalEl.querySelector('#rep-side').value;
      ctx.closeModal();
      pushEvent({ type: 'PRO_EVENT', action: 'REPLAY_CHALLENGE', side, overturned: false });
    });
  });
}

function openPlayConfirmModal({ code, st, isQuickMode, quickPitchAdd, sport, ctx, pushEvent }) {
  const allOutcomes = [
    ...PLAY_OUTCOMES.hits,
    ...PLAY_OUTCOMES.freePasses,
    ...PLAY_OUTCOMES.outs,
    ...PLAY_OUTCOMES.reachedSpecial
  ];
  const meta = allOutcomes.find(o => o.code === code) || { code, label: code };
  const defaults = getSmartRunnerDefaults(code, st.bases, st.outs);
  const presets = NOTATION_PRESETS[code] || [];
  const defaultNotation = presets[0] || meta.short || code;
  const isZeroPitchIBB = code === 'IBB' && st.rules.autoIBBZeroPitches !== false;

  const basesEmpty = !st.bases[1] && !st.bases[2] && !st.bases[3];
  if (basesEmpty && ['HR', 'BB', 'IBB', 'HBP', 'K', 'KC'].includes(code)) {
    pushEvent({
      type: 'PLAY',
      code,
      notation: code === 'KC' ? 'ꓘ' : code,
      fromQuickMode: isQuickMode,
      pitchesAdded: isZeroPitchIBB ? 0 : (isQuickMode ? quickPitchAdd : 1),
      strikesAdded: isZeroPitchIBB ? 0 : (isQuickMode ? (['BB', 'IBB', 'HBP'].includes(code) ? 0 : Math.min(1, quickPitchAdd)) : (['BB', 'IBB', 'HBP'].includes(code) ? 0 : 1)),
      batterTo: defaults.batterTo,
      batterOut: defaults.batterOut,
      runnerMoves: []
    });
    return;
  }

  const occupiedRunners = [3, 2, 1]
    .filter(b => st.bases[b])
    .map(b => {
      const occ = st.bases[b];
      const pl = findSidePlayer(st.offense, occ.playerId) || { number: '?', name: 'Runner' };
      const defMv = defaults.moves.find(m => m.from === b) || { from: b, to: b, out: false };
      const defChoice = defMv.out ? 'OUT' : String(defMv.to);
      return { base: b, player: pl, defChoice };
    });

  const batterDefChoice = defaults.batterOut ? 'OUT' : String(defaults.batterTo);

  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">Record Play — ${esc(meta.label)} (${esc(st.currentBatter?.name || 'Batter')})</h3>
      <button class="btn btn-sm" data-close-modal>Cancel</button>
    </div>

    ${presets.length ? `
      <div class="form-group">
        <label class="form-label">Quick Scorebook Notation (tap to select)</label>
        <div class="flex-row">
          ${presets.map(pr => `<button type="button" class="btn btn-sm" data-pick-notation="${esc(pr)}">${esc(pr)}</button>`).join('')}
        </div>
      </div>
    ` : ''}

    <div class="grid-2">
      <div class="form-group">
        <label class="form-label">Scorebook Notation</label>
        <input class="input" id="play-notation" value="${esc(defaultNotation)}" />
      </div>
      <div class="form-group">
        <label class="form-label">Hit Zone / Direction (Optional)</label>
        <select class="select" id="play-location">
          <option value="">— Optional —</option>
          ${HIT_LOCATIONS.map(loc => `<option value="${loc.id}">${esc(loc.id)} (${esc(loc.label)})</option>`).join('')}
        </select>
      </div>
    </div>

    <h4 style="margin: 8px 0 6px; font-size: 0.9rem;">Confirm Runner &amp; Batter Destinations</h4>
    <div style="display: flex; flex-direction: column; gap: 8px; margin-bottom: 14px;">
      ${occupiedRunners.map(r => `
        <div class="flex-row" style="justify-content: space-between; padding: 8px 10px; background: var(--surface-alt); border-radius: 8px; border: 1px solid var(--border);">
          <span><strong>On ${r.base}B:</strong> #${esc(r.player.number)} ${esc(r.player.name)}</span>
          <select class="select" style="min-height: 34px;" data-runner-dest="${r.base}">
            ${r.base <= 1 ? `<option value="1" ${r.defChoice === '1' ? 'selected' : ''}>Stay at 1st</option>` : ''}
            ${r.base <= 2 ? `<option value="2" ${r.defChoice === '2' ? 'selected' : ''}>${r.base === 2 ? 'Stay at 2nd' : 'Advance to 2nd'}</option>` : ''}
            ${r.base <= 3 ? `<option value="3" ${r.defChoice === '3' ? 'selected' : ''}>${r.base === 3 ? 'Stay at 3rd' : 'Advance to 3rd'}</option>` : ''}
            <option value="4" ${r.defChoice === '4' ? 'selected' : ''}>🏠 Scored Run!</option>
            <option value="OUT" ${r.defChoice === 'OUT' ? 'selected' : ''}>❌ Out on Play</option>
          </select>
        </div>
      `).join('')}

      <div class="flex-row" style="justify-content: space-between; padding: 8px 10px; background: var(--primary-soft); border-radius: 8px; border: 1px solid var(--primary);">
        <span><strong>Batter:</strong> #${esc(st.currentBatter?.number)} ${esc(st.currentBatter?.name)}</span>
        <select class="select" style="min-height: 34px;" id="batter-dest-select">
          <option value="OUT" ${batterDefChoice === 'OUT' ? 'selected' : ''}>❌ Out</option>
          <option value="1" ${batterDefChoice === '1' ? 'selected' : ''}>Safe at 1st</option>
          <option value="2" ${batterDefChoice === '2' ? 'selected' : ''}>Safe at 2nd</option>
          <option value="3" ${batterDefChoice === '3' ? 'selected' : ''}>Safe at 3rd</option>
          <option value="4" ${batterDefChoice === '4' ? 'selected' : ''}>🏠 Scored (Home Run / Error)</option>
        </select>
      </div>
    </div>

    <div class="flex-row" style="justify-content: flex-end;">
      <button class="btn btn-lg btn-primary" id="confirm-play-submit">✓ Record Play</button>
    </div>
  `, (modalEl) => {
    const notationInput = modalEl.querySelector('#play-notation');
    modalEl.querySelectorAll('[data-pick-notation]').forEach(b => {
      b.addEventListener('click', () => {
        notationInput.value = b.dataset.pickNotation;
      });
    });

    modalEl.querySelector('#confirm-play-submit')?.addEventListener('click', () => {
      const bVal = modalEl.querySelector('#batter-dest-select').value;
      const batterOut = bVal === 'OUT';
      const batterTo = batterOut ? 0 : Number(bVal);

      const runnerMoves = occupiedRunners.map(r => {
        const val = modalEl.querySelector(`[data-runner-dest="${r.base}"]`).value;
        const isOut = val === 'OUT';
        const to = isOut ? r.base : Number(val);
        return {
          from: r.base,
          to,
          out: isOut,
          scored: to === 4,
          rbi: to === 4 && !['ROE', 'DP'].includes(code)
        };
      });

      ctx.closeModal();
      pushEvent({
        type: 'PLAY',
        code,
        notation: notationInput.value.trim() || code,
        location: modalEl.querySelector('#play-location').value,
        fromQuickMode: isQuickMode,
        pitchesAdded: isZeroPitchIBB ? 0 : (isQuickMode ? quickPitchAdd : 1),
        strikesAdded: isZeroPitchIBB ? 0 : (isQuickMode ? (['BB', 'IBB', 'HBP', 'CI'].includes(code) ? 0 : Math.min(1, quickPitchAdd)) : 1),
        batterTo,
        batterOut,
        runnerMoves
      });
    });
  });
}

function openRunnerActionModal(baseNum, st, game, ctx, pushEvent) {
  const occ = st.bases[baseNum];
  if (!occ) return;
  const pl = findSidePlayer(st.offense, occ.playerId) || { number: '?', name: 'Runner' };
  const nextBase = baseNum + 1;
  const nextLabel = nextBase === 4 ? 'Home (Score!)' : `${nextBase}B`;
  const nextOccupied = nextBase <= 3 && Boolean(st.bases[nextBase]);

  const onBaseIds = new Set([st.bases[1]?.playerId, st.bases[2]?.playerId, st.bases[3]?.playerId, st.currentBatter?.playerId].filter(Boolean));
  const activeLineupIds = new Set(st.offense.lineup.map(p => p.playerId));
  const burnedSet = new Set(st.offense.burnedIds || []);

  const eligibleCourtesy = st.offense.lineup.filter(p => !onBaseIds.has(p.playerId));
  const eligibleBenchPinchRunners = (st.offense.roster || []).filter(
    p => !activeLineupIds.has(p.playerId) && !burnedSet.has(p.playerId) && p.playerId !== st.offense.defense?.P
  );

  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">Runner on ${baseNum}B — #${esc(pl.number)} ${esc(pl.name)}</h3>
      <button class="btn btn-sm" data-close-modal>Close</button>
    </div>

    <div class="grid-2" style="margin-bottom: 12px;">
      <button class="btn btn-hit" id="rn-sb" ${nextOccupied || st.rules.allowSteals === false ? 'disabled' : ''}>
        🏃 Steal ${nextLabel} (SB)
      </button>
      <button class="btn btn-out" id="rn-cs">
        ❌ Caught Stealing (CS)
      </button>
      <button class="btn btn-out" id="rn-po">
        ❌ Picked Off (PO)
      </button>
      <button class="btn btn-ball" id="rn-wp" ${nextOccupied ? 'disabled' : ''}>
        Wild Pitch to ${nextLabel}
      </button>
      <button class="btn btn-ball" id="rn-pb" ${nextOccupied ? 'disabled' : ''}>
        Passed Ball to ${nextLabel}
      </button>
      <button class="btn btn-strike" id="rn-adv" ${nextOccupied ? 'disabled' : ''}>
        Advance to ${nextLabel} (Overthrow / Indiff.)
      </button>
    </div>

    ${eligibleBenchPinchRunners.length ? `
      <div style="border-top: 1.5px solid var(--border); padding-top: 10px; margin-bottom: 10px;">
        <label class="form-label">🏃 Pinch Runner from Bench (Replaces #${esc(pl.number)} ${esc(pl.name)} in lineup)</label>
        <div class="flex-row">
          <select class="select" id="pinch-runner-pick" style="flex: 1;">
            ${eligibleBenchPinchRunners.map(p => `<option value="${esc(p.playerId)}">#${esc(p.number)} ${esc(p.name)} (${esc(p.primaryPos || 'BN')})</option>`).join('')}
          </select>
          <button class="btn btn-primary" id="rn-pinch-btn">Sub Pinch Runner</button>
        </div>
      </div>
    ` : ''}

    ${st.rules.courtesyRunner && eligibleCourtesy.length ? `
      <div style="border-top: 1.5px solid var(--border); padding-top: 10px;">
        <label class="form-label">Courtesy Runner (Lineup Unchanged)</label>
        <div class="flex-row">
          <select class="select" id="courtesy-pick" style="flex: 1;">
            ${eligibleCourtesy.map(p => `<option value="${esc(p.playerId)}">#${esc(p.number)} ${esc(p.name)}</option>`).join('')}
          </select>
          <button class="btn" id="rn-courtesy-btn">Courtesy Runner</button>
        </div>
      </div>
    ` : ''}
  `, (modalEl) => {
    const singleMove = (action, out) => {
      ctx.closeModal();
      pushEvent({
        type: 'RUNNER_EVENT',
        action,
        moves: [{ from: baseNum, to: out ? baseNum : nextBase, out, scored: !out && nextBase === 4 }]
      });
    };

    modalEl.querySelector('#rn-sb')?.addEventListener('click', () => singleMove('SB', false));
    modalEl.querySelector('#rn-cs')?.addEventListener('click', () => singleMove('CS', true));
    modalEl.querySelector('#rn-po')?.addEventListener('click', () => singleMove('PO', true));
    modalEl.querySelector('#rn-wp')?.addEventListener('click', () => singleMove('WP', false));
    modalEl.querySelector('#rn-pb')?.addEventListener('click', () => singleMove('PB', false));
    modalEl.querySelector('#rn-adv')?.addEventListener('click', () => singleMove('ADV', false));

    modalEl.querySelector('#rn-pinch-btn')?.addEventListener('click', () => {
      const repId = modalEl.querySelector('#pinch-runner-pick').value;
      ctx.closeModal();
      pushEvent({
        type: 'RUNNER_EVENT',
        action: 'PINCH_RUNNER',
        base: baseNum,
        replacementPlayerId: repId
      });
    });

    modalEl.querySelector('#rn-courtesy-btn')?.addEventListener('click', () => {
      const repId = modalEl.querySelector('#courtesy-pick').value;
      ctx.closeModal();
      pushEvent({
        type: 'RUNNER_EVENT',
        action: 'COURTESY_RUNNER',
        base: baseNum,
        replacementPlayerId: repId
      });
    });
  });
}

function openMultiRunnerAdvanceModal(action, st, game, ctx, pushEvent) {
  const runners = [3, 2, 1].filter(b => st.bases[b]).map(b => {
    const pl = findSidePlayer(st.offense, st.bases[b].playerId) || { number: '?', name: 'Runner' };
    return { base: b, player: pl, next: b + 1 };
  });

  const titles = {
    SB: 'Stolen Base (Select Advancing Runners)',
    WP: 'Wild Pitch Advance',
    PB: 'Passed Ball Advance',
    BK: game.sport === 'softball' ? 'Illegal Pitch Advance' : 'Balk — Runners Advance 1 Base'
  };

  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">${esc(titles[action] || action)}</h3>
      <button class="btn btn-sm" data-close-modal>Cancel</button>
    </div>
    <div style="display:flex; flex-direction:column; gap:8px; margin-bottom:14px;">
      ${runners.map(r => `
        <label class="toggle-chip">
          <input type="checkbox" data-adv-runner="${r.base}" checked />
          On ${r.base}B: #${esc(r.player.number)} ${esc(r.player.name)} → ${r.next === 4 ? '🏠 Scores!' : r.next + 'B'}
        </label>
      `).join('')}
    </div>
    <div class="flex-row" style="justify-content:flex-end;">
      <button class="btn btn-primary" id="confirm-multi-adv">Apply Advance</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#confirm-multi-adv')?.addEventListener('click', () => {
      const moves = [];
      modalEl.querySelectorAll('[data-adv-runner]').forEach(chk => {
        if (chk.checked) {
          const b = Number(chk.dataset.advRunner);
          moves.push({ from: b, to: b + 1, out: false, scored: b + 1 === 4 });
        }
      });
      ctx.closeModal();
      if (moves.length) {
        pushEvent({ type: 'RUNNER_EVENT', action, moves });
      }
    });
  });
}

function openDefensiveSubModal(game, st, ctx, pushEvent) {
  let editSideKey = st.defenseKey;
  let allowBurnedOverride = false;

  function renderModalBody() {
    const side = st[editSideKey];
    const maxFielders = st.rules.fourOutfielders ? 10 : 9;
    const posCodes = POSITIONS.slice(0, maxFielders);
    const pool = side.roster?.length ? side.roster : side.lineup;
    const burnedSet = new Set(side.burnedIds || []);
    const burnedPitchers = new Set(side.burnedPitcherIds || []);
    const activeLineupIds = new Set(side.lineup.map(p => p.playerId));
    const tbmWarn = editSideKey === st.defenseKey && st.threeBatterStatus && !st.threeBatterStatus.met;

    ctx.openModal(`
      <div class="card-header">
        <h3 class="card-title">🛡️ ${st.rules.proRules ? 'Bullpen &amp; Defensive Alignment' : 'Defensive Positions &amp; Pitcher Swap'}</h3>
        <button class="btn btn-sm" data-close-modal>Close</button>
      </div>

      <div class="mode-switcher" style="margin-bottom: 10px; width: 100%;">
        <button class="mode-tab ${editSideKey === 'away' ? 'active' : ''}" style="flex:1;" data-def-side="away">${esc(st.away.name)}</button>
        <button class="mode-tab ${editSideKey === 'home' ? 'active' : ''}" style="flex:1;" data-def-side="home">${esc(st.home.name)}</button>
      </div>

      ${tbmWarn ? `
        <div style="margin-bottom: 10px; padding: 8px 11px; border-radius: 9px; background: var(--strike-soft); border: 1.5px solid var(--strike); font-size: 0.82rem; font-weight: 700;">
          ⚠️ <strong>3-Batter Minimum Active:</strong> Current pitcher has faced ${st.threeBatterStatus.bf} of 3 required batters this stint and hasn't finished a half-inning (injury/illness exception required in MLB/MiLB).
        </div>
      ` : ''}

      <div class="grid-2" style="margin-bottom: 12px;">
        ${posCodes.map(pos => {
          // Sort pitchers to top of P dropdown
          const sortedPool = pos.code === 'P'
            ? [...pool].sort((a, b) => (a.primaryPos === 'P' ? -1 : 1) - (b.primaryPos === 'P' ? -1 : 1))
            : pool;
          return `
            <div class="form-group" style="margin-bottom: 4px;">
              <label class="form-label">${pos.code} — ${esc(pos.name)}</label>
              <select class="select" data-def-pos="${pos.code}">
                <option value="">— Open —</option>
                ${sortedPool.map(p => {
                  const isCurrentHere = side.defense[pos.code] === p.playerId;
                  const isBurned = st.rules.allowReEntry === false && !isCurrentHere && (
                    pos.code === 'P' ? (burnedPitchers.has(p.playerId) || burnedSet.has(p.playerId)) : burnedSet.has(p.playerId)
                  );
                  const roleTag = isBurned
                    ? ' [EXITED]'
                    : (activeLineupIds.has(p.playerId) ? '' : (p.primaryPos === 'P' ? ' [BULLPEN]' : ' [BENCH]'));
                  const fp = side.fairPlay[p.playerId] || { INFIELD: 0, OUTFIELD: 0, BENCH: 0 };
                  const extraInfo = st.rules.proRules
                    ? `(${p.throws || 'R'}HP • ${p.primaryPos || 'UT'})${roleTag}`
                    : `(IF:${fp.INFIELD} OF:${fp.OUTFIELD} B:${fp.BENCH})`;
                  return `<option value="${esc(p.playerId)}" ${isCurrentHere ? 'selected' : ''} ${isBurned && !allowBurnedOverride ? 'disabled' : ''}>
                    #${esc(p.number)} ${esc(p.name)} ${esc(extraInfo)}
                  </option>`;
                }).join('')}
              </select>
            </div>
          `;
        }).join('')}
      </div>

      ${st.rules.allowReEntry === false ? `
        <label class="toggle-chip" style="margin-bottom: 12px; font-size: 0.8rem;">
          <input type="checkbox" id="chk-allow-burned" ${allowBurnedOverride ? 'checked' : ''} />
          Spring Training / Exhibition Override: Allow exited players to re-enter
        </label>
      ` : ''}

      <div class="flex-row" style="justify-content: flex-end;">
        <button class="btn btn-primary" id="save-def-sub">Apply Alignment / Pitcher Change</button>
      </div>
    `, (modalEl) => {
      modalEl.querySelectorAll('[data-def-side]').forEach(btn => {
        btn.addEventListener('click', () => {
          editSideKey = btn.dataset.defSide;
          renderModalBody();
        });
      });

      modalEl.querySelector('#chk-allow-burned')?.addEventListener('change', (e) => {
        allowBurnedOverride = e.target.checked;
        renderModalBody();
      });

      const selects = Array.from(modalEl.querySelectorAll('[data-def-pos]'));
      selects.forEach(sel => {
        sel.dataset.prev = sel.value;
        sel.addEventListener('change', () => {
          const newPid = sel.value;
          const oldPid = sel.dataset.prev;
          if (newPid) {
            const other = selects.find(s => s !== sel && s.value === newPid);
            if (other) {
              other.value = oldPid;
              other.dataset.prev = oldPid;
            }
          }
          sel.dataset.prev = newPid;
        });
      });

      modalEl.querySelector('#save-def-sub')?.addEventListener('click', () => {
        const nextDef = {};
        selects.forEach(s => {
          nextDef[s.dataset.defPos] = s.value || null;
        });
        const newPitcher = findSidePlayer(side, nextDef.P);
        const note = newPitcher && nextDef.P !== side.defense.P ? `Pitching change -> #${newPitcher.number} ${newPitcher.name}` : '';
        ctx.closeModal();
        pushEvent({ type: 'DEF_SUB', side: editSideKey, defense: nextDef, note });
      });
    });
  }

  renderModalBody();
}

function openLineupSubModal(game, st, ctx, pushEvent) {
  let sideKey = st.offenseKey;

  function drawModal() {
    const side = st[sideKey];
    const activeIds = new Set(side.lineup.map(p => p.playerId));
    const burnedSet = new Set(side.burnedIds || []);
    const benchPool = (side.roster || []).filter(p => !activeIds.has(p.playerId) && !burnedSet.has(p.playerId));
    const defaultMode = st.rules.lineupMode === 'continuous' && !benchPool.length ? 'add' : 'sub';

    ctx.openModal(`
      <div class="card-header">
        <h3 class="card-title">👥 ${st.rules.proRules ? 'Pinch-Hitter / Bench Substitution' : 'Batting Order Sub / Late Arrival'}</h3>
        <button class="btn btn-sm" data-close-modal>Close</button>
      </div>
      <div class="mode-switcher" style="margin-bottom: 12px; width: 100%;">
        <button class="mode-tab ${sideKey === 'away' ? 'active' : ''}" style="flex:1;" data-lsub-side="away">${esc(st.away.name)}</button>
        <button class="mode-tab ${sideKey === 'home' ? 'active' : ''}" style="flex:1;" data-lsub-side="home">${esc(st.home.name)}</button>
      </div>

      <div class="form-group">
        <label class="form-label">Action</label>
        <select class="select" id="lsub-mode">
          <option value="sub" ${defaultMode === 'sub' ? 'selected' : ''}>Pinch-Hitter / Substitute into Existing Batting Slot</option>
          <option value="add" ${defaultMode === 'add' ? 'selected' : ''}>Add Late-Arriving Player to Bottom of Continuous Order</option>
        </select>
      </div>

      <div class="form-group" id="lsub-slot-wrap" style="display: ${defaultMode === 'sub' ? 'block' : 'none'};">
        <label class="form-label">Replace Batting Slot</label>
        <select class="select" id="lsub-slot">
          ${side.lineup.map((p, i) => `<option value="${i}" ${i === side.batterIdx ? 'selected' : ''}>#${i + 1} in order — #${esc(p.number)} ${esc(p.name)} (${esc(p.startPos || 'BN')})</option>`).join('')}
        </select>
      </div>

      ${benchPool.length ? `
        <div class="form-group">
          <label class="form-label">Select Available Bench / Roster Player</label>
          <select class="select" id="lsub-bench-pick">
            ${benchPool.map(p => `<option value="${esc(p.playerId)}">#${esc(p.number)} ${esc(p.name)} (${esc(p.bats)}/${esc(p.throws)} • ${esc(p.primaryPos || 'BN')})</option>`).join('')}
            <option value="__custom__">+ Enter New / Unlisted Player Manually</option>
          </select>
        </div>
      ` : ''}

      <div id="lsub-custom-fields" style="display: ${benchPool.length ? 'none' : 'block'};">
        <div class="grid-3">
          <div class="form-group">
            <label class="form-label">Jersey #</label>
            <input class="input" id="lsub-num" placeholder="15" />
          </div>
          <div class="form-group">
            <label class="form-label">Player Name</label>
            <input class="input" id="lsub-name" placeholder="First Last" />
          </div>
          <div class="form-group">
            <label class="form-label">Age</label>
            <input type="number" class="input" id="lsub-age" value="25" />
          </div>
        </div>
      </div>

      <div class="flex-row" style="justify-content:flex-end;">
        <button class="btn btn-primary" id="lsub-apply">Save Substitution</button>
      </div>
    `, (modalEl) => {
      modalEl.querySelectorAll('[data-lsub-side]').forEach(btn => {
        btn.addEventListener('click', () => {
          sideKey = btn.dataset.lsubSide;
          drawModal();
        });
      });

      const modeSel = modalEl.querySelector('#lsub-mode');
      const slotWrap = modalEl.querySelector('#lsub-slot-wrap');
      modeSel?.addEventListener('change', () => {
        slotWrap.style.display = modeSel.value === 'sub' ? 'block' : 'none';
      });

      const benchPick = modalEl.querySelector('#lsub-bench-pick');
      const customWrap = modalEl.querySelector('#lsub-custom-fields');
      benchPick?.addEventListener('change', () => {
        customWrap.style.display = benchPick.value === '__custom__' ? 'block' : 'none';
      });

      modalEl.querySelector('#lsub-apply')?.addEventListener('click', () => {
        let chosenPlayer = null;
        if (benchPick && benchPick.value !== '__custom__') {
          chosenPlayer = benchPool.find(p => p.playerId === benchPick.value);
        } else {
          const name = modalEl.querySelector('#lsub-name').value.trim();
          if (!name) return ctx.toast('Enter player name.', 'warn');
          chosenPlayer = {
            playerId: uid('pl'),
            number: modalEl.querySelector('#lsub-num').value.trim() || '0',
            name,
            age: Number(modalEl.querySelector('#lsub-age').value) || 25
          };
        }
        if (!chosenPlayer) return;

        ctx.closeModal();
        pushEvent({
          type: 'LINEUP_ADD_OR_SUB',
          side: sideKey,
          mode: modeSel.value,
          slotIdx: Number(modalEl.querySelector('#lsub-slot')?.value) || 0,
          player: chosenPlayer
        });
      });
    });
  }

  drawModal();
}

function openOverrideModal(game, st, ctx, pushEvent) {
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">⚙️ Manual Situation Override &amp; Half-Inning Control</h3>
      <button class="btn btn-sm" data-close-modal>Close</button>
    </div>
    <p class="muted" style="margin-top: 0; font-size: 0.83rem;">
      Fix an overturned umpire ruling, place a runner manually, skip to a batter, or end a half-inning early. Everything stays undoable.
    </p>

    <div style="margin-bottom: 14px; padding: 10px; border-radius: 9px; background: var(--surface-alt); border: 1px solid var(--border);" class="flex-row">
      <strong>Quick Half-Inning End:</strong>
      <span class="spacer"></span>
      <button class="btn btn-sm btn-out" id="ov-end-half">End ${st.half === 'top' ? 'Top' : 'Bottom'} ${st.inning} Now ▶</button>
    </div>

    <div class="grid-3">
      <div class="form-group">
        <label class="form-label">Balls (0–3)</label>
        <input type="number" class="input" id="ov-balls" min="0" max="3" value="${st.balls}" />
      </div>
      <div class="form-group">
        <label class="form-label">Strikes (0–2)</label>
        <input type="number" class="input" id="ov-strikes" min="0" max="2" value="${st.strikes}" />
      </div>
      <div class="form-group">
        <label class="form-label">Outs (0–2)</label>
        <input type="number" class="input" id="ov-outs" min="0" max="2" value="${st.outs}" />
      </div>
    </div>

    <div class="form-group">
      <label class="form-label">Current Batter (${esc(st.offense.shortName)})</label>
      <select class="select" id="ov-batter">
        ${st.offense.lineup.map((p, idx) => `<option value="${idx}" ${idx === st.offense.batterIdx ? 'selected' : ''}>#${idx + 1} in order — #${esc(p.number)} ${esc(p.name)}</option>`).join('')}
      </select>
    </div>

    <div class="grid-3">
      ${[1, 2, 3].map(b => `
        <div class="form-group">
          <label class="form-label">Runner on ${b}B</label>
          <select class="select" id="ov-base-${b}">
            <option value="">— Empty —</option>
            ${st.offense.lineup.map(p => `<option value="${esc(p.playerId)}" ${st.bases[b]?.playerId === p.playerId ? 'selected' : ''}>#${esc(p.number)} ${esc(p.name)}</option>`).join('')}
          </select>
        </div>
      `).join('')}
    </div>

    <div class="grid-2">
      <div class="form-group">
        <label class="form-label">${esc(st.away.shortName)} Score Adjust (+/-)</label>
        <input type="number" class="input" id="ov-away-delta" value="0" />
      </div>
      <div class="form-group">
        <label class="form-label">${esc(st.home.shortName)} Score Adjust (+/-)</label>
        <input type="number" class="input" id="ov-home-delta" value="0" />
      </div>
    </div>

    <div class="flex-row" style="justify-content: flex-end;">
      <button class="btn btn-primary" id="ov-apply">Apply Override</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#ov-end-half')?.addEventListener('click', () => {
      ctx.closeModal();
      pushEvent({ type: 'END_HALF', reason: 'Manual / Time Cap' });
    });

    modalEl.querySelector('#ov-apply')?.addEventListener('click', () => {
      ctx.closeModal();
      pushEvent({
        type: 'MANUAL_OVERRIDE',
        balls: Number(modalEl.querySelector('#ov-balls').value) || 0,
        strikes: Number(modalEl.querySelector('#ov-strikes').value) || 0,
        outs: Number(modalEl.querySelector('#ov-outs').value) || 0,
        batterIdx: Number(modalEl.querySelector('#ov-batter').value) || 0,
        bases: {
          1: modalEl.querySelector('#ov-base-1').value || null,
          2: modalEl.querySelector('#ov-base-2').value || null,
          3: modalEl.querySelector('#ov-base-3').value || null
        },
        awayRunsDelta: Number(modalEl.querySelector('#ov-away-delta').value) || 0,
        homeRunsDelta: Number(modalEl.querySelector('#ov-home-delta').value) || 0
      });
    });
  });
}
