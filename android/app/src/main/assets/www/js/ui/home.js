// Home Dashboard — Android 17 / Material 3 Expressive Live Game Cards, Pitch Rest Tracker & Backup
import {
  getAllGames,
  getAllTeams,
  deleteGame,
  getPitchRules,
  savePitchRules,
  exportBackupJSON,
  importBackupJSON
} from '../db.js';
import { DEFAULT_PITCH_RULES } from '../constants.js';
import { deriveGameState } from '../engine.js';
import { buildPitcherRestBoard, formatChatGameRecap } from '../stats.js';
import { icon } from '../icons.js';

function esc(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export async function renderHome(container, ctx) {
  const [games, teams, pitchRules] = await Promise.all([
    getAllGames(),
    getAllTeams(),
    getPitchRules()
  ]);

  const restRows = buildPitcherRestBoard(games, pitchRules);

  container.innerHTML = `
    <!-- Material 3 Expressive Hero Card -->
    <div class="card" style="margin-bottom: 18px; background: linear-gradient(135deg, var(--primary-soft) 0%, var(--surface) 68%); border: none;">
      <div class="flex-row" style="justify-content: space-between; gap: 16px;">
        <div style="max-width: 620px;">
          <div class="badge badge-baseball" style="margin-bottom: 8px;">${icon('baseball', 14)} Baseball • Softball • MLB &amp; MiLB</div>
          <h1 class="page-title" style="margin-bottom: 6px;">Game Day Scorebook</h1>
          <div class="muted" style="font-size: 0.9rem; font-weight: 600; line-height: 1.4;">
            Switch seamlessly between Pitch-by-Pitch, Quick At-Bat, and Stadium Scoreboard—100% offline ready.
          </div>
        </div>
        <div class="flex-row">
          <button class="btn btn-lg btn-primary" id="hero-new-game-btn">${icon('plus', 20)} Score New Game</button>
          <button class="btn" id="hero-teams-btn">${icon('users', 18)} Teams (${teams.length})</button>
        </div>
      </div>
    </div>

    <div class="grid-2" style="margin-bottom: 18px;">
      <!-- Google Sports-Style Live & Recent Games Feed -->
      <section class="card">
        <div class="card-header">
          <h2 class="card-title">Games (${games.length})</h2>
          <button class="btn btn-sm btn-primary" id="card-new-game-btn">${icon('plus', 16)} New Game</button>
        </div>
        ${games.length === 0 ? `
          <div style="padding: 28px 16px; text-align: center; background: var(--surface-alt); border-radius: 20px;" class="muted">
            <p style="margin: 0 0 8px; font-weight: 800; color: var(--text);">No games scored yet</p>
            <p style="margin: 0; font-size: 0.85rem; line-height: 1.45;">MLB, MiLB, 11U Baseball, and 12U Fastpitch rosters are preloaded so you can jump straight into a game or build your own club.</p>
          </div>
        ` : `
          <div style="display: flex; flex-direction: column; gap: 12px;">
            ${games.map(g => {
              const st = deriveGameState(g);
              const isFinal = st.isOver || g.status === 'final';
              const sportBadge = g.sport === 'softball'
                ? `<span class="badge badge-softball">Softball</span>`
                : `<span class="badge badge-baseball">${st.rules.proRules ? 'Pro Baseball' : 'Baseball'}</span>`;
              const statusBadge = isFinal
                ? '<span class="badge badge-ok">Final</span>'
                : `<span class="badge badge-warn">${st.half === 'top' ? 'Top' : 'Bot'} ${st.inning} • ${st.outs} Out</span>`;
              return `
                <div class="game-list-card">
                  <div class="flex-row" style="justify-content: space-between; margin-bottom: 10px;">
                    <div class="flex-row">
                      ${sportBadge}
                      ${statusBadge}
                    </div>
                    <span class="muted" style="font-size: 0.78rem; font-weight: 700;">${esc(g.date)}${g.location ? ' • ' + esc(g.location) : ''}</span>
                  </div>

                  <!-- Google Sports Matchup Rows -->
                  <div style="display: flex; flex-direction: column; gap: 6px; margin-bottom: 12px;">
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                      <span style="font-weight: 800; font-size: 1.02rem;">${esc(st.away.name)}</span>
                      <span style="font-weight: 900; font-size: 1.28rem;">${st.away.runs}</span>
                    </div>
                    <div style="display: flex; justify-content: space-between; align-items: center;">
                      <span style="font-weight: 800; font-size: 1.02rem;">${esc(st.home.name)}</span>
                      <span style="font-weight: 900; font-size: 1.28rem;">${st.home.runs}</span>
                    </div>
                  </div>

                  <div class="flex-row" style="justify-content: space-between;">
                    <div class="flex-row">
                      <button class="btn btn-sm btn-primary" data-open-game="${esc(g.id)}" data-mode="pitch">${icon('play', 14)} ${isFinal ? 'Open' : 'Resume'}</button>
                      <button class="btn btn-sm" style="background: var(--surface);" data-open-game="${esc(g.id)}" data-mode="booth">${icon('scoreboard', 15)} Booth</button>
                      <button class="btn btn-sm" style="background: var(--surface);" data-scorebook-game="${esc(g.id)}">${icon('book', 15)} Book</button>
                      <button class="btn btn-sm" style="background: var(--surface);" data-recap-game="${esc(g.id)}">${icon('share', 15)} Recap</button>
                    </div>
                    <button class="m3-icon-btn" style="width:34px; height:34px; background: var(--out-soft); color: var(--out);" data-delete-game="${esc(g.id)}" title="Delete Game">${icon('trash', 15)}</button>
                  </div>
                </div>
              `;
            }).join('')}
          </div>
        `}
      </section>

      <!-- Pitcher Rest-Day & Season Backup Card -->
      <section class="card">
        <div class="card-header">
          <h2 class="card-title">Pitcher Rest &amp; Eligibility</h2>
          <button class="btn btn-sm" id="edit-pitch-rules-btn">${icon('tune', 15)} Pitch Table</button>
        </div>
        <p class="muted" style="margin: 0 0 12px; font-size: 0.83rem; font-weight: 600; line-height: 1.4;">
          Automatic calendar rest-day tracking from Little League / Pitch Smart tiers (including Finish-Batter threshold locks).
        </p>
        ${restRows.length === 0 ? `
          <div style="padding: 22px 14px; text-align: center; background: var(--surface-alt); border-radius: 20px;" class="muted">
            Pitchers from scored youth baseball games appear here with pitch counts, rest tiers, and next eligible dates.
          </div>
        ` : `
          <div class="table-wrap">
            <table class="data-table">
              <thead>
                <tr>
                  <th>Pitcher</th>
                  <th>Team</th>
                  <th class="num">Pitches</th>
                  <th class="num">Rest</th>
                  <th>Status</th>
                </tr>
              </thead>
              <tbody>
                ${restRows.map(r => `
                  <tr>
                    <td>
                      <strong>#${esc(r.number)} ${esc(r.name)}</strong><br/>
                      <small class="muted">Age ${r.age} • ${esc(r.gameDate)}</small>
                    </td>
                    <td>${esc(r.teamName)}</td>
                    <td class="num"><strong>${r.actualPitches}</strong>${r.officialPitches !== r.actualPitches ? ` <span class="badge badge-ok">${r.officialPitches}</span>` : ''}</td>
                    <td class="num">${r.restDays}d</td>
                    <td>
                      ${r.isEligibleToday
                        ? '<span class="badge badge-ok">Eligible</span>'
                        : `<span class="badge badge-warn">${esc(r.eligibleDate)}</span>`}
                    </td>
                  </tr>
                `).join('')}
              </tbody>
            </table>
          </div>
        `}

        <div style="margin-top: 18px; padding: 14px 16px; border-radius: 20px; background: var(--surface-alt);">
          <div class="flex-row" style="justify-content: space-between;">
            <div>
              <strong style="font-size: 0.9rem;">Offline Season Backup</strong>
              <div class="muted" style="font-size: 0.78rem; margin-top: 2px;">Save or restore all teams, rosters, games, and stats.</div>
            </div>
            <div class="flex-row">
              <button class="btn btn-sm" style="background: var(--surface);" id="export-backup-btn">${icon('download', 15)} Export</button>
              <label class="btn btn-sm" style="background: var(--surface); cursor: pointer;">
                ${icon('upload', 15)} Import
                <input type="file" id="import-backup-input" accept=".json,application/json" style="display: none;" />
              </label>
            </div>
          </div>
        </div>
      </section>
    </div>
  `;

  container.querySelector('#hero-new-game-btn')?.addEventListener('click', () => ctx.navigate('new-game'));
  container.querySelector('#card-new-game-btn')?.addEventListener('click', () => ctx.navigate('new-game'));
  container.querySelector('#hero-teams-btn')?.addEventListener('click', () => ctx.navigate('teams'));

  container.querySelectorAll('[data-open-game]').forEach(btn => {
    btn.addEventListener('click', () => {
      ctx.navigate('live-game', { gameId: btn.dataset.openGame, mode: btn.dataset.mode || 'pitch' });
    });
  });

  container.querySelectorAll('[data-scorebook-game]').forEach(btn => {
    btn.addEventListener('click', () => {
      ctx.navigate('scorebook', { gameId: btn.dataset.scorebookGame });
    });
  });

  container.querySelectorAll('[data-recap-game]').forEach(btn => {
    btn.addEventListener('click', async () => {
      const g = games.find(x => x.id === btn.dataset.recapGame);
      if (!g) return;
      const text = formatChatGameRecap(g);
      ctx.openModal(`
        <div class="card-header">
          <h3 class="card-title">Game Recap</h3>
          <button class="btn btn-sm" data-close-modal>${icon('close', 15)}</button>
        </div>
        <textarea class="input" id="recap-textarea" rows="12" style="width: 100%; font-family: inherit; line-height: 1.45;">${esc(text)}</textarea>
        <div class="flex-row" style="margin-top: 14px; justify-content: flex-end;">
          ${window.AndroidNative ? `<button class="btn btn-hit" id="share-recap-native">${icon('share', 16)} Share to BAND / Apps</button>` : ''}
          <button class="btn btn-primary" id="copy-recap-now">${icon('copy', 16)} Copy Recap</button>
        </div>
      `, (modalEl) => {
        modalEl.querySelector('#share-recap-native')?.addEventListener('click', () => {
          const val = modalEl.querySelector('#recap-textarea').value;
          window.AndroidNative?.shareText?.('Game Recap', val);
        });
        modalEl.querySelector('#copy-recap-now')?.addEventListener('click', async () => {
          const val = modalEl.querySelector('#recap-textarea').value;
          if (window.AndroidNative?.copyToClipboard) {
            window.AndroidNative.copyToClipboard(val);
          } else {
            await navigator.clipboard.writeText(val);
          }
          ctx.haptic?.('confirm');
          ctx.toast('Recap copied! Ready to paste into BAND or texts.');
          ctx.closeModal();
        });
      });
    });
  });

  container.querySelectorAll('[data-delete-game]').forEach(btn => {
    btn.addEventListener('click', async () => {
      if (!confirm('Delete this game and remove it from season stats?')) return;
      await deleteGame(btn.dataset.deleteGame);
      ctx.toast('Game deleted.');
      renderHome(container, ctx);
    });
  });

  container.querySelector('#export-backup-btn')?.addEventListener('click', async () => {
    const json = await exportBackupJSON();
    const filename = `diamond-scorekeeper-backup-${new Date().toISOString().slice(0, 10)}.json`;
    if (window.AndroidNative?.saveJsonBackup) {
      window.AndroidNative.saveJsonBackup(filename, json);
      return;
    }
    const blob = new Blob([json], { type: 'application/json' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
    ctx.toast('Backup downloaded.');
  });

  container.querySelector('#import-backup-input')?.addEventListener('change', async (e) => {
    const file = e.target.files?.[0];
    if (!file) return;
    try {
      const text = await file.text();
      const res = await importBackupJSON(text);
      ctx.haptic?.('confirm');
      ctx.toast(`Imported ${res.teams} teams and ${res.games} games!`);
      renderHome(container, ctx);
    } catch (err) {
      ctx.toast(err.message || 'Import failed', 'danger');
    }
  });

  container.querySelector('#edit-pitch-rules-btn')?.addEventListener('click', () => {
    openPitchRulesModal(pitchRules, ctx, () => renderHome(container, ctx));
  });
}

function openPitchRulesModal(pitchRules, ctx, onSaved) {
  const tiers = pitchRules.restTiers || DEFAULT_PITCH_RULES.restTiers;
  const ageMaxes = pitchRules.ageMaxes || DEFAULT_PITCH_RULES.ageMaxes;

  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">Baseball Pitch-Count &amp; Rest Table</h3>
      <button class="btn btn-sm" data-close-modal>${icon('close', 15)}</button>
    </div>
    <p class="muted" style="margin-top:0; font-size:0.84rem;">Defaults match standard Little League / Pitch Smart youth rules.</p>
    <h4 style="margin: 10px 0 6px; font-size: 0.9rem;">Rest-Day Tiers</h4>
    <div class="table-wrap" style="margin-bottom: 12px;">
      <table class="data-table">
        <thead><tr><th>Min Pitches</th><th>Max Pitches</th><th>Calendar Rest Days</th></tr></thead>
        <tbody>
          ${tiers.map((t, i) => `
            <tr>
              <td><input type="number" class="input" style="width:84px;" data-tier-min="${i}" value="${t.min}" /></td>
              <td><input type="number" class="input" style="width:84px;" data-tier-max="${i}" value="${t.max}" /></td>
              <td><input type="number" class="input" style="width:84px;" data-tier-rest="${i}" value="${t.restDays}" /></td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    </div>
    <h4 style="margin: 10px 0 6px; font-size: 0.9rem;">Daily Max Pitches by League Age</h4>
    <div class="table-wrap" style="margin-bottom: 14px;">
      <table class="data-table">
        <thead><tr><th>Age Group</th><th>Daily Max Pitches</th></tr></thead>
        <tbody>
          ${ageMaxes.map((a, i) => `
            <tr>
              <td><strong>${esc(a.label)}</strong> (${a.minAge}–${a.maxAge})</td>
              <td><input type="number" class="input" style="width:94px;" data-age-max="${i}" value="${a.maxPitches}" /></td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    </div>
    <div class="flex-row" style="justify-content: space-between;">
      <button class="btn btn-sm" id="reset-pitch-defaults">Reset Defaults</button>
      <button class="btn btn-primary" id="save-pitch-table">${icon('check', 16)} Save Pitch Rules</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#reset-pitch-defaults')?.addEventListener('click', async () => {
      await savePitchRules(structuredClone(DEFAULT_PITCH_RULES));
      ctx.toast('Reset to standard Little League / Pitch Smart rules.');
      ctx.closeModal();
      onSaved();
    });
    modalEl.querySelector('#save-pitch-table')?.addEventListener('click', async () => {
      const updated = structuredClone(pitchRules);
      updated.restTiers = tiers.map((t, i) => ({
        ...t,
        min: Number(modalEl.querySelector(`[data-tier-min="${i}"]`).value) || 0,
        max: Number(modalEl.querySelector(`[data-tier-max="${i}"]`).value) || 999,
        restDays: Number(modalEl.querySelector(`[data-tier-rest="${i}"]`).value) || 0
      }));
      updated.ageMaxes = ageMaxes.map((a, i) => ({
        ...a,
        maxPitches: Number(modalEl.querySelector(`[data-age-max="${i}"]`).value) || 85
      }));
      await savePitchRules(updated);
      ctx.haptic?.('confirm');
      ctx.toast('Pitch-count table saved.');
      ctx.closeModal();
      onSaved();
    });
  });
}
