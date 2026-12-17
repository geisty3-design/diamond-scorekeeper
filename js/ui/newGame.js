// New Game Setup Wizard: Youth, Fastpitch Softball, MiLB & MLB Presets + Universal DH & Bullpen Builder
import { getAllTeams, saveGame } from '../db.js';
import { RULE_PRESETS, POSITIONS } from '../constants.js';
import { createNewGameObject, localDateISO } from '../engine.js';
import { icon } from '../icons.js';

function esc(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export async function renderNewGame(container, ctx) {
  const allTeams = await getAllTeams();
  const defaultPreset = RULE_PRESETS.find(p => p.id === 'mlb-regular') || RULE_PRESETS[0];

  let state = {
    sport: 'baseball',
    presetId: defaultPreset.id,
    rules: structuredClone(defaultPreset.rules),
    date: localDateISO(),
    location: 'Ballpark',
    initialMode: 'pitch',
    awayTeamId: '',
    homeTeamId: '',
    awayCustomName: 'Visitors',
    homeCustomName: 'Home',
    awayStartingPitcherId: '',
    homeStartingPitcherId: '',
    awayLineup: [],
    homeLineup: []
  };

  function pickDefaultTeamsForPreset() {
    const matching = allTeams.filter(t => t.sport === state.sport);
    const isProPreset = Boolean(state.rules.proRules);
    const preferred = matching.filter(t => isProPreset ? Boolean(t.proLevel || t.mlbId) : !t.proLevel);
    const pool = preferred.length >= 2 ? preferred : matching;

    state.awayTeamId = pool[0]?.id || '__custom__';
    state.homeTeamId = pool[1]?.id || '__custom__';
    rebuildSideLineup('away');
    rebuildSideLineup('home');
  }

  function rebuildSideLineup(sideKey) {
    const teamId = sideKey === 'away' ? state.awayTeamId : state.homeTeamId;
    const team = allTeams.find(t => t.id === teamId);
    const maxFielders = state.rules.fourOutfielders ? 10 : 9;
    const isDHMode = state.rules.lineupMode === 'dh';
    const isContinuous = state.rules.lineupMode === 'continuous';
    const fieldPosWithoutP = POSITIONS.slice(1, maxFielders).map(p => p.code); // C..RF/[SF]
    const allPosCodes = POSITIONS.slice(0, maxFielders).map(p => p.code);

    let list = [];
    let spId = '';

    if (team && team.players?.length) {
      const pitchers = team.players.filter(p => p.primaryPos === 'P');
      const nonPitchers = team.players.filter(p => p.primaryPos !== 'P');

      if (isDHMode) {
        spId = pitchers[0]?.id || team.players[0]?.id || '';
        const usedPos = new Set();
        // Put non-pitchers first, then pitchers (for bench / Ohtani option)
        const ordered = [...nonPitchers, ...pitchers];
        let activeCount = 0;

        list = ordered.map(p => {
          const isStarterHitter = activeCount < 9 && p.primaryPos !== 'P';
          let pos = '';
          if (isStarterHitter) {
            activeCount++;
            if (p.primaryPos === 'DH' && !usedPos.has('DH')) {
              pos = 'DH';
              usedPos.add('DH');
            } else if (fieldPosWithoutP.includes(p.primaryPos) && !usedPos.has(p.primaryPos)) {
              pos = p.primaryPos;
              usedPos.add(pos);
            } else if (fieldPosWithoutP.includes(p.secondaryPos) && !usedPos.has(p.secondaryPos)) {
              pos = p.secondaryPos;
              usedPos.add(pos);
            }
          }
          return {
            active: isStarterHitter,
            playerId: p.id,
            number: p.number,
            name: p.name,
            age: p.age || 25,
            bats: p.bats || 'R',
            throws: p.throws || 'R',
            primaryPos: p.primaryPos || '',
            secondaryPos: p.secondaryPos || '',
            startPos: pos,
            isFlexOnly: false,
            isTwoWay: Boolean(p.isTwoWay)
          };
        });

        // If team had fewer than 9 non-pitchers, top up to 9 active batters
        for (const item of list) {
          if (activeCount >= 9) break;
          if (!item.active) {
            item.active = true;
            activeCount++;
          }
        }

        // Fill remaining open defensive positions C..RF + DH among the 9 active batters
        for (const code of [...fieldPosWithoutP, 'DH']) {
          if (!usedPos.has(code)) {
            const openStarter = list.find(x => x.active && !x.startPos);
            if (openStarter) {
              openStarter.startPos = code;
              usedPos.add(code);
            }
          }
        }
      } else {
        const usedPos = new Set();
        let activeCount = 0;
        list = team.players.map(p => {
          const isAct = isContinuous ? true : activeCount < (state.rules.lineupMode === 'dpflex' ? 10 : 9);
          if (isAct) activeCount++;
          let pos = '';
          if (isAct) {
            if (p.primaryPos && allPosCodes.includes(p.primaryPos) && !usedPos.has(p.primaryPos)) {
              pos = p.primaryPos;
              usedPos.add(pos);
            } else if (p.secondaryPos && allPosCodes.includes(p.secondaryPos) && !usedPos.has(p.secondaryPos)) {
              pos = p.secondaryPos;
              usedPos.add(pos);
            }
          }
          return {
            active: isAct,
            playerId: p.id,
            number: p.number,
            name: p.name,
            age: p.age || 11,
            bats: p.bats || 'R',
            throws: p.throws || 'R',
            primaryPos: p.primaryPos || '',
            secondaryPos: p.secondaryPos || '',
            startPos: pos,
            isFlexOnly: false
          };
        });
        for (const code of allPosCodes) {
          if (!usedPos.has(code)) {
            const openPl = list.find(x => x.active && !x.startPos);
            if (openPl) {
              openPl.startPos = code;
              usedPos.add(code);
            }
          }
        }
        spId = list.find(x => x.startPos === 'P')?.playerId || list[0]?.playerId || '';
      }
    } else {
      if (isDHMode) {
        const nineSlots = [...fieldPosWithoutP, 'DH'];
        list = nineSlots.map((code, idx) => ({
          active: true,
          playerId: `adhoc_${sideKey}_${idx + 1}`,
          number: String(idx + 1),
          name: `Batter ${idx + 1} (${code})`,
          age: 25,
          bats: 'R',
          throws: 'R',
          primaryPos: code,
          startPos: code,
          isFlexOnly: false
        }));
        const adhocSP = {
          active: false,
          playerId: `adhoc_${sideKey}_sp`,
          number: '35',
          name: 'Starting Pitcher',
          age: 26,
          bats: 'R',
          throws: 'R',
          primaryPos: 'P',
          startPos: '',
          isFlexOnly: false
        };
        list.push(adhocSP);
        spId = adhocSP.playerId;
      } else {
        list = allPosCodes.map((code, idx) => ({
          active: true,
          playerId: `adhoc_${sideKey}_${idx + 1}`,
          number: String(idx + 1),
          name: `Batter ${idx + 1} (${code})`,
          age: 11,
          bats: 'R',
          throws: 'R',
          primaryPos: code,
          startPos: code,
          isFlexOnly: false
        }));
        spId = list[0]?.playerId || '';
      }
    }

    if (sideKey === 'away') {
      state.awayLineup = list;
      state.awayStartingPitcherId = spId;
    } else {
      state.homeLineup = list;
      state.homeStartingPitcherId = spId;
    }
  }

  pickDefaultTeamsForPreset();

  function draw() {
    const sportPresets = RULE_PRESETS.filter(p => p.sport === state.sport);
    const sportTeams = allTeams.filter(t => t.sport === state.sport);
    const maxFielders = state.rules.fourOutfielders ? 10 : 9;
    const posCodes = POSITIONS.slice(0, maxFielders).map(p => p.code);

    container.innerHTML = `
      <div class="flex-row" style="justify-content: space-between; margin-bottom: 16px;">
        <div>
          <h1 class="page-title">New Game Setup</h1>
          <div class="muted" style="font-size: 0.86rem; font-weight: 600;">Choose MLB, MiLB, Youth Baseball, or Fastpitch Softball rules, set your lineup, and play ball.</div>
        </div>
        <div class="flex-row">
          <button class="btn btn-hit" id="goto-pro-sync-btn">${icon('stadium', 17)} Sync MLB/MiLB</button>
          <button class="btn btn-lg btn-primary" id="start-game-top-btn">${icon('play', 16)} Play Ball</button>
        </div>
      </div>

      <!-- Step 1: Sport, Preset & Game Info -->
      <div class="card" style="margin-bottom: 16px;">
        <div class="grid-3">
          <div class="form-group">
            <label class="form-label">Sport</label>
            <div class="mode-switcher" style="width: 100%;">
              <button type="button" class="mode-tab ${state.sport === 'baseball' ? 'active' : ''}" style="flex:1;" data-pick-sport="baseball">⚾ Baseball (MLB/MiLB/Youth)</button>
              <button type="button" class="mode-tab ${state.sport === 'softball' ? 'active' : ''}" style="flex:1;" data-pick-sport="softball">🥎 Fastpitch Softball</button>
            </div>
          </div>

          <div class="form-group">
            <label class="form-label">League / Division Rule Preset</label>
            <select class="select" id="ng-preset">
              ${sportPresets.map(pr => `<option value="${pr.id}" ${pr.id === state.presetId ? 'selected' : ''}>${esc(pr.name)}</option>`).join('')}
            </select>
          </div>

          <div class="form-group">
            <label class="form-label">Start in Scoring View (Switchable Anytime)</label>
            <select class="select" id="ng-mode">
              <option value="pitch" ${state.initialMode === 'pitch' ? 'selected' : ''}>Pitch-by-Pitch (Full Book &amp; Pitch Counts)</option>
              <option value="quick" ${state.initialMode === 'quick' ? 'selected' : ''}>Quick At-Bat Outcomes</option>
              <option value="booth" ${state.initialMode === 'booth' ? 'selected' : ''}>Booth / Stadium Scoreboard</option>
            </select>
          </div>
        </div>

        <div class="grid-3">
          <div class="form-group">
            <label class="form-label">Game Date</label>
            <input type="date" class="input" id="ng-date" value="${esc(state.date)}" />
          </div>
          <div class="form-group">
            <label class="form-label">Ballpark / Field</label>
            <input class="input" id="ng-loc" value="${esc(state.location)}" placeholder="Citizens Bank Park / Field 1" />
          </div>
          <div class="grid-2" style="gap: 8px;">
            <div class="form-group">
              <label class="form-label">Regulation Innings</label>
              <input type="number" class="input" id="ng-innings" min="3" max="9" value="${state.rules.innings}" />
            </div>
            <div class="form-group">
              <label class="form-label">Lineup Mode</label>
              <select class="select" id="ng-lineup-mode">
                <option value="dh" ${state.rules.lineupMode === 'dh' ? 'selected' : ''}>Universal DH (9 Batters + SP)</option>
                <option value="standard9" ${state.rules.lineupMode === 'standard9' ? 'selected' : ''}>Traditional 9 (Pitcher Bats)</option>
                <option value="continuous" ${state.rules.lineupMode === 'continuous' ? 'selected' : ''}>Continuous Youth Order</option>
                ${state.sport === 'softball' ? `<option value="dpflex" ${state.rules.lineupMode === 'dpflex' ? 'selected' : ''}>Softball DP / FLEX</option>` : ''}
              </select>
            </div>
          </div>
        </div>

        <!-- Pro MLB & MiLB Rule Controls -->
        ${state.sport === 'baseball' ? `
          <div style="padding: 12px; border-radius: 10px; background: var(--surface-alt); border: 1.5px solid var(--border); margin-bottom: 12px;">
            <div class="flex-row" style="justify-content: space-between; margin-bottom: 8px;">
              <strong style="font-size: 0.88rem;">🏟️ MLB &amp; MiLB Pro Rule Mechanics</strong>
              <label class="toggle-chip" style="padding: 4px 10px;">
                <input type="checkbox" data-rule-flag="proRules" ${state.rules.proRules ? 'checked' : ''} />
                Show Live Pro Bar (Clock, ABS, Visits, Disengagements)
              </label>
            </div>
            <div class="toggle-grid" style="margin-bottom: 10px;">
              <label class="toggle-chip">
                <input type="checkbox" data-rule-flag="threeBatterMinimum" ${state.rules.threeBatterMinimum ? 'checked' : ''} />
                3-Batter Minimum
              </label>
              <label class="toggle-chip">
                <input type="checkbox" data-rule-flag="autoIBBZeroPitches" ${state.rules.autoIBBZeroPitches ? 'checked' : ''} />
                0-Pitch Auto Int. Walk
              </label>
              <label class="toggle-chip">
                <input type="checkbox" id="chk-no-reentry" ${state.rules.allowReEntry === false ? 'checked' : ''} />
                No Re-Entry (Lock Burned Subs)
              </label>
              <label class="toggle-chip">
                <input type="checkbox" data-rule-flag="twoWayDH" ${state.rules.twoWayDH ? 'checked' : ''} />
                Ohtani Two-Way P/DH Rule
              </label>
            </div>
            <div class="grid-3">
              <div class="form-group" style="margin-bottom:0;">
                <label class="form-label">Disengagement Limit / PA (0=Off)</label>
                <input type="number" class="input" id="ng-diseng" min="0" max="5" value="${state.rules.disengagementLimit ?? 0}" />
              </div>
              <div class="form-group" style="margin-bottom:0;">
                <label class="form-label">Mound Visits / Game</label>
                <input type="number" class="input" id="ng-mvisits" min="0" max="12" value="${state.rules.moundVisitLimit ?? 0}" />
              </div>
              <div class="grid-2" style="gap: 8px;">
                <div class="form-group" style="margin-bottom:0;">
                  <label class="form-label">ABS Challenges</label>
                  <input type="number" class="input" id="ng-abs" min="0" max="5" value="${state.rules.absChallengeLimit ?? 0}" />
                </div>
                <div class="form-group" style="margin-bottom:0;">
                  <label class="form-label">Replay Reviews</label>
                  <input type="number" class="input" id="ng-replay" min="0" max="5" value="${state.rules.replayChallengeLimit ?? 0}" />
                </div>
              </div>
            </div>
          </div>
        ` : ''}

        <!-- General & Youth Toggles -->
        <div class="form-group" style="margin-bottom: 4px;">
          <label class="form-label">General &amp; Youth Division Toggles</label>
          <div class="toggle-grid">
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="tiebreakerRunnerOn2nd" ${state.rules.tiebreakerRunnerOn2nd ? 'checked' : ''} />
              Extra-Inning Runner on 2nd
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="droppedThirdStrike" ${state.rules.droppedThirdStrike ? 'checked' : ''} />
              Dropped 3rd Strike
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="infieldFly" ${state.rules.infieldFly ? 'checked' : ''} />
              Infield Fly Rule
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="allowSteals" ${state.rules.allowSteals ? 'checked' : ''} />
              Steals Allowed
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="allowWalks" ${state.rules.allowWalks ? 'checked' : ''} />
              Walks (4 Balls = BB)
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="trackPitchLimits" ${state.rules.trackPitchLimits ? 'checked' : ''} />
              Youth Pitch-Limit Alerts
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="fourOutfielders" ${state.rules.fourOutfielders ? 'checked' : ''} />
              10 Fielders (4 Outfielders)
            </label>
            <label class="toggle-chip">
              <input type="checkbox" data-rule-flag="coachPitch" ${state.rules.coachPitch ? 'checked' : ''} />
              Coach / Machine Pitch
            </label>
          </div>
        </div>
        ${!state.rules.proRules ? `
          <div class="grid-2" style="margin-top: 10px;">
            <div class="form-group" style="margin-bottom:0;">
              <label class="form-label">Run Cap / Inning (0 = None)</label>
              <input type="number" class="input" id="ng-runcap" min="0" max="15" value="${state.rules.runCapPerInning}" />
            </div>
            <label class="toggle-chip" style="align-self: end;">
              <input type="checkbox" data-rule-flag="uncappedFinalInning" ${state.rules.uncappedFinalInning ? 'checked' : ''} />
              Uncapped Final Inning
            </label>
          </div>
        ` : ''}
      </div>

      <!-- Step 2: Away & Home Lineups -->
      <div class="grid-2">
        ${renderLineupBuilderCard('away', 'Visitors (Bats Top)', sportTeams, posCodes, state)}
        ${renderLineupBuilderCard('home', 'Home (Bats Bottom)', sportTeams, posCodes, state)}
      </div>

      <div class="flex-row" style="justify-content: flex-end; margin-top: 18px;">
        <button class="btn btn-lg btn-primary" id="start-game-bottom-btn">${icon('play', 16)} Play Ball — Start Scoring</button>
      </div>
    `;

    container.querySelector('#goto-pro-sync-btn')?.addEventListener('click', () => {
      ctx.navigate('teams', { openProHub: true });
    });

    container.querySelectorAll('[data-pick-sport]').forEach(btn => {
      btn.addEventListener('click', () => {
        const sp = btn.dataset.pickSport;
        if (sp === state.sport) return;
        state.sport = sp;
        const firstPreset = RULE_PRESETS.find(p => p.sport === sp);
        state.presetId = firstPreset.id;
        state.rules = structuredClone(firstPreset.rules);
        pickDefaultTeamsForPreset();
        draw();
      });
    });

    container.querySelector('#ng-preset')?.addEventListener('change', (e) => {
      const pr = RULE_PRESETS.find(p => p.id === e.target.value);
      if (pr) {
        state.presetId = pr.id;
        state.rules = structuredClone(pr.rules);
        pickDefaultTeamsForPreset();
        draw();
      }
    });

    container.querySelector('#ng-lineup-mode')?.addEventListener('change', (e) => {
      state.rules.lineupMode = e.target.value;
      rebuildSideLineup('away');
      rebuildSideLineup('home');
      draw();
    });

    container.querySelector('#ng-mode')?.addEventListener('change', (e) => { state.initialMode = e.target.value; });
    container.querySelector('#ng-date')?.addEventListener('change', (e) => { state.date = e.target.value; });
    container.querySelector('#ng-loc')?.addEventListener('input', (e) => { state.location = e.target.value; });
    container.querySelector('#ng-innings')?.addEventListener('change', (e) => {
      state.rules.innings = Math.max(1, Number(e.target.value) || 9);
    });
    container.querySelector('#ng-runcap')?.addEventListener('change', (e) => {
      state.rules.runCapPerInning = Math.max(0, Number(e.target.value) || 0);
    });
    container.querySelector('#ng-diseng')?.addEventListener('change', (e) => {
      state.rules.disengagementLimit = Math.max(0, Number(e.target.value) || 0);
    });
    container.querySelector('#ng-mvisits')?.addEventListener('change', (e) => {
      state.rules.moundVisitLimit = Math.max(0, Number(e.target.value) || 0);
    });
    container.querySelector('#ng-abs')?.addEventListener('change', (e) => {
      state.rules.absChallengeLimit = Math.max(0, Number(e.target.value) || 0);
    });
    container.querySelector('#ng-replay')?.addEventListener('change', (e) => {
      state.rules.replayChallengeLimit = Math.max(0, Number(e.target.value) || 0);
    });

    container.querySelector('#chk-no-reentry')?.addEventListener('change', (e) => {
      state.rules.allowReEntry = !e.target.checked;
    });

    container.querySelectorAll('[data-rule-flag]').forEach(chk => {
      chk.addEventListener('change', () => {
        const flag = chk.dataset.ruleFlag;
        state.rules[flag] = chk.checked;
        if (flag === 'coachPitch' && chk.checked) state.rules.allowWalks = false;
        if (flag === 'proRules' && chk.checked && !state.rules.pitchClockEmptySec) {
          state.rules.pitchClockEmptySec = 15;
          state.rules.pitchClockRunnersSec = 18;
        }
        if (flag === 'fourOutfielders') {
          rebuildSideLineup('away');
          rebuildSideLineup('home');
        }
        draw();
      });
    });

    for (const sideKey of ['away', 'home']) {
      container.querySelector(`#pick-team-${sideKey}`)?.addEventListener('change', (e) => {
        if (sideKey === 'away') state.awayTeamId = e.target.value;
        else state.homeTeamId = e.target.value;
        rebuildSideLineup(sideKey);
        draw();
      });

      container.querySelector(`#pick-sp-${sideKey}`)?.addEventListener('change', (e) => {
        if (sideKey === 'away') state.awayStartingPitcherId = e.target.value;
        else state.homeStartingPitcherId = e.target.value;
      });

      container.querySelector(`#custom-name-${sideKey}`)?.addEventListener('input', (e) => {
        if (sideKey === 'away') state.awayCustomName = e.target.value;
        else state.homeCustomName = e.target.value;
      });

      const list = sideKey === 'away' ? state.awayLineup : state.homeLineup;

      container.querySelectorAll(`[data-toggle-pl="${sideKey}"]`).forEach(chk => {
        chk.addEventListener('change', () => {
          const idx = Number(chk.dataset.idx);
          list[idx].active = chk.checked;
          draw();
        });
      });

      container.querySelectorAll(`[data-pos-pl="${sideKey}"]`).forEach(sel => {
        sel.addEventListener('change', () => {
          const idx = Number(sel.dataset.idx);
          const newPos = sel.value;
          if (newPos && newPos !== 'EH') {
            list.forEach((item, j) => {
              if (j !== idx && item.startPos === newPos) item.startPos = '';
            });
          }
          list[idx].startPos = newPos;
          draw();
        });
      });

      container.querySelectorAll(`[data-flex-pl="${sideKey}"]`).forEach(chk => {
        chk.addEventListener('change', () => {
          const idx = Number(chk.dataset.idx);
          list.forEach((item, j) => { item.isFlexOnly = j === idx ? chk.checked : false; });
          draw();
        });
      });

      container.querySelectorAll(`[data-move-pl="${sideKey}"]`).forEach(btn => {
        btn.addEventListener('click', () => {
          const idx = Number(btn.dataset.idx);
          const dir = Number(btn.dataset.dir);
          const swapIdx = idx + dir;
          if (swapIdx < 0 || swapIdx >= list.length) return;
          const tmp = list[idx];
          list[idx] = list[swapIdx];
          list[swapIdx] = tmp;
          draw();
        });
      });
    }

    const startFn = async () => {
      const awayObj = compileSideForGame('away', state, allTeams);
      const homeObj = compileSideForGame('home', state, allTeams);
      if (!awayObj.lineup.length || !homeObj.lineup.length) {
        return ctx.toast('Each team needs active players in the batting order.', 'warn');
      }
      const game = createNewGameObject({
        sport: state.sport,
        presetId: state.presetId,
        rules: state.rules,
        date: state.date,
        location: state.location.trim(),
        awayTeam: awayObj,
        homeTeam: homeObj
      });
      await saveGame(game);
      ctx.toast('Play ball! Game created.');
      ctx.navigate('live-game', { gameId: game.id, mode: state.initialMode });
    };

    container.querySelector('#start-game-top-btn')?.addEventListener('click', startFn);
    container.querySelector('#start-game-bottom-btn')?.addEventListener('click', startFn);
  }

  draw();
}

function renderLineupBuilderCard(sideKey, title, sportTeams, posCodes, state) {
  const teamId = sideKey === 'away' ? state.awayTeamId : state.homeTeamId;
  const customName = sideKey === 'away' ? state.awayCustomName : state.homeCustomName;
  const lineup = sideKey === 'away' ? state.awayLineup : state.homeLineup;
  const spId = sideKey === 'away' ? state.awayStartingPitcherId : state.homeStartingPitcherId;
  const isDHMode = state.rules.lineupMode === 'dh';
  let orderNum = 0;

  // Put pitchers at top of SP selector
  const spCandidates = [...lineup].sort((a, b) => (a.primaryPos === 'P' ? -1 : 1) - (b.primaryPos === 'P' ? -1 : 1));
  const benchAndBullpenCount = lineup.filter(x => !x.active).length;

  return `
    <section class="card">
      <div class="card-header">
        <h2 class="card-title">${esc(title)}</h2>
        ${benchAndBullpenCount > 0 ? `<span class="badge badge-ok">+${benchAndBullpenCount} Bench / Bullpen Ready</span>` : ''}
      </div>

      <div class="form-group">
        <label class="form-label">Select Team</label>
        <select class="select" id="pick-team-${sideKey}">
          ${sportTeams.map(t => `<option value="${esc(t.id)}" ${t.id === teamId ? 'selected' : ''}>${t.proLevel ? `[${esc(t.proLevel)}] ` : ''}${esc(t.name)}</option>`).join('')}
          <option value="__custom__" ${teamId === '__custom__' ? 'selected' : ''}>+ Quick Ad-Hoc Opponent</option>
        </select>
      </div>

      ${teamId === '__custom__' ? `
        <div class="form-group">
          <label class="form-label">Opponent Name</label>
          <input class="input" id="custom-name-${sideKey}" value="${esc(customName)}" placeholder="Team Name" />
        </div>
      ` : ''}

      ${isDHMode ? `
        <div class="form-group" style="padding: 10px; border-radius: 9px; background: var(--primary-soft); border: 1.5px solid var(--primary);">
          <label class="form-label" style="color: var(--primary);">⚾ Starting Pitcher (Universal DH — Does not bat unless checked below)</label>
          <select class="select" id="pick-sp-${sideKey}">
            ${spCandidates.map(p => `<option value="${esc(p.playerId)}" ${p.playerId === spId ? 'selected' : ''}>#${esc(p.number)} ${esc(p.name)} (${esc(p.throws)}HP • ${esc(p.primaryPos || 'P')})</option>`).join('')}
          </select>
        </div>
      ` : ''}

      <div class="table-wrap" style="max-height: 440px; overflow-y: auto;">
        <table class="data-table">
          <thead>
            <tr>
              <th>Bat</th>
              <th>Ord</th>
              <th>Player</th>
              <th>Pos</th>
              ${state.rules.lineupMode === 'dpflex' ? '<th>FLEX</th>' : ''}
              <th>Move</th>
            </tr>
          </thead>
          <tbody>
            ${lineup.map((pl, idx) => {
              if (pl.active && !pl.isFlexOnly) orderNum += 1;
              const roleBadge = !pl.active
                ? (pl.playerId === spId ? '<span class="badge badge-baseball">SP</span>' : (pl.primaryPos === 'P' ? 'RP' : 'BN'))
                : (pl.isFlexOnly ? 'FLX' : orderNum);
              return `
                <tr style="${pl.active ? '' : 'opacity: 0.62; background: var(--surface-alt);'}">
                  <td><input type="checkbox" title="In starting batting order" data-toggle-pl="${sideKey}" data-idx="${idx}" ${pl.active ? 'checked' : ''} /></td>
                  <td><strong>${roleBadge}</strong></td>
                  <td><strong>#${esc(pl.number)} ${esc(pl.name)}</strong> <span class="muted">(${esc(pl.bats)}/${esc(pl.throws)} • ${esc(pl.primaryPos || 'UT')})</span></td>
                  <td>
                    ${pl.active ? `
                      <select class="select" style="min-height:32px; padding:3px 6px;" data-pos-pl="${sideKey}" data-idx="${idx}">
                        <option value="" ${!pl.startPos ? 'selected' : ''}>Bench / EH</option>
                        ${isDHMode ? `<option value="DH" ${pl.startPos === 'DH' ? 'selected' : ''}>DH</option>` : ''}
                        ${posCodes.filter(c => !isDHMode || c !== 'P' || state.rules.twoWayDH).map(c => `<option value="${c}" ${pl.startPos === c ? 'selected' : ''}>${c}</option>`).join('')}
                        ${state.rules.lineupMode === 'dpflex' ? `<option value="DP" ${pl.startPos === 'DP' ? 'selected' : ''}>DP</option>` : ''}
                      </select>
                    ` : `<span class="muted" style="font-size:0.78rem;">${pl.primaryPos === 'P' ? 'Bullpen' : 'Bench'}</span>`}
                  </td>
                  ${state.rules.lineupMode === 'dpflex' ? `
                    <td><input type="checkbox" title="Defense-only FLEX" data-flex-pl="${sideKey}" data-idx="${idx}" ${pl.isFlexOnly ? 'checked' : ''} /></td>
                  ` : ''}
                  <td>
                    <button type="button" class="btn btn-sm" data-move-pl="${sideKey}" data-idx="${idx}" data-dir="-1">↑</button>
                    <button type="button" class="btn btn-sm" data-move-pl="${sideKey}" data-idx="${idx}" data-dir="1">↓</button>
                  </td>
                </tr>
              `;
            }).join('')}
          </tbody>
        </table>
      </div>
    </section>
  `;
}

function compileSideForGame(sideKey, state, allTeams) {
  const teamId = sideKey === 'away' ? state.awayTeamId : state.homeTeamId;
  const savedTeam = allTeams.find(t => t.id === teamId);
  const fullPool = sideKey === 'away' ? state.awayLineup : state.homeLineup;
  const activeStarters = fullPool.filter(x => x.active);
  const spId = sideKey === 'away' ? state.awayStartingPitcherId : state.homeStartingPitcherId;

  const defense = {};
  for (const pl of activeStarters) {
    if (pl.startPos && pl.startPos !== 'DP' && pl.startPos !== 'EH' && pl.startPos !== 'DH') {
      defense[pl.startPos] = pl.playerId;
    }
  }
  if (state.rules.lineupMode === 'dh' && spId) {
    defense.P = spId;
  }

  if (savedTeam) {
    return {
      teamId: savedTeam.id,
      name: savedTeam.name,
      shortName: savedTeam.shortName,
      color: savedTeam.color,
      lineup: activeStarters,
      roster: fullPool,
      defense
    };
  }
  const cName = (sideKey === 'away' ? state.awayCustomName : state.homeCustomName).trim() || (sideKey === 'away' ? 'Visitors' : 'Home');
  return {
    teamId: null,
    name: cName,
    shortName: cName.slice(0, 7).toUpperCase(),
    color: sideKey === 'away' ? '#b91c1c' : '#1d4ed8',
    lineup: activeStarters,
    roster: fullPool,
    defense
  };
}
