// Teams, Rosters, MLB/MiLB 150-Team Live Sync Hub, Season Stats & Fair-Play Log
import { getAllTeams, getAllGames, saveTeam, deleteTeam, uid } from '../db.js';
import { POSITIONS } from '../constants.js';
import { aggregateTeamSeasonStats } from '../stats.js';
import { icon } from '../icons.js';
import {
  PRO_SPORT_LEVELS,
  OFFLINE_MLB_30,
  fetchProTeamsDirectory,
  fetchAndNormalizeProRoster
} from '../proDirectory.js';

function esc(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export async function renderTeams(container, ctx, params = {}) {
  const [teams, games] = await Promise.all([getAllTeams(), getAllGames()]);
  let filterCat = params.filterCat || 'all'; // 'all' | 'pro' | 'youth' | 'softball'

  const filteredTeams = teams.filter(t => {
    if (filterCat === 'pro') return Boolean(t.proLevel || t.mlbId);
    if (filterCat === 'softball') return t.sport === 'softball';
    if (filterCat === 'youth') return t.sport === 'baseball' && !t.proLevel && !t.mlbId;
    return true;
  });

  let selectedId = params.teamId || filteredTeams[0]?.id || teams[0]?.id || null;
  let activeTab = params.tab || 'roster';

  const selectedTeam = teams.find(t => t.id === selectedId) || null;
  const season = selectedTeam ? aggregateTeamSeasonStats(selectedTeam, games) : null;

  container.innerHTML = `
    <div class="flex-row" style="justify-content: space-between; margin-bottom: 14px;">
      <div>
        <h1 class="page-title">Teams &amp; Season Stats</h1>
        <div class="muted" style="font-size: 0.86rem; font-weight: 600;">Sync MLB &amp; MiLB clubs for offline play, or manage youth baseball &amp; softball rosters.</div>
      </div>
      <div class="flex-row">
        <button class="btn btn-hit" id="open-pro-hub-btn">${icon('stadium', 17)} Sync MLB &amp; MiLB</button>
        <button class="btn btn-primary" id="new-team-btn">${icon('plus', 17)} Custom Team</button>
      </div>
    </div>

    <div class="scoring-grid" style="grid-template-columns: minmax(270px, 340px) 1fr;">
      <!-- Left Team List -->
      <aside class="card">
        <div class="card-header" style="margin-bottom: 8px;">
          <h2 class="card-title">Saved Teams (${filteredTeams.length})</h2>
        </div>
        <div class="mode-switcher" style="width: 100%; margin-bottom: 10px; display: grid; grid-template-columns: repeat(4, 1fr);">
          <button class="mode-tab ${filterCat === 'all' ? 'active' : ''}" style="padding:5px 4px; font-size:0.76rem;" data-fcat="all">All</button>
          <button class="mode-tab ${filterCat === 'pro' ? 'active' : ''}" style="padding:5px 4px; font-size:0.76rem;" data-fcat="pro">MLB/MiLB</button>
          <button class="mode-tab ${filterCat === 'youth' ? 'active' : ''}" style="padding:5px 4px; font-size:0.76rem;" data-fcat="youth">Youth BB</button>
          <button class="mode-tab ${filterCat === 'softball' ? 'active' : ''}" style="padding:5px 4px; font-size:0.76rem;" data-fcat="softball">Softball</button>
        </div>

        <div style="display: flex; flex-direction: column; gap: 10px; max-height: 68vh; overflow-y: auto;">
          ${(() => {
            if (filteredTeams.length === 0) {
              return `<div class="muted" style="text-align:center; padding: 14px;">No teams in this filter yet. Click "Sync MLB &amp; MiLB" or "+ Custom Team".</div>`;
            }
            const levelOrder = { MLB: 0, AAA: 1, AA: 2, 'A+': 3, A: 4 };
            const orgMap = new Map();
            filteredTeams.forEach(t => {
              const isPro = Boolean(t.proLevel || t.mlbId);
              const orgName = isPro
                ? `${(t.parentOrgName || t.name || 'MLB').trim()} Organization`
                : (t.sport === 'softball' ? 'Fastpitch Softball Clubs' : 'Youth & Local Baseball Clubs');
              if (!orgMap.has(orgName)) orgMap.set(orgName, []);
              orgMap.get(orgName).push(t);
            });
            return Array.from(orgMap.entries()).map(([orgTitle, clubs]) => {
              clubs.sort((a, b) => (levelOrder[a.proLevel] ?? 9) - (levelOrder[b.proLevel] ?? 9));
              return `
                <div style="padding: 8px; border-radius: 16px; background: var(--surface-alt); display: flex; flex-direction: column; gap: 6px;">
                  <div style="font-size: 0.75rem; font-weight: 800; text-transform: uppercase; letter-spacing: 0.04em; color: var(--primary); padding: 2px 6px;">
                    ${esc(orgTitle)} (${clubs.length})
                  </div>
                  ${clubs.map(t => `
                    <button class="btn" data-select-team="${esc(t.id)}" style="justify-content: space-between; text-align: left; border-radius: 14px; padding: 9px 12px; background: ${t.id === selectedId ? 'var(--primary-soft)' : 'var(--surface)'};">
                      <span>
                        <strong style="color: ${t.id === selectedId ? 'var(--primary)' : 'var(--text)'};">${esc(t.name)}</strong><br/>
                        <small class="muted">${t.proLevel ? esc(t.proLevel) : (t.sport === 'softball' ? 'Softball' : 'Baseball')} • ${esc(t.division || '')}</small>
                      </span>
                      <span class="badge ${t.sport === 'softball' ? 'badge-softball' : 'badge-baseball'}">${(t.players || []).length}P</span>
                    </button>
                  `).join('')}
                </div>
              `;
            }).join('');
          })()}
        </div>
      </aside>

      <!-- Right Detail Pane -->
      <section class="card">
        ${!selectedTeam ? `
          <div style="padding: 32px; text-align: center;" class="muted">Select or sync a team to manage players and view season stats.</div>
        ` : `
          <div class="card-header">
            <div>
              <div class="flex-row">
                <span class="badge ${selectedTeam.sport === 'softball' ? 'badge-softball' : 'badge-baseball'}">
                  ${selectedTeam.proLevel ? `🏟️ ${esc(selectedTeam.proLevel)}` : (selectedTeam.sport === 'softball' ? '🥎 Softball' : '⚾ Baseball')}
                </span>
                <span class="badge badge-ok">Record: ${season.record} (${season.gamesCount} GP)</span>
                <span class="muted" style="font-size: 0.82rem; font-weight: 700;">RF: ${season.runsFor} • RA: ${season.runsAgainst}</span>
              </div>
              <h2 style="margin: 6px 0 0; font-size: 1.3rem; font-weight: 900;">${esc(selectedTeam.name)} <span class="muted" style="font-size:0.95rem;">(${esc(selectedTeam.shortName)})</span></h2>
              ${selectedTeam.division ? `<div class="muted" style="font-size: 0.8rem; font-weight: 600;">${esc(selectedTeam.division)}</div>` : ''}
            </div>
            <div class="flex-row">
              ${selectedTeam.mlbId ? `<button class="btn btn-sm btn-hit" id="resync-this-pro-btn">${icon('sync', 15)} Sync Live</button>` : ''}
              <button class="btn btn-sm" id="edit-team-meta-btn">Edit</button>
              <button class="btn btn-sm btn-out" id="delete-team-btn">${icon('trash', 15)}</button>
            </div>
          </div>

          <div class="mode-switcher" style="margin-bottom: 14px;">
            <button class="mode-tab ${activeTab === 'roster' ? 'active' : ''}" data-subtab="roster">Roster (${(selectedTeam.players || []).length})</button>
            <button class="mode-tab ${activeTab === 'stats' ? 'active' : ''}" data-subtab="stats">Season Stats</button>
            <button class="mode-tab ${activeTab === 'fairplay' ? 'active' : ''}" data-subtab="fairplay">Position / Innings Log</button>
          </div>

          ${activeTab === 'roster' ? renderRosterTab(selectedTeam) : ''}
          ${activeTab === 'stats' ? renderStatsTab(selectedTeam, season) : ''}
          ${activeTab === 'fairplay' ? renderFairPlayTab(selectedTeam, season) : ''}
        `}
      </section>
    </div>
  `;

  container.querySelectorAll('[data-fcat]').forEach(btn => {
    btn.addEventListener('click', () => renderTeams(container, ctx, { filterCat: btn.dataset.fcat, tab: activeTab }));
  });

  container.querySelectorAll('[data-select-team]').forEach(btn => {
    btn.addEventListener('click', () => renderTeams(container, ctx, { teamId: btn.dataset.selectTeam, tab: activeTab, filterCat }));
  });

  container.querySelectorAll('[data-subtab]').forEach(btn => {
    btn.addEventListener('click', () => renderTeams(container, ctx, { teamId: selectedId, tab: btn.dataset.subtab, filterCat }));
  });

  container.querySelector('#open-pro-hub-btn')?.addEventListener('click', () => {
    openProRosterHubModal(teams, ctx, (lastSavedId) => {
      renderTeams(container, ctx, { teamId: lastSavedId || selectedId, filterCat: 'pro', tab: 'roster' });
    });
  });

  container.querySelector('#resync-this-pro-btn')?.addEventListener('click', async () => {
    if (!selectedTeam?.mlbId) return;
    try {
      ctx.toast(`Syncing latest roster for ${selectedTeam.name}...`);
      const synced = await fetchAndNormalizeProRoster({
        mlbId: selectedTeam.mlbId,
        sportId: selectedTeam.sportId || 1,
        proLevel: selectedTeam.proLevel || 'MLB',
        name: selectedTeam.name,
        shortName: selectedTeam.shortName,
        divisionName: selectedTeam.division?.split('•')[1]?.trim() || selectedTeam.proLevel || 'MLB',
        parentOrgName: selectedTeam.parentOrgName || '',
        color: selectedTeam.color
      }, 'active');
      await saveTeam(synced);
      ctx.toast(`Updated ${synced.name} (${synced.players.length} players saved offline)!`);
      renderTeams(container, ctx, { teamId: synced.id, filterCat, tab: 'roster' });
    } catch (err) {
      ctx.toast(err.message || 'Live sync failed', 'danger');
    }
  });

  container.querySelector('#new-team-btn')?.addEventListener('click', () => {
    openTeamModal(null, ctx, (saved) => renderTeams(container, ctx, { teamId: saved.id, tab: 'roster', filterCat }));
  });

  container.querySelector('#edit-team-meta-btn')?.addEventListener('click', () => {
    openTeamModal(selectedTeam, ctx, (saved) => renderTeams(container, ctx, { teamId: saved.id, tab: activeTab, filterCat }));
  });

  container.querySelector('#delete-team-btn')?.addEventListener('click', async () => {
    if (!selectedTeam || !confirm(`Delete team "${selectedTeam.name}"?`)) return;
    await deleteTeam(selectedTeam.id);
    ctx.toast('Team deleted.');
    renderTeams(container, ctx, { filterCat });
  });

  container.querySelector('#add-player-btn')?.addEventListener('click', () => {
    openPlayerModal(selectedTeam, null, ctx, () => renderTeams(container, ctx, { teamId: selectedId, tab: 'roster', filterCat }));
  });

  container.querySelectorAll('[data-edit-player]').forEach(btn => {
    btn.addEventListener('click', () => {
      const pl = (selectedTeam.players || []).find(p => p.id === btn.dataset.editPlayer);
      openPlayerModal(selectedTeam, pl, ctx, () => renderTeams(container, ctx, { teamId: selectedId, tab: 'roster', filterCat }));
    });
  });

  container.querySelectorAll('[data-remove-player]').forEach(btn => {
    btn.addEventListener('click', async () => {
      const pl = (selectedTeam.players || []).find(p => p.id === btn.dataset.removePlayer);
      if (!pl || !confirm(`Remove #${pl.number} ${pl.name} from roster?`)) return;
      selectedTeam.players = selectedTeam.players.filter(p => p.id !== pl.id);
      await saveTeam(selectedTeam);
      renderTeams(container, ctx, { teamId: selectedId, tab: 'roster', filterCat });
    });
  });

  if (params.openProHub) {
    openProRosterHubModal(teams, ctx, (lastSavedId) => {
      renderTeams(container, ctx, { teamId: lastSavedId || selectedId, filterCat: 'pro', tab: 'roster' });
    });
  }
}

async function openProRosterHubModal(savedTeams, ctx, onDone) {
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">🏟️ MLB &amp; MiLB Roster Sync Hub</h3>
      <button class="btn btn-sm" data-close-modal>Close</button>
    </div>
    <div style="padding: 20px; text-align: center;" class="muted">Loading all 30 MLB clubs and 120 MiLB affiliates...</div>
  `);

  const dir = await fetchProTeamsDirectory();
  const savedMlbIds = new Set(savedTeams.map(t => t.mlbId).filter(Boolean));

  let levelFilter = 'ALL'; // 'ALL' | 'MLB' | 'AAA' | 'AA' | 'A+' | 'A'
  let orgFilter = ''; // parentOrgId string
  let searchQ = '';
  let rosterType = 'active';
  let busyText = '';
  let lastImportedId = null;

  function drawHub() {
    const matches = dir.teams.filter(t => {
      if (levelFilter !== 'ALL' && t.proLevel !== levelFilter) return false;
      if (orgFilter && String(t.parentOrgId) !== String(orgFilter)) return false;
      if (searchQ) {
        const q = searchQ.toLowerCase();
        const hay = `${t.name} ${t.shortName} ${t.parentOrgName} ${t.divisionName}`.toLowerCase();
        if (!hay.includes(q)) return false;
      }
      return true;
    });

    ctx.openModal(`
      <div class="card-header">
        <div>
          <h3 class="card-title">🏟️ MLB &amp; MiLB Official Roster Sync (${dir.teams.length} Clubs)</h3>
          <div class="muted" style="font-size: 0.78rem; font-weight: 600;">
            ${dir.online
              ? 'Connected to MLB/MiLB Stats API • Synced rosters save permanently to IndexedDB for 100% offline ballpark use.'
              : '⚠️ Offline mode — connect to Wi-Fi/cell once to download live MLB & MiLB rosters.'}
          </div>
        </div>
        <button class="btn btn-sm" id="pro-hub-done">Done</button>
      </div>

      <div class="grid-3" style="margin-bottom: 10px;">
        <div class="form-group" style="margin-bottom:0;">
          <label class="form-label">League Level</label>
          <select class="select" id="hub-level">
            <option value="ALL" ${levelFilter === 'ALL' ? 'selected' : ''}>All Levels (${dir.teams.length})</option>
            ${PRO_SPORT_LEVELS.map(l => `<option value="${l.key}" ${levelFilter === l.key ? 'selected' : ''}>${esc(l.label)}</option>`).join('')}
          </select>
        </div>

        <div class="form-group" style="margin-bottom:0;">
          <label class="form-label">MLB Organization (MLB + Affiliates)</label>
          <select class="select" id="hub-org">
            <option value="">All 30 Organizations</option>
            ${OFFLINE_MLB_30.map(o => `<option value="${o.mlbId}" ${String(orgFilter) === String(o.mlbId) ? 'selected' : ''}>${esc(o.name)}</option>`).join('')}
          </select>
        </div>

        <div class="form-group" style="margin-bottom:0;">
          <label class="form-label">Roster Depth</label>
          <select class="select" id="hub-rtype">
            <option value="active" ${rosterType === 'active' ? 'selected' : ''}>Active Roster (26/28-Man)</option>
            <option value="40Man" ${rosterType === '40Man' ? 'selected' : ''}>40-Man Roster</option>
            <option value="fullRoster" ${rosterType === 'fullRoster' ? 'selected' : ''}>Full Organization / Season Roster</option>
          </select>
        </div>
      </div>

      <div class="flex-row" style="margin-bottom: 10px;">
        <input class="input" id="hub-search" style="flex: 1;" value="${esc(searchQ)}" placeholder="Search club, city, or affiliate (e.g. Phillies, IronPigs, Curve, Dodgers)..." />
        ${matches.length > 0 && matches.length <= 35 ? `
          <button class="btn btn-sm btn-primary" id="hub-bulk-sync" ${busyText ? 'disabled' : ''}>
            ⬇️ Sync All ${matches.length} Shown
          </button>
        ` : ''}
      </div>

      ${busyText ? `
        <div style="margin-bottom: 10px; padding: 9px 12px; border-radius: 8px; background: var(--primary-soft); font-weight: 800; font-size: 0.85rem;">
          ⏳ ${esc(busyText)}
        </div>
      ` : ''}

      <div class="table-wrap" style="max-height: 46vh; overflow-y: auto;">
        <table class="data-table">
          <thead>
            <tr>
              <th>Club</th>
              <th>Level</th>
              <th>Parent Org / Division</th>
              <th style="text-align:right;">Offline Roster</th>
            </tr>
          </thead>
          <tbody>
            ${matches.slice(0, 80).map(t => {
              const isSaved = savedMlbIds.has(t.mlbId);
              return `
                <tr>
                  <td><strong>${esc(t.name)}</strong> <span class="muted">(${esc(t.shortName)})</span></td>
                  <td><span class="badge ${t.sportId === 1 ? 'badge-baseball' : 'badge-softball'}">${esc(t.proLevel)}</span></td>
                  <td class="muted" style="font-size:0.8rem;">${esc(t.sportId === 1 ? t.divisionName : `${t.parentOrgName} • ${t.divisionName}`)}</td>
                  <td style="text-align:right;">
                    <button class="btn btn-sm ${isSaved ? '' : 'btn-primary'}" data-sync-mlb="${t.mlbId}" ${busyText ? 'disabled' : ''}>
                      ${isSaved ? '✓ Saved (Refresh)' : '⬇️ Sync Offline'}
                    </button>
                  </td>
                </tr>
              `;
            }).join('')}
            ${matches.length > 80 ? `<tr><td colspan="4" class="muted" style="text-align:center;">Showing first 80 of ${matches.length} matches — filter by Level, Organization, or Search to narrow down.</td></tr>` : ''}
            ${matches.length === 0 ? `<tr><td colspan="4" class="muted" style="text-align:center; padding: 16px;">No matching clubs.</td></tr>` : ''}
          </tbody>
        </table>
      </div>
    `, (modalEl) => {
      modalEl.querySelector('#pro-hub-done')?.addEventListener('click', () => {
        ctx.closeModal();
        onDone(lastImportedId);
      });

      modalEl.querySelector('#hub-level')?.addEventListener('change', (e) => {
        levelFilter = e.target.value;
        drawHub();
      });

      modalEl.querySelector('#hub-org')?.addEventListener('change', (e) => {
        orgFilter = e.target.value;
        drawHub();
      });

      modalEl.querySelector('#hub-rtype')?.addEventListener('change', (e) => {
        rosterType = e.target.value;
      });

      modalEl.querySelector('#hub-search')?.addEventListener('input', (e) => {
        searchQ = e.target.value;
        const pos = e.target.selectionStart;
        drawHub();
        const nextInp = document.getElementById('hub-search');
        if (nextInp) {
          nextInp.focus();
          nextInp.setSelectionRange(pos, pos);
        }
      });

      modalEl.querySelectorAll('[data-sync-mlb]').forEach(btn => {
        btn.addEventListener('click', async () => {
          const id = Number(btn.dataset.syncMlb);
          const dirTeam = dir.teams.find(x => x.mlbId === id);
          if (!dirTeam) return;
          try {
            busyText = `Downloading ${dirTeam.name} roster...`;
            drawHub();
            const teamObj = await fetchAndNormalizeProRoster(dirTeam, rosterType);
            await saveTeam(teamObj);
            savedMlbIds.add(id);
            lastImportedId = teamObj.id;
            busyText = '';
            ctx.toast(`Saved ${teamObj.name} (${teamObj.players.length} players) offline!`);
            drawHub();
          } catch (err) {
            busyText = '';
            ctx.toast(err.message || 'Failed to sync roster', 'danger');
            drawHub();
          }
        });
      });

      modalEl.querySelector('#hub-bulk-sync')?.addEventListener('click', async () => {
        let okCount = 0;
        for (let i = 0; i < matches.length; i++) {
          const dirTeam = matches[i];
          busyText = `Syncing ${i + 1} of ${matches.length}: ${dirTeam.name}...`;
          drawHub();
          try {
            const teamObj = await fetchAndNormalizeProRoster(dirTeam, rosterType);
            await saveTeam(teamObj);
            savedMlbIds.add(dirTeam.mlbId);
            lastImportedId = teamObj.id;
            okCount++;
          } catch {
            // Continue remaining teams
          }
        }
        busyText = '';
        ctx.toast(`Synced ${okCount} club rosters for offline play!`);
        drawHub();
      });
    });
  }

  drawHub();
}

function renderRosterTab(team) {
  const players = team.players || [];
  const pitchers = players.filter(p => p.primaryPos === 'P' || p.secondaryPos === 'P').length;
  const posPlayers = players.length - players.filter(p => p.primaryPos === 'P').length;
  return `
    <div class="flex-row" style="justify-content: space-between; margin-bottom: 10px;">
      <span class="muted" style="font-size: 0.84rem; font-weight: 700;">
        ${posPlayers} Position Players • ${pitchers} Pitchers
      </span>
      <button class="btn btn-sm btn-primary" id="add-player-btn">+ Add Player</button>
    </div>
    <div class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>#</th>
            <th>Player Name</th>
            <th>B / T</th>
            <th>Age</th>
            <th>Positions</th>
            <th></th>
          </tr>
        </thead>
        <tbody>
          ${players.map(p => `
            <tr>
              <td><span class="jersey-avatar" style="width:30px; height:30px; font-size:0.78rem;">${esc(p.number)}</span></td>
              <td><strong>${esc(p.name)}</strong> ${p.isTwoWay ? '<span class="badge badge-warn">Two-Way</span>' : ''}</td>
              <td>${esc(p.bats || 'R')} / ${esc(p.throws || 'R')}</td>
              <td>${esc(p.age || 11)}</td>
              <td>${esc(p.primaryPos || '—')}${p.secondaryPos ? ' / ' + esc(p.secondaryPos) : ''}</td>
              <td style="text-align: right;">
                <button class="btn btn-sm" data-edit-player="${esc(p.id)}">Edit</button>
                <button class="btn btn-sm btn-out" data-remove-player="${esc(p.id)}">${icon('trash', 14)}</button>
              </td>
            </tr>
          `).join('')}
          ${players.length === 0 ? `<tr><td colspan="6" style="text-align:center; padding: 18px;" class="muted">No players yet — click "+ Add Player".</td></tr>` : ''}
        </tbody>
      </table>
    </div>
  `;
}

function renderStatsTab(team, season) {
  return `
    <h3 style="margin: 4px 0 8px; font-size: 0.98rem;">Season Batting</h3>
    <div class="table-wrap" style="margin-bottom: 16px;">
      <table class="data-table">
        <thead>
          <tr>
            <th>Player</th>
            <th class="num">GP</th>
            <th class="num">PA</th>
            <th class="num">AB</th>
            <th class="num">R</th>
            <th class="num">H</th>
            <th class="num">2B</th>
            <th class="num">3B</th>
            <th class="num">HR</th>
            <th class="num">RBI</th>
            <th class="num">BB</th>
            <th class="num">K</th>
            <th class="num">SB</th>
            <th class="num">AVG</th>
            <th class="num">OBP</th>
            <th class="num">SLG</th>
            <th class="num">OPS</th>
          </tr>
        </thead>
        <tbody>
          ${season.battingRows.map(b => `
            <tr>
              <td><strong>#${esc(b.number)} ${esc(b.name)}</strong></td>
              <td class="num">${b.GP}</td>
              <td class="num">${b.PA}</td>
              <td class="num">${b.AB}</td>
              <td class="num">${b.R}</td>
              <td class="num"><strong>${b.H}</strong></td>
              <td class="num">${b['2B']}</td>
              <td class="num">${b['3B']}</td>
              <td class="num">${b.HR}</td>
              <td class="num">${b.RBI}</td>
              <td class="num">${b.BB}</td>
              <td class="num">${b.K}</td>
              <td class="num">${b.SB}</td>
              <td class="num"><strong>${b.AVG}</strong></td>
              <td class="num">${b.OBP}</td>
              <td class="num">${b.SLG}</td>
              <td class="num"><strong>${b.OPS}</strong></td>
            </tr>
          `).join('')}
        </tbody>
      </table>
    </div>

    <h3 style="margin: 4px 0 8px; font-size: 0.98rem;">Season Pitching (ERA based on ${season.eraInningsBase}-inning game)</h3>
    ${season.pitchingRows.length === 0 ? `<div class="muted" style="font-size: 0.86rem;">No pitching appearances recorded yet.</div>` : `
      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Pitcher</th>
              <th class="num">APP</th>
              <th class="num">IP</th>
              <th class="num">Pitches</th>
              <th class="num">Str%</th>
              <th class="num">H</th>
              <th class="num">R</th>
              <th class="num">ER</th>
              <th class="num">BB</th>
              <th class="num">K</th>
              <th class="num">ERA</th>
              <th class="num">WHIP</th>
            </tr>
          </thead>
          <tbody>
            ${season.pitchingRows.map(p => `
              <tr>
                <td><strong>#${esc(p.number)} ${esc(p.name)}</strong></td>
                <td class="num">${p.APP}</td>
                <td class="num"><strong>${p.IP}</strong></td>
                <td class="num">${p.pitches}</td>
                <td class="num">${p.strikePct}</td>
                <td class="num">${p.H}</td>
                <td class="num">${p.R}</td>
                <td class="num">${p.ER}</td>
                <td class="num">${p.BB}</td>
                <td class="num"><strong>${p.K}</strong></td>
                <td class="num"><strong>${p.ERA}</strong></td>
                <td class="num">${p.WHIP}</td>
              </tr>
            `).join('')}
          </tbody>
        </table>
      </div>
    `}
  `;
}

function renderFairPlayTab(team, season) {
  return `
    <p class="muted" style="margin: 0 0 10px; font-size: 0.84rem; font-weight: 600;">
      Tracks defensive half-innings played by position across scored games.
    </p>
    <div class="table-wrap">
      <table class="data-table">
        <thead>
          <tr>
            <th>Player</th>
            <th class="num">Infield Inn.</th>
            <th class="num">Outfield Inn.</th>
            <th class="num">Bench Inn.</th>
            <th>Positions Breakdown</th>
          </tr>
        </thead>
        <tbody>
          ${season.fairPlayRows.map(fp => {
            const breakdown = Object.entries(fp.positions || {})
              .map(([pos, cnt]) => `${pos}: ${cnt}`)
              .join(', ') || '—';
            return `
              <tr>
                <td><strong>#${esc(fp.number)} ${esc(fp.name)}</strong></td>
                <td class="num">${fp.INFIELD}</td>
                <td class="num">${fp.OUTFIELD}</td>
                <td class="num">${fp.BENCH > 0 ? `<strong>${fp.BENCH}</strong>` : '0'}</td>
                <td>${esc(breakdown)}</td>
              </tr>
            `;
          }).join('')}
        </tbody>
      </table>
    </div>
  `;
}

function openTeamModal(existing, ctx, onSaved) {
  const t = existing || { name: '', shortName: '', sport: 'baseball', division: '11U / Majors', color: '#1d4ed8', players: [] };
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">${existing ? 'Edit Team' : 'Create Custom Team'}</h3>
      <button class="btn btn-sm" data-close-modal>Close</button>
    </div>
    <div class="form-group">
      <label class="form-label">Sport</label>
      <select class="select" id="tm-sport">
        <option value="baseball" ${t.sport === 'baseball' ? 'selected' : ''}>⚾ Baseball</option>
        <option value="softball" ${t.sport === 'softball' ? 'selected' : ''}>🥎 Softball</option>
      </select>
    </div>
    <div class="form-group">
      <label class="form-label">Team Name</label>
      <input class="input" id="tm-name" value="${esc(t.name)}" placeholder="e.g. Frontier Falcons 12U" />
    </div>
    <div class="grid-2">
      <div class="form-group">
        <label class="form-label">Scoreboard Short Code (3–8 chars)</label>
        <input class="input" id="tm-short" maxlength="8" value="${esc(t.shortName)}" placeholder="FALCONS" />
      </div>
      <div class="form-group">
        <label class="form-label">Division / League</label>
        <input class="input" id="tm-div" value="${esc(t.division)}" placeholder="12U / Majors" />
      </div>
    </div>
    <div class="flex-row" style="justify-content: flex-end; margin-top: 8px;">
      <button class="btn btn-primary" id="tm-save">Save Team</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#tm-save')?.addEventListener('click', async () => {
      const name = modalEl.querySelector('#tm-name').value.trim();
      if (!name) return ctx.toast('Enter a team name.', 'warn');
      const shortRaw = modalEl.querySelector('#tm-short').value.trim() || name.slice(0, 6);
      const saved = await saveTeam({
        ...t,
        sport: modalEl.querySelector('#tm-sport').value,
        name,
        shortName: shortRaw.toUpperCase(),
        division: modalEl.querySelector('#tm-div').value.trim()
      });
      ctx.closeModal();
      ctx.toast('Team saved.');
      onSaved(saved);
    });
  });
}

function openPlayerModal(team, existing, ctx, onSaved) {
  const p = existing || { id: uid('pl'), number: '', name: '', age: 11, bats: 'R', throws: 'R', primaryPos: 'SS', secondaryPos: '' };
  const posOpts = ['', 'DH', ...POSITIONS.map(x => x.code)];

  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">${existing ? 'Edit Player' : 'Add Player'} — ${esc(team.name)}</h3>
      <button class="btn btn-sm" data-close-modal>Close</button>
    </div>
    <div class="grid-2">
      <div class="form-group">
        <label class="form-label">Jersey #</label>
        <input class="input" id="pl-num" value="${esc(p.number)}" placeholder="7" />
      </div>
      <div class="form-group">
        <label class="form-label">Age / League Age</label>
        <input type="number" class="input" id="pl-age" min="4" max="55" value="${esc(p.age)}" />
      </div>
    </div>
    <div class="form-group">
      <label class="form-label">Player Full Name</label>
      <input class="input" id="pl-name" value="${esc(p.name)}" placeholder="First Last" />
    </div>
    <div class="grid-2">
      <div class="form-group">
        <label class="form-label">Bats</label>
        <select class="select" id="pl-bats">
          <option value="R" ${p.bats === 'R' ? 'selected' : ''}>Right (R)</option>
          <option value="L" ${p.bats === 'L' ? 'selected' : ''}>Left (L)</option>
          <option value="S" ${p.bats === 'S' ? 'selected' : ''}>Switch (S)</option>
        </select>
      </div>
      <div class="form-group">
        <label class="form-label">Throws</label>
        <select class="select" id="pl-throws">
          <option value="R" ${p.throws === 'R' ? 'selected' : ''}>Right (R)</option>
          <option value="L" ${p.throws === 'L' ? 'selected' : ''}>Left (L)</option>
        </select>
      </div>
    </div>
    <div class="grid-2">
      <div class="form-group">
        <label class="form-label">Primary Position</label>
        <select class="select" id="pl-pos1">
          ${posOpts.map(c => `<option value="${c}" ${p.primaryPos === c ? 'selected' : ''}>${c || 'None'}</option>`).join('')}
        </select>
      </div>
      <div class="form-group">
        <label class="form-label">Secondary Position</label>
        <select class="select" id="pl-pos2">
          ${posOpts.map(c => `<option value="${c}" ${p.secondaryPos === c ? 'selected' : ''}>${c || 'None'}</option>`).join('')}
        </select>
      </div>
    </div>
    <div class="flex-row" style="justify-content: flex-end;">
      <button class="btn btn-primary" id="pl-save">Save Player</button>
    </div>
  `, (modalEl) => {
    modalEl.querySelector('#pl-save')?.addEventListener('click', async () => {
      const name = modalEl.querySelector('#pl-name').value.trim();
      if (!name) return ctx.toast('Enter player name.', 'warn');
      const updatedPlayer = {
        ...p,
        number: modalEl.querySelector('#pl-num').value.trim() || '0',
        name,
        age: Number(modalEl.querySelector('#pl-age').value) || 11,
        bats: modalEl.querySelector('#pl-bats').value,
        throws: modalEl.querySelector('#pl-throws').value,
        primaryPos: modalEl.querySelector('#pl-pos1').value,
        secondaryPos: modalEl.querySelector('#pl-pos2').value
      };
      const list = [...(team.players || [])];
      const idx = list.findIndex(x => x.id === p.id);
      if (idx >= 0) list[idx] = updatedPlayer;
      else list.push(updatedPlayer);
      team.players = list;
      await saveTeam(team);
      ctx.closeModal();
      ctx.toast('Player saved.');
      onSaved();
    });
  });
}
