// Home Dashboard — Android 17 / Material 3 Expressive Live Game Cards, Pitch Rest Tracker & Backup
import {
  getAllGames,
  getAllTeams,
  deleteGame,
  getPitchRules,
  savePitchRules,
  getSetting,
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
  const [games, teams, pitchRules, vaultSummary] = await Promise.all([
    getAllGames(),
    getAllTeams(),
    getPitchRules(),
    getSetting('lastVaultSummary', null)
  ]);

  let selectedSeason = '';
  let importReplaceMode = false;

  const seasonTags = Array.from(new Set(
    games.map(g => (g.rules?.seasonTag || (g.date || '').slice(0, 4) || '').trim()).filter(Boolean)
  ));

  function drawHome() {
    const filteredGames = selectedSeason
      ? games.filter(g => (g.rules?.seasonTag || (g.date || '').slice(0, 4) || '').trim() === selectedSeason)
      : games;
    const restRows = buildPitcherRestBoard(filteredGames, pitchRules);

    container.innerHTML = `
    <!-- Material 3 Expressive Hero Card -->
    <div class="card no-print" style="margin-bottom: 18px; background: linear-gradient(135deg, var(--primary-soft) 0%, var(--surface) 68%); border: none;">
      <div class="flex-row" style="justify-content: space-between; gap: 16px;">
        <div style="max-width: 640px;">
          <div class="badge badge-baseball" style="margin-bottom: 8px;">${icon('baseball', 14)} Baseball • Softball • MLB &amp; MiLB • .dskbackup Studio</div>
          <h1 class="page-title" style="margin-bottom: 6px;">Game Day Scorebook &amp; Archive Studio</h1>
          <div class="muted" style="font-size: 0.9rem; font-weight: 600; line-height: 1.4;">
            Drop any Pixel 10 Pro XL <strong>.dskbackup</strong> vault below to browse multi-year archives and print wide-format press-box scorebooks.
          </div>
        </div>
        <div class="flex-row">
          <button class="btn btn-lg btn-primary" id="hero-new-game-btn">${icon('plus', 20)} Score New Game</button>
          <button class="btn" id="hero-teams-btn">${icon('users', 18)} Teams (${teams.length})</button>
        </div>
      </div>
    </div>

    <!-- Wave 10: Desktop .dskbackup Drag-and-Drop Vault Reader & Wide-Screen Binder Print Studio -->
    <section class="card no-print" id="vault-dropzone-card" style="margin-bottom: 18px; border: 2px dashed var(--primary); transition: background 0.15s ease;">
      <div class="flex-row" style="justify-content: space-between; gap: 14px; flex-wrap: wrap;">
        <div style="max-width: 640px;">
          <div class="flex-row" style="gap: 8px; margin-bottom: 4px;">
            <strong style="font-size: 1.02rem;">📦 Full-Vault .dskbackup Reader &amp; Wide-Screen Print Studio</strong>
            ${vaultSummary ? `<span class="badge badge-ok">Vault v${esc(vaultSummary.appVersion)} Loaded</span>` : ''}
          </div>
          <div class="muted" style="font-size: 0.83rem; line-height: 1.45;">
            Drag &amp; drop any <code>.dskbackup</code> or <code>.json</code> export from your Pixel right onto this card to load all clubs, multi-season scorebooks, and Pitch Smart logs.
            ${vaultSummary && (vaultSummary.passportCount || vaultSummary.meritCount || vaultSummary.practiceCount || vaultSummary.expenseCount) ? `
              <div style="margin-top: 6px; font-weight: 700; color: var(--text);">
                Preserved Android Vault Records: ${vaultSummary.passportCount} Passport Stamps • ${vaultSummary.practiceCount} Practice/Bullpen Logs • ${vaultSummary.meritCount} Merit/Clinic Logs • ${vaultSummary.expenseCount} Ledger Items
              </div>
            ` : ''}
          </div>
        </div>
        <div class="flex-row" style="flex-wrap: wrap;">
          <label class="flex-row" style="font-size: 0.78rem; font-weight: 700; cursor: pointer; margin-right: 4px;">
            <input type="checkbox" id="vault-replace-chk" ${importReplaceMode ? 'checked' : ''} />
            <span>Replace local archive</span>
          </label>
          <label class="btn btn-sm btn-primary" style="cursor: pointer;">
            ${icon('upload', 15)} Open .dskbackup / JSON
            <input type="file" id="import-backup-input" accept=".dskbackup,.json,application/json,application/octet-stream,*/*" style="display: none;" />
          </label>
          <button class="btn btn-sm" id="export-dskbackup-btn">${icon('download', 15)} Export .dskbackup</button>
          ${filteredGames.length > 0 ? `<button class="btn btn-sm" id="open-print-binder-btn">${icon('print', 15)} Wide Print (${filteredGames.length})</button>` : ''}
        </div>
      </div>
      ${seasonTags.length > 1 ? `
        <div class="flex-row" style="margin-top: 12px; gap: 6px; flex-wrap: wrap;">
          <span class="muted" style="font-size: 0.78rem; font-weight: 800;">Archive Season Filter:</span>
          <button class="btn btn-sm ${selectedSeason === '' ? 'btn-primary' : ''}" data-season-filter="">All Seasons (${games.length})</button>
          ${seasonTags.map(tag => `
            <button class="btn btn-sm ${selectedSeason === tag ? 'btn-primary' : ''}" data-season-filter="${esc(tag)}">${esc(tag)}</button>
          `).join('')}
        </div>
      ` : ''}
    </section>

    <div class="grid-2" style="margin-bottom: 18px;">
      <!-- Google Sports-Style Live & Recent Games Feed -->
      <section class="card">
        <div class="card-header">
          <h2 class="card-title">Games (${filteredGames.length})</h2>
          <button class="btn btn-sm btn-primary" id="card-new-game-btn">${icon('plus', 16)} New Game</button>
        </div>
        ${filteredGames.length === 0 ? `
          <div style="padding: 28px 16px; text-align: center; background: var(--surface-alt); border-radius: 20px;" class="muted">
            <p style="margin: 0 0 8px; font-weight: 800; color: var(--text);">No games scored yet</p>
            <p style="margin: 0; font-size: 0.85rem; line-height: 1.45;">Drop a <code>.dskbackup</code> archive onto the card above, or tap <strong>+ New Game</strong> to start scoring.</p>
          </div>
        ` : `
          <div style="display: flex; flex-direction: column; gap: 12px;">
            ${filteredGames.map(g => {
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
              <strong style="font-size: 0.9rem;">Offline Full-Vault Backup (.dskbackup)</strong>
              <div class="muted" style="font-size: 0.78rem; margin-top: 2px;">100% cross-compatible with Pixel 10 Pro XL &amp; Desktop Web Studio.</div>
            </div>
            <div class="flex-row">
              <button class="btn btn-sm" style="background: var(--surface);" id="export-backup-btn">${icon('download', 15)} Save .dskbackup</button>
            </div>
          </div>
        </div>
      </section>
    </div>
  `;

  async function handleVaultFileImport(file) {
    if (!file) return;
    try {
      const text = await file.text();
      const replaceAll = Boolean(container.querySelector('#vault-replace-chk')?.checked);
      const res = await importBackupJSON(text, { replaceAll });
      ctx.haptic?.('confirm');
      const seasonPart = res.seasons?.length ? ` (${res.seasons.join(', ')})` : '';
      ctx.toast(`Loaded ${res.teams} clubs & ${res.games} games${seasonPart}!`);
      renderHome(container, ctx);
    } catch (err) {
      ctx.toast(err.message || 'Vault import failed', 'danger');
    }
  }

  async function downloadDskVault() {
    const json = await exportBackupJSON();
    const filename = `DiamondScorekeeper_Vault_${new Date().toISOString().slice(0, 10)}.dskbackup`;
    if (window.AndroidNative?.saveJsonBackup) {
      window.AndroidNative.saveJsonBackup(filename, json);
      return;
    }
    const blob = new Blob([json], { type: 'application/octet-stream' });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = filename;
    a.click();
    URL.revokeObjectURL(url);
    ctx.toast('Full-Vault .dskbackup downloaded!');
  }

  const dropCard = container.querySelector('#vault-dropzone-card');
  if (dropCard) {
    dropCard.addEventListener('dragover', (ev) => {
      ev.preventDefault();
      dropCard.style.background = 'var(--primary-soft)';
    });
    dropCard.addEventListener('dragleave', () => {
      dropCard.style.background = '';
    });
    dropCard.addEventListener('drop', (ev) => {
      ev.preventDefault();
      dropCard.style.background = '';
      const f = ev.dataTransfer?.files?.[0];
      if (f) handleVaultFileImport(f);
    });
  }

  container.querySelector('#vault-replace-chk')?.addEventListener('change', (e) => {
    importReplaceMode = Boolean(e.target.checked);
  });

  container.querySelectorAll('[data-season-filter]').forEach(btn => {
    btn.addEventListener('click', () => {
      selectedSeason = btn.dataset.seasonFilter || '';
      drawHome();
    });
  });

  container.querySelector('#open-print-binder-btn')?.addEventListener('click', () => {
    const target = filteredGames[0];
    if (target) {
      ctx.navigate('scorebook', { gameId: target.id, paperSide: 'spread' });
    }
  });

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

  container.querySelector('#export-backup-btn')?.addEventListener('click', downloadDskVault);
  container.querySelector('#export-dskbackup-btn')?.addEventListener('click', downloadDskVault);

  container.querySelector('#import-backup-input')?.addEventListener('change', async (e) => {
    await handleVaultFileImport(e.target.files?.[0]);
  });

  container.querySelector('#edit-pitch-rules-btn')?.addEventListener('click', () => {
    openPitchRulesModal(pitchRules, ctx, () => renderHome(container, ctx));
  });
  }

  drawHome();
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
