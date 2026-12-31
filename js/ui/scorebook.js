// Printable Traditional Paper Scorebook, Modern Box Score & BAND/Chat Recap View
import { getAllGames, getGame } from '../db.js';
import { deriveGameState, formatIP } from '../engine.js';
import { formatChatGameRecap, fmtRate } from '../stats.js';
import { icon } from '../icons.js';

function esc(val) {
  return String(val ?? '')
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;');
}

export async function renderScorebook(container, ctx, params = {}) {
  const [game, allGames] = await Promise.all([
    getGame(params.gameId),
    getAllGames()
  ]);
  if (!game) {
    container.innerHTML = `<div class="card"><p>Game not found.</p><button class="btn" id="sb-back">Back</button></div>`;
    container.querySelector('#sb-back')?.addEventListener('click', () => ctx.navigate('home'));
    return;
  }

  const st = deriveGameState(game);
  let activeView = params.view || 'paper'; // 'paper' | 'box' | 'recap' | 'binder'
  let paperSide = params.paperSide || 'both'; // 'away' | 'home' | 'both' | 'spread'

  function draw() {
    container.innerHTML = `
      <div class="live-topbar no-print" style="flex-wrap: wrap; gap: 10px;">
        <div class="flex-row" style="flex-wrap: wrap;">
          <button class="btn btn-sm" id="back-to-home-btn">${icon('back', 16)} Archive</button>
          <button class="btn btn-sm" id="back-to-live-btn">Live Booth</button>
          <div class="mode-switcher">
            <button class="mode-tab ${activeView === 'paper' ? 'active' : ''}" data-sb-view="paper">Paper Book</button>
            <button class="mode-tab ${activeView === 'box' ? 'active' : ''}" data-sb-view="box">Box Score</button>
            <button class="mode-tab ${activeView === 'recap' ? 'active' : ''}" data-sb-view="recap">Recap</button>
            ${allGames.length > 1 ? `<button class="mode-tab ${activeView === 'binder' ? 'active' : ''}" data-sb-view="binder">Season Binder (${allGames.length})</button>` : ''}
          </div>
        </div>

        <div class="flex-row" style="flex-wrap: wrap;">
          ${activeView === 'paper' ? `
            <div class="mode-switcher">
              <button class="mode-tab ${paperSide === 'away' ? 'active' : ''}" data-paper-side="away">${esc(st.away.shortName)}</button>
              <button class="mode-tab ${paperSide === 'home' ? 'active' : ''}" data-paper-side="home">${esc(st.home.shortName)}</button>
              <button class="mode-tab ${paperSide === 'both' ? 'active' : ''}" data-paper-side="both">2-Page</button>
              <button class="mode-tab ${paperSide === 'spread' ? 'active' : ''}" data-paper-side="spread" title="Wide-Screen Desktop & Tabloid 17x11 Side-by-Side Spread">Wide 2-Up Spread</button>
            </div>
          ` : ''}
          <button class="btn btn-primary" id="print-sheet-btn">${icon('print', 16)} Print / Wide PDF</button>
        </div>
      </div>

      ${activeView === 'paper' ? renderPaperView(game, st, paperSide) : ''}
      ${activeView === 'box' ? renderModernBoxScore(game, st) : ''}
      ${activeView === 'recap' ? renderRecapCard(game, st) : ''}
      ${activeView === 'binder' ? renderSeasonBinderView(allGames) : ''}
    `;

    container.querySelector('#back-to-home-btn')?.addEventListener('click', () => {
      ctx.navigate('home');
    });

    container.querySelector('#back-to-live-btn')?.addEventListener('click', () => {
      ctx.navigate('live-game', { gameId: game.id, mode: 'pitch' });
    });

    container.querySelectorAll('[data-sb-view]').forEach(btn => {
      btn.addEventListener('click', () => {
        activeView = btn.dataset.sbView;
        draw();
      });
    });

    container.querySelectorAll('[data-paper-side]').forEach(btn => {
      btn.addEventListener('click', () => {
        paperSide = btn.dataset.paperSide;
        draw();
      });
    });

    container.querySelector('#print-sheet-btn')?.addEventListener('click', () => {
      window.print();
    });

    container.querySelector('#copy-recap-btn')?.addEventListener('click', async () => {
      const text = container.querySelector('#sb-recap-text')?.value || '';
      if (window.AndroidNative?.copyToClipboard) {
        window.AndroidNative.copyToClipboard(text);
      } else {
        await navigator.clipboard.writeText(text);
      }
      ctx.toast('Game recap copied to clipboard!');
    });

    container.querySelector('#share-recap-btn')?.addEventListener('click', () => {
      const text = container.querySelector('#sb-recap-text')?.value || '';
      window.AndroidNative?.shareText?.('Game Recap', text);
    });
  }

  draw();
}

function renderPaperView(game, st, paperSide) {
  if (paperSide === 'spread') {
    return `
      <div class="wide-studio-two-up">
        ${renderSinglePaperSheet(game, st, 'away', false)}
        ${renderSinglePaperSheet(game, st, 'home', false)}
      </div>
    `;
  }
  const sheets = [];
  if (paperSide === 'away' || paperSide === 'both') {
    sheets.push(renderSinglePaperSheet(game, st, 'away', false));
  }
  if (paperSide === 'home' || paperSide === 'both') {
    sheets.push(renderSinglePaperSheet(game, st, 'home', paperSide === 'both'));
  }
  return sheets.join('<div style="height: 18px;" class="no-print"></div>');
}

function renderSeasonBinderView(allGames) {
  return allGames.map((g, idx) => {
    const gst = deriveGameState(g);
    return `
      <div class="${idx > 0 ? 'print-page-break' : ''}">
        <div class="wide-studio-two-up">
          ${renderSinglePaperSheet(g, gst, 'away', false)}
          ${renderSinglePaperSheet(g, gst, 'home', false)}
        </div>
      </div>
      <div style="height: 22px;" class="no-print"></div>
    `;
  }).join('');
}

function renderSinglePaperSheet(game, st, sideKey, addPrintBreak) {
  const side = st[sideKey];
  const opp = st[sideKey === 'away' ? 'home' : 'away'];
  const oppPitchers = (opp.pitcherOrder || []).map(pid => opp.pitcherStats[pid]).filter(Boolean);

  // Build dynamic inning columns (expands automatically if team bats around in an inning!)
  const cols = [];
  for (let inn = 1; inn <= st.maxInning; inn++) {
    let maxPA = 1;
    side.lineup.forEach((_, slotIdx) => {
      const cnt = side.scorebook[slotIdx]?.[inn]?.length || 0;
      if (cnt > maxPA) maxPA = cnt;
    });
    for (let pass = 0; pass < maxPA; pass++) {
      cols.push({ inning: inn, pass, label: pass === 0 ? String(inn) : `${inn}+` });
    }
  }

  return `
    <section class="scorebook-sheet ${addPrintBreak ? 'print-page-break' : ''}">
      <div class="scorebook-sheet-header">
        <div>
          <div class="scorebook-title">
            ${game.sport === 'softball' ? '🥎' : '⚾'} ${esc(side.name)} (${sideKey === 'away' ? 'Visitors' : 'Home'})
          </div>
          <div class="scorebook-meta">
            vs. ${esc(opp.name)} &nbsp;•&nbsp; Date: ${esc(game.date)} ${game.location ? '• Field: ' + esc(game.location) : ''}
          </div>
        </div>
        <div class="scorebook-meta" style="text-align: right;">
          <strong style="font-size: 1rem; color: #0f172a;">
            Score: ${esc(st.away.shortName)} ${st.away.runs} — ${esc(st.home.shortName)} ${st.home.runs}
            (${st.isOver ? 'FINAL' : `Inning ${st.inning}`})
          </strong><br/>
          Team Totals: <strong>${side.runs} R • ${side.hits} H • ${side.errors} E</strong>
        </div>
      </div>

      <table class="paper-grid">
        <thead>
          <tr>
            <th style="width: 26px;">#</th>
            <th style="text-align: left; padding-left: 8px;">Player / Pos</th>
            ${cols.map(c => `<th>${esc(c.label)}</th>`).join('')}
            <th>AB</th>
            <th>R</th>
            <th>H</th>
            <th>RBI</th>
            <th>BB</th>
            <th>K</th>
          </tr>
        </thead>
        <tbody>
          ${side.lineup.map((pl, slotIdx) => {
            const bs = side.batterStats[pl.playerId] || { AB: 0, R: 0, H: 0, RBI: 0, BB: 0, K: 0 };
            return `
              <tr>
                <td style="text-align: center; font-weight: 900; background: #f1f5f9;">${pl.isFlexOnly ? 'FLX' : slotIdx + 1}</td>
                <td class="paper-player-cell">
                  <div class="paper-player-line">
                    <span class="paper-jersey">${esc(pl.number)}</span>
                    <span>${esc(pl.name)}</span>
                    <span class="paper-pos">${esc(pl.startPos || '')}</span>
                  </div>
                </td>
                ${cols.map(c => {
                  const cell = side.scorebook[slotIdx]?.[c.inning]?.[c.pass] || null;
                  return `<td class="paper-box-cell">${renderPaperCellSVG(cell)}</td>`;
                }).join('')}
                <td class="paper-tot-cell">${bs.AB}</td>
                <td class="paper-tot-cell">${bs.R}</td>
                <td class="paper-tot-cell">${bs.H}</td>
                <td class="paper-tot-cell">${bs.RBI}</td>
                <td class="paper-tot-cell">${bs.BB}</td>
                <td class="paper-tot-cell">${bs.K}</td>
              </tr>
            `;
          }).join('')}
          <tr class="paper-footer-row">
            <td colspan="2" style="text-align: right; padding-right: 10px !important;">INNING RUNS / TOTALS</td>
            ${cols.map(c => `<td>${c.pass === 0 ? (side.inningRuns[c.inning] ?? 0) : '—'}</td>`).join('')}
            <td>${Object.values(side.batterStats).reduce((s, b) => s + b.AB, 0)}</td>
            <td>${side.runs}</td>
            <td>${side.hits}</td>
            <td>${Object.values(side.batterStats).reduce((s, b) => s + b.RBI, 0)}</td>
            <td>${Object.values(side.batterStats).reduce((s, b) => s + b.BB, 0)}</td>
            <td>${Object.values(side.batterStats).reduce((s, b) => s + b.K, 0)}</td>
          </tr>
        </tbody>
      </table>

      ${oppPitchers.length ? `
        <div style="margin-top: 8px; font-size: 0.76rem; color: #0f172a;">
          <strong>Opposing Pitchers (${esc(opp.name)}):</strong>
          ${oppPitchers.map(p => `#${esc(p.number)} ${esc(p.name)} (${formatIP(p.outsRecorded)} IP, ${p.pitches} P / ${p.strikes} S, ${p.H} H, ${p.R} R, ${p.ER} ER, ${p.BB} BB, ${p.K} K)`).join('  |  ')}
        </div>
      ` : ''}
    </section>
  `;
}

function renderPaperCellSVG(cell) {
  // Coordinates of miniature diamond inside 68x64 cell:
  // Home: (34, 52), 1B: (52, 34), 2B: (34, 16), 3B: (16, 34)
  const faintDiamond = `<polygon points="34,16 52,34 34,52 16,34" fill="none" stroke="#cbd5e1" stroke-width="1.2" stroke-dasharray="2 2" />`;

  if (!cell) {
    return `<svg viewBox="0 0 68 64" class="paper-box-svg">${faintDiamond}</svg>`;
  }

  const maxB = Number(cell.maxBase || 0);
  const scored = Boolean(cell.scored || maxB >= 4);
  const segments = [];
  if (maxB >= 1) segments.push(`<line x1="34" y1="52" x2="52" y2="34" stroke="#0f172a" stroke-width="2.4" />`);
  if (maxB >= 2) segments.push(`<line x1="52" y1="34" x2="34" y2="16" stroke="#0f172a" stroke-width="2.4" />`);
  if (maxB >= 3) segments.push(`<line x1="34" y1="16" x2="16" y2="34" stroke="#0f172a" stroke-width="2.4" />`);
  if (scored) segments.push(`<line x1="16" y1="34" x2="34" y2="52" stroke="#0f172a" stroke-width="2.4" />`);

  const shadedRun = scored
    ? `<polygon points="34,16 52,34 34,52 16,34" fill="rgba(29, 78, 216, 0.22)" />`
    : '';

  // Count mini-indicator top-left (B-S)
  const countText = (cell.balls || cell.strikes)
    ? `<text x="4" y="10" font-size="7.5" font-weight="700" fill="#475569">${cell.balls}-${cell.strikes}</text>`
    : '';

  // Top-right outcome code
  const topCode = `<text x="64" y="10" text-anchor="end" font-size="8" font-weight="900" fill="#1e3a8a">${esc(cell.code)}</text>`;

  // Center / bottom notation
  const shortNote = String(cell.notation || '').slice(0, 8);
  const centerNote = `<text x="34" y="${scored ? 37 : 61}" text-anchor="middle" font-size="8.2" font-weight="800" fill="#0f172a">${esc(shortNote)}</text>`;

  // Circled out number bottom-left
  const outBadge = cell.outNum > 0 ? `
    <circle cx="11" cy="53" r="6.5" fill="#fee2e2" stroke="#b91c1c" stroke-width="1.3" />
    <text x="11" y="55.8" text-anchor="middle" font-size="8" font-weight="900" fill="#b91c1c">${cell.outNum}</text>
  ` : '';

  return `
    <svg viewBox="0 0 68 64" class="paper-box-svg">
      ${faintDiamond}
      ${shadedRun}
      ${segments.join('')}
      ${countText}
      ${topCode}
      ${centerNote}
      ${outBadge}
    </svg>
  `;
}

function renderModernBoxScore(game, st) {
  const inningsCols = [];
  for (let i = 1; i <= st.maxInning; i++) inningsCols.push(i);

  return `
    <div class="card" style="margin-bottom: 16px;">
      <div class="card-header">
        <h2 class="card-title">${esc(st.away.name)} vs. ${esc(st.home.name)} — Box Score</h2>
        <span class="badge ${st.isOver ? 'badge-ok' : 'badge-warn'}">${st.isOver ? 'FINAL' : `Live (${st.half} ${st.inning})`}</span>
      </div>

      <div class="table-wrap" style="margin-bottom: 16px;">
        <table class="data-table">
          <thead>
            <tr>
              <th>Team</th>
              ${inningsCols.map(i => `<th class="num">${i}</th>`).join('')}
              <th class="num">R</th>
              <th class="num">H</th>
              <th class="num">E</th>
            </tr>
          </thead>
          <tbody>
            <tr>
              <td><strong>${esc(st.away.name)}</strong></td>
              ${inningsCols.map(i => `<td class="num">${st.away.inningRuns[i] ?? 0}</td>`).join('')}
              <td class="num"><strong>${st.away.runs}</strong></td>
              <td class="num">${st.away.hits}</td>
              <td class="num">${st.away.errors}</td>
            </tr>
            <tr>
              <td><strong>${esc(st.home.name)}</strong></td>
              ${inningsCols.map(i => `<td class="num">${st.home.inningRuns[i] ?? 0}</td>`).join('')}
              <td class="num"><strong>${st.home.runs}</strong></td>
              <td class="num">${st.home.hits}</td>
              <td class="num">${st.home.errors}</td>
            </tr>
          </tbody>
        </table>
      </div>

      <div class="grid-2">
        ${['away', 'home'].map(sk => renderSideBoxTable(st[sk], st.regInnings)).join('')}
      </div>
      ${st.rules.proRules ? `
        <div style="margin-top: 14px; padding-top: 10px; border-top: 1.5px solid var(--border); font-size: 0.82rem;" class="muted">
          <strong>Pro Game Log:</strong>
          Mound Visits Used — ${esc(st.away.shortName)}: ${st.away.moundVisitsUsed} (${st.away.moundVisitsLeft} left), ${esc(st.home.shortName)}: ${st.home.moundVisitsUsed} (${st.home.moundVisitsLeft} left)
          ${Number(st.rules.absChallengeLimit) > 0 ? ` • ABS Challenges Remaining — ${esc(st.away.shortName)}: ${st.away.absChallengesLeft}, ${esc(st.home.shortName)}: ${st.home.absChallengesLeft}` : ''}
          ${Number(st.rules.replayChallengeLimit) > 0 ? ` • Replay Challenges Remaining — ${esc(st.away.shortName)}: ${st.away.replayChallengesLeft}, ${esc(st.home.shortName)}: ${st.home.replayChallengesLeft}` : ''}
        </div>
      ` : ''}
    </div>
  `;
}

function renderSideBoxTable(side, eraBase) {
  const pitchers = (side.pitcherOrder || []).map(pid => side.pitcherStats[pid]).filter(Boolean);
  const activeIds = new Set(side.lineup.map(p => p.playerId));
  const extraSubbedPlayers = Object.values(side.batterStats || {})
    .filter(b => !activeIds.has(b.playerId) && (b.PA > 0 || b.R > 0 || b.SB > 0))
    .map(b => ({ playerId: b.playerId, number: b.number, name: `${b.name} (sub)`, startPos: '' }));
  const allBatters = [...side.lineup, ...extraSubbedPlayers];

  return `
    <div>
      <h3 style="margin: 0 0 8px; font-size: 1rem;">${esc(side.name)} Batting</h3>
      <div class="table-wrap" style="margin-bottom: 12px;">
        <table class="data-table">
          <thead>
            <tr>
              <th>Batter</th>
              <th class="num">AB</th>
              <th class="num">R</th>
              <th class="num">H</th>
              <th class="num">RBI</th>
              <th class="num">BB</th>
              <th class="num">K</th>
              <th class="num">AVG</th>
            </tr>
          </thead>
          <tbody>
            ${allBatters.map(pl => {
              const b = side.batterStats[pl.playerId] || { AB: 0, R: 0, H: 0, RBI: 0, BB: 0, K: 0 };
              return `
                <tr>
                  <td><strong>#${esc(pl.number)} ${esc(pl.name)}</strong> <span class="muted">${esc(pl.startPos || '')}</span></td>
                  <td class="num">${b.AB}</td>
                  <td class="num">${b.R}</td>
                  <td class="num"><strong>${b.H}</strong></td>
                  <td class="num">${b.RBI}</td>
                  <td class="num">${b.BB}</td>
                  <td class="num">${b.K}</td>
                  <td class="num">${fmtRate(b.H, b.AB)}</td>
                </tr>
              `;
            }).join('')}
          </tbody>
        </table>
      </div>

      <h3 style="margin: 0 0 8px; font-size: 1rem;">${esc(side.name)} Pitching</h3>
      <div class="table-wrap">
        <table class="data-table">
          <thead>
            <tr>
              <th>Pitcher</th>
              <th class="num">IP</th>
              <th class="num">H</th>
              <th class="num">R</th>
              <th class="num">ER</th>
              <th class="num">BB</th>
              <th class="num">K</th>
              <th class="num">P-S</th>
            </tr>
          </thead>
          <tbody>
            ${pitchers.map(p => `
              <tr>
                <td><strong>#${esc(p.number)} ${esc(p.name)}</strong></td>
                <td class="num">${formatIP(p.outsRecorded)}</td>
                <td class="num">${p.H}</td>
                <td class="num">${p.R}</td>
                <td class="num">${p.ER}</td>
                <td class="num">${p.BB}</td>
                <td class="num">${p.K}</td>
                <td class="num">${p.pitches}-${p.strikes}</td>
              </tr>
            `).join('')}
            ${pitchers.length === 0 ? `<tr><td colspan="8" class="muted">No pitches recorded</td></tr>` : ''}
          </tbody>
        </table>
      </div>
    </div>
  `;
}

function renderRecapCard(game, st) {
  const recap = formatChatGameRecap(game, st);
  return `
    <div class="card">
      <div class="card-header">
        <div>
          <h2 class="card-title">📋 One-Tap BAND / Team Chat Game Recap</h2>
          <div class="muted" style="font-size: 0.84rem;">Edit anything you'd like below, then copy straight to BAND, GroupMe, or parent messages.</div>
        </div>
        <div class="flex-row">
          ${window.AndroidNative ? `<button class="btn btn-hit" id="share-recap-btn">${icon('share', 16)} Share to BAND / Apps</button>` : ''}
          <button class="btn btn-primary" id="copy-recap-btn">${icon('copy', 16)} Copy Recap</button>
        </div>
      </div>
      <textarea class="input" id="sb-recap-text" rows="15" style="width: 100%; line-height: 1.5; font-size: 0.94rem;">${esc(recap)}</textarea>
    </div>
  `;
}
