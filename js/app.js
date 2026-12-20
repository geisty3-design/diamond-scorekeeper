// Diamond Scorekeeper — Android 18 Liquid Glass Router, Dynamic Seed Palette, Live Capsule & Haptics
import { ensureStarterData, getAllGames, getSetting, setSetting } from './db.js';
import { deriveGameState } from './engine.js';
import { icon } from './icons.js';
import { renderHome } from './ui/home.js';
import { renderTeams } from './ui/teams.js';
import { renderNewGame } from './ui/newGame.js';
import { renderLiveGame } from './ui/liveGame.js';
import { renderScorebook } from './ui/scorebook.js';

const mainEl = document.getElementById('app-main');
const modalRoot = document.getElementById('modal-root');
const toastRoot = document.getElementById('toast-root');
const themeBtn = document.getElementById('theme-toggle-btn');
const accentBtn = document.getElementById('accent-cycle-btn');
const updateBtn = document.getElementById('app-update-btn');
const offlineBadge = document.getElementById('offline-badge');

const APP_VERSION = '11.0.0';
const GITHUB_REPO = 'geisty3-design/diamond-scorekeeper';
const COMMAND_CENTER_URL = 'https://geisty3-design.github.io/geist-command-center/';
const bottomNav = document.getElementById('bottom-nav');
const liveCapsule = document.getElementById('live-capsule');

const ACCENT_SEEDS = [
  { id: 'sapphire', label: 'Pixel Sapphire' },
  { id: 'emerald', label: 'Ballpark Emerald' },
  { id: 'clay', label: 'Infield Clay' },
  { id: 'violet', label: 'Fastpitch Violet' }
];

let currentRoute = 'home';
let activeLiveGameId = null;
let liveSyncHandler = null;

const channel = typeof BroadcastChannel !== 'undefined'
  ? new BroadcastChannel('diamond-scorekeeper-sync')
  : null;

if (channel) {
  channel.onmessage = (ev) => {
    if (typeof liveSyncHandler === 'function') {
      liveSyncHandler(ev.data);
    }
    refreshFloatingLiveCapsule();
  };
}

export function triggerHaptic(kind = 'tick') {
  if (window.AndroidNative?.haptic) {
    window.AndroidNative.haptic(kind);
  }
}

async function refreshFloatingLiveCapsule() {
  if (!liveCapsule) return;
  if (currentRoute === 'live-game') {
    liveCapsule.classList.add('hidden');
    return;
  }
  try {
    const games = await getAllGames();
    const live = games.find(g => g.status !== 'final');
    if (!live) {
      liveCapsule.classList.add('hidden');
      window.AndroidNative?.clearLiveScoreNotification?.();
      return;
    }
    const st = deriveGameState(live);
    if (st.isOver) {
      liveCapsule.classList.add('hidden');
      window.AndroidNative?.clearLiveScoreNotification?.();
      return;
    }
    activeLiveGameId = live.id;
    const halfArrow = st.half === 'top' ? '▲ Top' : '▼ Bot';
    liveCapsule.innerHTML = `
      <span class="live-pulse-dot" aria-hidden="true"></span>
      <span>${st.away.shortName} ${st.away.runs} – ${st.home.runs} ${st.home.shortName}</span>
      <span style="opacity:0.78; font-weight:700;">• ${halfArrow} ${st.inning}</span>
    `;
    liveCapsule.classList.remove('hidden');
  } catch {
    liveCapsule.classList.add('hidden');
  }
}

liveCapsule?.addEventListener('click', () => {
  if (activeLiveGameId) {
    ctx.navigate('live-game', { gameId: activeLiveGameId, mode: 'pitch' });
  }
});

const ctx = {
  haptic: triggerHaptic,

  syncLiveNotification(game, st) {
    if (!window.AndroidNative?.updateLiveScoreNotification) return;
    if (!game || !st || st.isOver || game.status === 'final') {
      window.AndroidNative?.clearLiveScoreNotification?.();
      return;
    }
    activeLiveGameId = game.id;
    const halfLabel = st.half === 'top' ? 'Top' : 'Bot';
    const title = `${st.away.shortName} ${st.away.runs} – ${st.home.runs} ${st.home.shortName}  •  ${halfLabel} ${st.inning}`;
    const batterInfo = st.currentBatter ? `AB: #${st.currentBatter.number} ${st.currentBatter.name}` : '';
    const sub = `${st.outs} Out • Count ${st.balls}-${st.strikes}${batterInfo ? ' • ' + batterInfo : ''}`;
    window.AndroidNative.updateLiveScoreNotification(title, sub);
  },

  navigate(route, params = {}) {
    currentRoute = route;
    liveSyncHandler = null;
    updateNavHighlight(route);

    if (bottomNav) {
      bottomNav.style.display = (route === 'live-game' || route === 'scorebook') ? 'none' : '';
    }

    if (route === 'home') {
      history.replaceState(null, '', '#home');
      renderHome(mainEl, ctx);
    } else if (route === 'teams') {
      history.replaceState(null, '', '#teams');
      renderTeams(mainEl, ctx, params);
    } else if (route === 'new-game') {
      history.replaceState(null, '', '#new-game');
      renderNewGame(mainEl, ctx);
    } else if (route === 'live-game') {
      activeLiveGameId = params.gameId;
      const m = params.mode || 'pitch';
      history.replaceState(null, '', `#live/${encodeURIComponent(params.gameId)}/${encodeURIComponent(m)}`);
      renderLiveGame(mainEl, ctx, params);
    } else if (route === 'scorebook') {
      history.replaceState(null, '', `#scorebook/${encodeURIComponent(params.gameId)}`);
      renderScorebook(mainEl, ctx, params);
    }

    if (route === 'live-game') {
      window.AndroidNative?.setKeepScreenOn?.(true);
    } else {
      window.AndroidNative?.setKeepScreenOn?.(false);
      window.AndroidNative?.setImmersiveFullscreen?.(false);
    }

    refreshFloatingLiveCapsule();
    window.scrollTo({ top: 0, behavior: 'instant' });
  },

  openModal(html, bindFn) {
    modalRoot.innerHTML = `
      <div class="modal-card">
        <div class="sheet-handle" aria-hidden="true"></div>
        ${html}
      </div>
    `;
    modalRoot.classList.remove('hidden');
    modalRoot.querySelectorAll('[data-close-modal]').forEach(btn => {
      btn.addEventListener('click', () => ctx.closeModal());
    });
    if (typeof bindFn === 'function') {
      bindFn(modalRoot.querySelector('.modal-card'));
    }
  },

  closeModal() {
    modalRoot.classList.add('hidden');
    modalRoot.innerHTML = '';
  },

  toast(message, level = 'info') {
    const el = document.createElement('div');
    el.className = `toast ${level === 'warn' ? 'toast-warn' : level === 'danger' ? 'toast-danger' : ''}`;
    el.textContent = message;
    toastRoot.appendChild(el);
    setTimeout(() => el.remove(), 2800);
  },

  setLiveSyncHandler(fn) {
    liveSyncHandler = fn;
  },

  broadcastGameUpdate(gameId) {
    channel?.postMessage({ gameId, ts: Date.now() });
  }
};

modalRoot.addEventListener('click', (e) => {
  if (e.target === modalRoot) ctx.closeModal();
});

document.addEventListener('pointerdown', (e) => {
  const interactive = e.target.closest('button, .base-node, .toggle-chip');
  if (interactive && !interactive.disabled) {
    triggerHaptic('tick');
  }
}, { passive: true });

function updateNavHighlight(route) {
  document.querySelectorAll('[data-route]').forEach(btn => {
    btn.classList.toggle('active', btn.dataset.route === route);
  });
}

async function initThemeAndAccent() {
  const [savedTheme, savedAccent] = await Promise.all([
    getSetting('theme', 'daylight'),
    getSetting('accent', 'sapphire')
  ]);
  applyTheme(savedTheme);
  applyAccent(savedAccent);

  themeBtn?.addEventListener('click', async () => {
    const current = document.documentElement.getAttribute('data-theme') || 'daylight';
    const next = current === 'daylight' ? 'dark' : 'daylight';
    applyTheme(next);
    await setSetting('theme', next);
  });

  accentBtn?.addEventListener('click', async () => {
    const current = document.documentElement.getAttribute('data-accent') || 'sapphire';
    const idx = ACCENT_SEEDS.findIndex(s => s.id === current);
    const nextSeed = ACCENT_SEEDS[(idx + 1) % ACCENT_SEEDS.length];
    applyAccent(nextSeed.id);
    await setSetting('accent', nextSeed.id);
    ctx.toast(`Material You Palette: ${nextSeed.label}`);
  });
}

function applyTheme(theme) {
  document.documentElement.setAttribute('data-theme', theme);
  const isDark = theme === 'dark';
  window.AndroidNative?.setStatusBarDark?.(isDark);
  const metaTheme = document.querySelector('meta[name="theme-color"]');
  if (metaTheme) metaTheme.setAttribute('content', isDark ? '#070A12' : '#EFF3FC');
  if (themeBtn) {
    themeBtn.innerHTML = isDark ? icon('moon', 20) : icon('sun', 20);
    themeBtn.title = isDark
      ? 'OLED Obsidian Glass (tap for Daylight Frosted Glass)'
      : 'Daylight Frosted Glass (tap for OLED Obsidian Glass)';
  }
}

function applyAccent(accentId) {
  document.documentElement.setAttribute('data-accent', accentId || 'sapphire');
}

function updateConnectivityBadge() {
  if (!offlineBadge) return;
  offlineBadge.textContent = navigator.onLine ? `v${APP_VERSION} • Offline Ready` : `v${APP_VERSION} • Offline`;
}

function isRemoteNewer(remoteVer, localVer) {
  const r = String(remoteVer || '').replace(/^v/i, '').split(/[.-]/).map(n => parseInt(n, 10) || 0);
  const c = String(localVer || '').replace(/^v/i, '').split(/[.-]/).map(n => parseInt(n, 10) || 0);
  const len = Math.max(r.length, c.length);
  for (let i = 0; i < len; i++) {
    const rv = r[i] || 0;
    const cv = c[i] || 0;
    if (rv > cv) return true;
    if (rv < cv) return false;
  }
  return false;
}

async function openGitHubUpdaterSheet() {
  const currentVer = window.AndroidNative?.getAppVersion?.() || APP_VERSION;
  ctx.openModal(`
    <div class="card-header">
      <h3 class="card-title">App Updates &amp; Geist Ecosystem</h3>
      <button class="btn btn-sm" data-close-modal>${icon('close', 15)}</button>
    </div>
    <div class="card card-tonal" style="margin-bottom: 12px; padding: 14px;">
      <div class="flex-row" style="justify-content: space-between;">
        <div>
          <strong>Diamond Scorekeeper</strong>
          <div class="muted" style="font-size: 0.8rem;">Installed: v${currentVer} • Repo: ${GITHUB_REPO}</div>
        </div>
        <span class="badge badge-baseball" id="upd-status-badge">Checking...</span>
      </div>
      <div id="upd-body" style="margin-top: 12px; font-size: 0.85rem;" class="muted">
        Checking GitHub Releases for updates...
      </div>
    </div>

    <div class="card card-tonal" style="padding: 14px;">
      <div class="flex-row" style="justify-content: space-between;">
        <div>
          <strong>Geist Command Center</strong>
          <div class="muted" style="font-size: 0.8rem;">Jump back to HQ, Family &amp; Sports Hub, Rhythm &amp; Locker</div>
        </div>
        <a class="btn btn-sm btn-primary" href="${COMMAND_CENTER_URL}" target="_blank" rel="noopener" style="text-decoration:none;">Open HQ</a>
      </div>
    </div>
  `, async (modalEl) => {
    const badgeEl = modalEl.querySelector('#upd-status-badge');
    const bodyEl = modalEl.querySelector('#upd-body');

    try {
      const res = await fetch(`https://api.github.com/repos/${GITHUB_REPO}/releases/latest`, {
        headers: { 'Accept': 'application/vnd.github+json' }
      });
      if (!res.ok) throw new Error(`HTTP ${res.status}`);
      const rel = await res.json();
      const tag = rel.tag_name || `v${currentVer}`;
      const cleanRemote = tag.replace(/^v/i, '');
      const newer = isRemoteNewer(cleanRemote, currentVer);
      const apkAsset = (rel.assets || []).find(a => String(a.name || '').toLowerCase().endsWith('.apk'));
      const apkUrl = apkAsset?.browser_download_url || `https://github.com/${GITHUB_REPO}/releases/latest`;

      badgeEl.textContent = newer ? `Update ${tag} Available!` : `Up to Date (${tag})`;
      badgeEl.className = `badge ${newer ? 'badge-warn' : 'badge-ok'}`;

      bodyEl.innerHTML = `
        <div style="margin-bottom: 10px; color: var(--text);">
          <strong>Latest Release:</strong> ${tag}
        </div>
        <div id="upd-progress-wrap" style="display:none; margin-bottom: 10px;">
          <div style="height: 8px; border-radius: 99px; background: var(--surface); overflow: hidden;">
            <div id="upd-progress-bar" style="width: 0%; height: 100%; background: var(--primary); transition: width 0.15s ease;"></div>
          </div>
          <div id="upd-progress-label" class="muted" style="font-size: 0.76rem; margin-top: 4px;">Downloading APK...</div>
        </div>
        <div class="flex-row">
          ${window.AndroidNative && apkAsset ? `
            <button class="btn btn-primary" id="btn-ota-install">
              ${icon('download', 16)} ${newer ? `Download & Install ${tag}` : `Reinstall ${tag} APK`}
            </button>
          ` : `
            <a class="btn btn-primary" href="${apkUrl}" target="_blank" rel="noopener" style="text-decoration:none;">
              ${icon('download', 16)} Download Pixel APK (${tag})
            </a>
          `}
          <a class="btn btn-sm" href="${rel.html_url || `https://github.com/${GITHUB_REPO}/releases`}" target="_blank" rel="noopener" style="text-decoration:none;">
            View on GitHub
          </a>
        </div>
      `;

      modalEl.querySelector('#btn-ota-install')?.addEventListener('click', (e) => {
        e.currentTarget.disabled = true;
        const pWrap = modalEl.querySelector('#upd-progress-wrap');
        const pBar = modalEl.querySelector('#upd-progress-bar');
        const pLbl = modalEl.querySelector('#upd-progress-label');
        if (pWrap) pWrap.style.display = 'block';
        window.__onApkUpdateProgress = (pct) => {
          if (pBar) pBar.style.width = `${pct}%`;
          if (pLbl) pLbl.textContent = pct >= 100 ? 'Launching Android Package Installer...' : `Downloading update... ${pct}%`;
        };
        window.__onApkUpdateError = (msg) => {
          if (pLbl) pLbl.textContent = `Error: ${msg}`;
        };
        window.AndroidNative.downloadAndInstallApk(apkUrl);
      });
    } catch (err) {
      badgeEl.textContent = 'Offline / No Release Yet';
      badgeEl.className = 'badge badge-baseball';
      bodyEl.innerHTML = `
        <div>Could not reach GitHub Releases (${err.message || 'offline'}).</div>
        <div class="flex-row" style="margin-top: 10px;">
          <a class="btn btn-sm" href="https://github.com/${GITHUB_REPO}/releases" target="_blank" rel="noopener" style="text-decoration:none;">Open GitHub Releases</a>
        </div>
      `;
    }
  });
}

window.addEventListener('online', updateConnectivityBadge);
window.addEventListener('offline', updateConnectivityBadge);

let activeCastSource = null;

function decodeUrlSafeBase64Json(b64) {
  try {
    const std = b64.replace(/-/g, '+').replace(/_/g, '/');
    const pad = std + '='.repeat((4 - (std.length % 4)) % 4);
    const bytes = Uint8Array.from(atob(pad), c => c.charCodeAt(0));
    return JSON.parse(new TextDecoder().decode(bytes));
  } catch {
    return null;
  }
}

function escapeCastHtml(str) {
  return String(str ?? '').replace(/[&<>"']/g, ch => ({
    '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;'
  }[ch]));
}

function renderParentGamedayCast(castId, initialSnap) {
  if (activeCastSource) {
    try { activeCastSource.close(); } catch {}
    activeCastSource = null;
  }
  bottomNav?.classList.add('hidden');
  liveCapsule?.classList.add('hidden');

  let state = initialSnap || {
    aS: 'AWAY', aN: 'Visitor', aC: '#1E3A8A', aR: 0, aH: 0, aE: 0,
    hS: 'HOME', hN: 'Home', hC: '#183829', hR: 0, hH: 0, hE: 0,
    inn: 1, hlf: 'top', b: 0, s: 0, o: 0, over: false, loc: 'Ballpark'
  };
  let streamStatus = 'Connecting to live ballpark stream...';

  function draw() {
    const statusLabel = state.over
      ? escapeCastHtml(state.rsn || 'FINAL').toUpperCase()
      : `${state.hlf === 'top' ? '▲ TOP' : '▼ BOT'} ${Number(state.inn || 1)}`;
    const dots = (cnt, tot, col) => Array.from({ length: tot }, (_, i) =>
      `<span style="display:inline-block;width:10px;height:10px;border-radius:50%;background:${i < cnt ? col : 'rgba(255,255,255,0.22)'};margin-left:4px;"></span>`
    ).join('');
    const b1On = Boolean(state.b1);
    const b2On = Boolean(state.b2);
    const b3On = Boolean(state.b3);
    const plays = Array.isArray(state.log) ? state.log : [];
    const fplays = Array.isArray(state.fplays) ? state.fplays : [];
    const activePlay = window.__replayCastPlay || fplays[0] || null;

    // Animated SVG FieldCast Trajectory (Home 120,142 -> Ball destination)
    const dstX = activePlay ? Math.round(24 + Number(activePlay.sx || 0.5) * 192) : 120;
    const dstY = activePlay ? Math.round(14 + Number(activePlay.sy || 0.4) * 130) : 88;
    const isHr = activePlay && activePlay.code === 'HR';
    const isHit = activePlay && ['1B', 'BUNT1B', '2B', '3B', 'HR'].includes(activePlay.code);
    const arcCol = isHr ? '#F3BE58' : (isHit ? '#22C55E' : '#EF4444');
    const ctrlY = isHr ? Math.min(8, dstY - 46) : Math.min(dstY, 96) - 24;
    const arcPath = `M 120 142 Q ${(120 + dstX) / 2} ${ctrlY} ${dstX} ${dstY}`;

    mainEl.innerHTML = `
      <div style="max-width:640px;margin:0 auto;padding:12px 14px 48px;">
        <div style="background:linear-gradient(135deg,#071610,#123526,#184632);color:#fff;border-radius:26px;padding:18px;box-shadow:0 10px 28px rgba(0,0,0,0.25);">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:14px;">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
              <span style="background:#F3BE58;color:#071610;font-weight:800;font-size:12px;padding:4px 11px;border-radius:999px;">${statusLabel}</span>
              <span style="font-size:12px;color:#AED4C1;">${escapeCastHtml(state.loc || '')}${state.tag ? ' • ' + escapeCastHtml(state.tag) : ''}${state.wx ? ' • ' + escapeCastHtml(state.wx) : ''}</span>
              ${Number(state.dly || 0) > 0 ? `<span style="background:#EF4444;color:#fff;font-weight:800;font-size:11px;padding:3px 9px;border-radius:999px;">⚡ LIGHTNING DELAY</span>` : ''}
            </div>
            <div style="font-size:12px;font-weight:800;">
              B${dots(state.b || 0, 3, '#22C55E')} &nbsp; S${dots(state.s || 0, 2, '#F59E0B')} &nbsp; O${dots(state.o || 0, 2, '#EF4444')}
            </div>
          </div>

          <div style="display:grid;grid-template-columns:1fr auto;gap:10px;align-items:center;margin-bottom:10px;">
            <div style="display:flex;align-items:center;gap:10px;">
              <span style="background:${escapeCastHtml(state.aC || '#1E3A8A')};color:#fff;font-weight:900;font-size:12px;padding:7px 10px;border-radius:11px;min-width:48px;text-align:center;">${escapeCastHtml(state.aS)}</span>
              <div>
                <div style="font-weight:800;font-size:18px;">${escapeCastHtml(state.aN || state.aS)}</div>
                <div style="font-size:12px;color:#AED4C1;">${Number(state.aH || 0)} H • ${Number(state.aE || 0)} E</div>
              </div>
            </div>
            <div style="font-size:34px;font-weight:900;color:#F3BE58;">${Number(state.aR || 0)}</div>
          </div>

          <div style="display:grid;grid-template-columns:1fr auto;gap:10px;align-items:center;margin-bottom:14px;">
            <div style="display:flex;align-items:center;gap:10px;">
              <span style="background:${escapeCastHtml(state.hC || '#183829')};color:#fff;font-weight:900;font-size:12px;padding:7px 10px;border-radius:11px;min-width:48px;text-align:center;">${escapeCastHtml(state.hS)}</span>
              <div>
                <div style="font-weight:800;font-size:18px;">${escapeCastHtml(state.hN || state.hS)}</div>
                <div style="font-size:12px;color:#AED4C1;">${Number(state.hH || 0)} H • ${Number(state.hE || 0)} E</div>
              </div>
            </div>
            <div style="font-size:34px;font-weight:900;color:#F3BE58;">${Number(state.hR || 0)}</div>
          </div>

          <div style="background:rgba(0,0,0,0.34);border-radius:20px;padding:12px 14px;">
            <div style="display:flex;justify-content:space-between;align-items:center;margin-bottom:6px;font-size:11px;color:#AED4C1;font-weight:800;">
              <span>⚾ ANIMATED FIELDCAST</span>
              ${activePlay ? `<span style="color:${arcCol};">${escapeCastHtml(activePlay.not || activePlay.code)}</span>` : ''}
            </div>
            <div style="display:flex;align-items:center;justify-content:space-between;gap:12px;flex-wrap:wrap;">
              <svg width="240" height="162" viewBox="0 0 240 162" style="background:#071911;border-radius:16px;flex-shrink:0;">
                <path d="M 120 142 L 22 54 A 132 132 0 0 1 218 54 Z" fill="#15422E" stroke="rgba(255,255,255,0.38)" stroke-width="1.5"/>
                <polygon points="120,142 164,98 120,54 76,98" fill="#8C5832" stroke="rgba(255,255,255,0.5)" stroke-width="1.2"/>
                <circle cx="120" cy="99" r="6" fill="#A66B3F"/>
                <rect x="114" y="48" width="12" height="12" transform="rotate(45 120 54)" fill="${b2On ? '#F3BE58' : '#fff'}"/>
                <rect x="158" y="92" width="12" height="12" transform="rotate(45 164 98)" fill="${b1On ? '#F3BE58' : '#fff'}"/>
                <rect x="70" y="92" width="12" height="12" transform="rotate(45 76 98)" fill="${b3On ? '#F3BE58' : '#fff'}"/>
                <polygon points="115,138 125,138 125,142 120,147 115,142" fill="#fff"/>
                ${activePlay ? `
                  <path id="fc-arc" d="${arcPath}" fill="none" stroke="${arcCol}" stroke-width="${isHr ? 3.5 : 2.5}" stroke-dasharray="260" stroke-dashoffset="260">
                    <animate attributeName="stroke-dashoffset" from="260" to="0" dur="0.85s" fill="freeze"/>
                  </path>
                  <circle r="${isHr ? 5.5 : 4.2}" fill="#fff" stroke="${arcCol}" stroke-width="2">
                    <animateMotion dur="0.85s" fill="freeze" path="${arcPath}"/>
                  </circle>
                ` : ''}
              </svg>
              <div style="flex:1;min-width:165px;font-size:13px;line-height:1.55;">
                <div><strong style="color:#F3BE58;">AT BAT:</strong> ${escapeCastHtml(state.bat || 'Waiting on next pitch')}</div>
                <div><strong style="color:#AED4C1;">PITCHING:</strong> ${escapeCastHtml(state.pit || '—')}</div>
                ${activePlay ? `<div style="margin-top:6px;padding:6px 9px;background:rgba(255,255,255,0.08);border-radius:10px;font-size:12px;">${escapeCastHtml(activePlay.sum)}</div>` : ''}
              </div>
            </div>
          </div>

          <div style="margin-top:10px;font-size:11px;color:#AED4C1;display:flex;justify-content:space-between;">
            <span>📡 Channel ${escapeCastHtml(castId.toUpperCase())}</span>
            <span>${escapeCastHtml(streamStatus)}</span>
          </div>
        </div>

        ${fplays.length ? `
          <div class="card" style="margin-top:14px;border-radius:22px;padding:16px;">
            <div style="font-weight:800;font-size:15px;margin-bottom:10px;">Tap Any Play for Animated FieldCast Replay</div>
            ${fplays.map((fp, idx) => `
              <div data-replay-idx="${idx}" style="padding:9px 6px;border-bottom:1px solid rgba(128,128,128,0.16);font-size:13px;display:flex;justify-content:space-between;align-items:center;cursor:pointer;">
                <span>${escapeCastHtml(fp.sum)}</span>
                <span style="background:#183829;color:#F3BE58;font-weight:800;font-size:11px;padding:3px 9px;border-radius:999px;">▶ Replay</span>
              </div>
            `).join('')}
          </div>
        ` : (plays.length ? `
          <div class="card" style="margin-top:14px;border-radius:22px;padding:16px;">
            <div style="font-weight:800;font-size:15px;margin-bottom:10px;">Live Play-by-Play Feed</div>
            ${plays.map(p => `<div style="padding:8px 0;border-bottom:1px solid rgba(128,128,128,0.16);font-size:13px;">${escapeCastHtml(p)}</div>`).join('')}
          </div>
        ` : '')}
      </div>
    `;

    mainEl.querySelectorAll('[data-replay-idx]').forEach(el => {
      el.addEventListener('click', () => {
        const i = Number(el.getAttribute('data-replay-idx') || 0);
        window.__replayCastPlay = fplays[i] || null;
        draw();
      });
    });
  }

  draw();

  if (castId) {
    fetch(`https://ntfy.sh/dsk-${encodeURIComponent(castId)}/json?poll=1&since=12h`)
      .then(r => r.text())
      .then(txt => {
        const lines = txt.trim().split('\n').filter(Boolean);
        for (const ln of lines) {
          try {
            const env = JSON.parse(ln);
            if (env.event === 'message' && env.message) {
              const parsed = JSON.parse(env.message);
              if (parsed && parsed.aS) state = parsed;
            }
          } catch {}
        }
        streamStatus = '🟢 Live Pitch Stream Active';
        draw();
      })
      .catch(() => {});

    try {
      const es = new EventSource(`https://ntfy.sh/dsk-${encodeURIComponent(castId)}/sse`);
      activeCastSource = es;
      es.onopen = () => { streamStatus = '🟢 Live Pitch Stream Active'; draw(); };
      es.onmessage = (ev) => {
        try {
          const env = JSON.parse(ev.data);
          if (env.message) {
            const parsed = JSON.parse(env.message);
            if (parsed && parsed.aS) {
              state = parsed;
              streamStatus = '🟢 Live Pitch Stream Active';
              draw();
            }
          }
        } catch {}
      };
    } catch {}
  }
}

function renderDugoutCoachBoard(castId, initialSnap) {
  if (activeCastSource) {
    try { activeCastSource.close(); } catch {}
    activeCastSource = null;
  }
  bottomNav?.classList.add('hidden');
  liveCapsule?.classList.add('hidden');

  let state = initialSnap || {
    aS: 'AWAY', aN: 'Visitor', aC: '#1E3A8A', aR: 0, aH: 0, aE: 0,
    hS: 'HOME', hN: 'Home', hC: '#183829', hR: 0, hH: 0, hE: 0,
    inn: 1, hlf: 'top', b: 0, s: 0, o: 0, over: false, loc: 'Ballpark'
  };
  let selectedSide = 'home';
  let streamStatus = 'Connecting to dugout stream...';

  function draw() {
    const dugout = selectedSide === 'away' ? (state.awayDugout || {}) : (state.homeDugout || {});
    const dueUp = Array.isArray(dugout.dueUp) ? dugout.dueUp : [];
    const gloves = Array.isArray(dugout.gloves) ? dugout.gloves : [];
    const arms = Array.isArray(dugout.arms) ? dugout.arms : [];
    const scout = state.scout || null;
    const statusLabel = state.over
      ? escapeCastHtml(state.rsn || 'FINAL').toUpperCase()
      : `${state.hlf === 'top' ? '▲ TOP' : '▼ BOT'} ${Number(state.inn || 1)}`;

    const zoneGridHtml = scout && scout.zones ? (() => {
      let maxCnt = 1;
      for (let z = 1; z <= 9; z++) maxCnt = Math.max(maxCnt, Number(scout.zones[String(z)] || 0));
      let rows = '';
      for (let r = 0; r < 3; r++) {
        rows += '<div style="display:flex;gap:5px;margin-bottom:5px;">';
        for (let c = 1; c <= 3; c++) {
          const zId = r * 3 + c;
          const cnt = Number(scout.zones[String(zId)] || 0);
          const bg = cnt > 0 ? `rgba(239,68,68,${(0.3 + 0.65 * (cnt / maxCnt)).toFixed(2)})` : 'rgba(255,255,255,0.08)';
          rows += `<div style="width:40px;height:40px;border-radius:9px;background:${bg};display:flex;align-items:center;justify-content:center;font-weight:800;font-size:13px;color:#fff;">${cnt > 0 ? cnt + 'x' : '·'}</div>`;
        }
        rows += '</div>';
      }
      return rows;
    })() : '<div style="font-size:12px;color:#AED4C1;">Waiting for 2-strike pitch locations...</div>';

    mainEl.innerHTML = `
      <div style="max-width:780px;margin:0 auto;padding:12px 14px 48px;">
        <div style="background:linear-gradient(135deg,#071610,#113223,#184632);color:#fff;border-radius:26px;padding:18px;box-shadow:0 10px 28px rgba(0,0,0,0.28);">
          <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:12px;">
            <div style="display:flex;align-items:center;gap:8px;flex-wrap:wrap;">
              <span style="background:#F3BE58;color:#071610;font-weight:900;font-size:12px;padding:4px 11px;border-radius:999px;">DUGOUT OPS • ${statusLabel}</span>
              <span style="font-size:12px;color:#AED4C1;">${escapeCastHtml(state.aS)} ${Number(state.aR || 0)} – ${Number(state.hR || 0)} ${escapeCastHtml(state.hS)} • ${Number(state.b || 0)}-${Number(state.s || 0)} • ${Number(state.o || 0)} Out</span>
              ${state.wx ? `<span style="font-size:12px;color:#F3BE58;">${escapeCastHtml(state.wx)}</span>` : ''}
            </div>
            <div style="display:flex;gap:6px;">
              <button id="dugout-away-btn" style="border:0;border-radius:999px;padding:6px 13px;font-weight:800;font-size:12px;cursor:pointer;background:${selectedSide === 'away' ? '#F3BE58' : 'rgba(255,255,255,0.14)'};color:${selectedSide === 'away' ? '#071610' : '#fff'};">${escapeCastHtml(state.aS)} Dugout</button>
              <button id="dugout-home-btn" style="border:0;border-radius:999px;padding:6px 13px;font-weight:800;font-size:12px;cursor:pointer;background:${selectedSide === 'home' ? '#F3BE58' : 'rgba(255,255,255,0.14)'};color:${selectedSide === 'home' ? '#071610' : '#fff'};">${escapeCastHtml(state.hS)} Dugout</button>
            </div>
          </div>

          ${Number(state.dly || 0) > 0 ? `<div style="background:#EF4444;color:#fff;padding:10px 14px;border-radius:16px;font-weight:800;font-size:13px;margin-bottom:12px;">⚡ 30:00 NFHS / LITTLE LEAGUE LIGHTNING DELAY ACTIVE — Clear Field & Dugouts</div>` : ''}

          <div style="display:grid;grid-template-columns:repeat(auto-fit,minmax(240px,1fr));gap:12px;">
            <div style="background:rgba(0,0,0,0.3);border-radius:18px;padding:14px;">
              <div style="color:#F3BE58;font-weight:900;font-size:12px;letter-spacing:0.6px;margin-bottom:8px;">DUE UP 1-2-3 (${escapeCastHtml(dugout.short || '')})</div>
              ${dueUp.length ? dueUp.map(b => `
                <div style="display:flex;justify-content:space-between;padding:7px 0;border-bottom:1px solid rgba(255,255,255,0.1);font-size:13px;">
                  <span><strong>${Number(b.ord)}. #${escapeCastHtml(b.num)} ${escapeCastHtml(b.name)}</strong> (${escapeCastHtml(b.bats)})</span>
                  <span style="color:#AED4C1;font-weight:700;">${escapeCastHtml(b.pos)} • ${escapeCastHtml(b.line)}</span>
                </div>
              `).join('') : '<div style="font-size:12px;color:#AED4C1;">Waiting for live pitch sync...</div>'}
            </div>

            <div style="background:rgba(0,0,0,0.3);border-radius:18px;padding:14px;">
              <div style="color:#22C55E;font-weight:900;font-size:12px;letter-spacing:0.6px;margin-bottom:8px;">NEXT-INNING GLOVE & BENCH BOARD</div>
              <div style="display:grid;grid-template-columns:1fr 1fr;gap:6px;font-size:12px;">
                ${gloves.length ? gloves.map(g => `
                  <div style="background:${g.pos === 'BN' ? 'rgba(255,255,255,0.08)' : 'rgba(34,197,94,0.16)'};padding:6px 8px;border-radius:10px;display:flex;justify-content:space-between;gap:6px;">
                    <strong style="color:${g.pos === 'BN' ? '#AED4C1' : '#F3BE58'};">${escapeCastHtml(g.pos)}</strong>
                    <span style="overflow:hidden;text-overflow:ellipsis;white-space:nowrap;">${escapeCastHtml(g.player)}</span>
                  </div>
                `).join('') : '<div style="color:#AED4C1;">Waiting for roster sync...</div>'}
              </div>
            </div>

            <div style="background:rgba(0,0,0,0.3);border-radius:18px;padding:14px;">
              <div style="color:#AED4C1;font-weight:900;font-size:12px;letter-spacing:0.6px;margin-bottom:8px;">BULLPEN & PITCH SMART TRACKER</div>
              ${arms.length ? arms.map(a => `
                <div style="display:flex;justify-content:space-between;padding:6px 0;border-bottom:1px solid rgba(255,255,255,0.1);font-size:13px;">
                  <span>${a.active ? '🟢 ' : ''}<strong>#${escapeCastHtml(a.num)} ${escapeCastHtml(a.name)}</strong> (${escapeCastHtml(a.hand)})</span>
                  <span style="color:#F3BE58;font-weight:800;">${Number(a.p || 0)}P • ${escapeCastHtml(a.ip)} IP</span>
                </div>
              `).join('') : '<div style="font-size:12px;color:#AED4C1;">Waiting for bullpen sync...</div>'}
            </div>

            <div style="background:rgba(0,0,0,0.3);border-radius:18px;padding:14px;">
              <div style="color:#EF4444;font-weight:900;font-size:12px;letter-spacing:0.6px;margin-bottom:8px;">OPPOSING PITCHER 2-STRIKE SCOUT</div>
              ${scout ? `
                <div style="font-size:13px;font-weight:800;margin-bottom:4px;">${escapeCastHtml(scout.name)} • ${Number(scout.p || 0)}P (${Number(scout.sPct || 0)}% S)</div>
                <div style="font-size:12px;color:${scout.tiring ? '#F59E0B' : '#AED4C1'};margin-bottom:8px;">${escapeCastHtml(scout.headline || '')} • Out: ${escapeCastHtml(scout.outPitch || '—')}</div>
                ${zoneGridHtml}
              ` : '<div style="font-size:12px;color:#AED4C1;">Charting pitches...</div>'}
            </div>
          </div>

          <div style="margin-top:12px;font-size:11px;color:#AED4C1;display:flex;justify-content:space-between;">
            <span>📋 Read-Only Dugout Sync • Channel ${escapeCastHtml(castId.toUpperCase())}</span>
            <span>${escapeCastHtml(streamStatus)}</span>
          </div>
        </div>
      </div>
    `;

    document.getElementById('dugout-away-btn')?.addEventListener('click', () => { selectedSide = 'away'; draw(); });
    document.getElementById('dugout-home-btn')?.addEventListener('click', () => { selectedSide = 'home'; draw(); });
  }

  draw();

  if (castId) {
    fetch(`https://ntfy.sh/dsk-${encodeURIComponent(castId)}/json?poll=1&since=12h`)
      .then(r => r.text())
      .then(txt => {
        const lines = txt.trim().split('\n').filter(Boolean);
        for (const ln of lines) {
          try {
            const env = JSON.parse(ln);
            if (env.event === 'message' && env.message) {
              const parsed = JSON.parse(env.message);
              if (parsed && parsed.aS) state = parsed;
            }
          } catch {}
        }
        streamStatus = '🟢 Dugout Live Sync Active';
        draw();
      })
      .catch(() => {});

    try {
      const es = new EventSource(`https://ntfy.sh/dsk-${encodeURIComponent(castId)}/sse`);
      activeCastSource = es;
      es.onopen = () => { streamStatus = '🟢 Dugout Live Sync Active'; draw(); };
      es.onmessage = (ev) => {
        try {
          const env = JSON.parse(ev.data);
          if (env.message) {
            const parsed = JSON.parse(env.message);
            if (parsed && parsed.aS) {
              state = parsed;
              streamStatus = '🟢 Dugout Live Sync Active';
              draw();
            }
          }
        } catch {}
      };
    } catch {}
  }
}

function renderRemoteFenceCam(castId, initialSnap) {
  if (activeCastSource) {
    try { activeCastSource.close(); } catch {}
    activeCastSource = null;
  }
  bottomNav?.classList.add('hidden');
  liveCapsule?.classList.add('hidden');

  let state = initialSnap || {
    aS: 'AWAY', aR: 0, hS: 'HOME', hR: 0, inn: 1, hlf: 'top', b: 0, s: 0, o: 0, over: false
  };
  let recorder = null;
  let chunks = [];
  let autoClipOn = true;
  let lastClippedIdx = -1;

  mainEl.innerHTML = `
    <div style="max-width:840px;margin:0 auto;padding:10px 12px 36px;">
      <div style="background:#071610;color:#fff;border-radius:24px;padding:14px;box-shadow:0 10px 30px rgba(0,0,0,0.35);">
        <div style="display:flex;justify-content:space-between;align-items:center;flex-wrap:wrap;gap:8px;margin-bottom:10px;">
          <span style="background:#F3BE58;color:#071610;font-weight:900;font-size:12px;padding:4px 12px;border-radius:999px;">🎥 BACKSTOP FENCE CAM • CHANNEL ${escapeCastHtml(castId.toUpperCase())}</span>
          <span id="fc-status" style="font-size:12px;color:#AED4C1;">Tap Start Camera to arm 1080p Scorebug Recorder</span>
        </div>
        <video id="fc-raw-vid" playsinline muted style="display:none;"></video>
        <canvas id="fc-canvas" width="1280" height="720" style="width:100%;border-radius:18px;background:#000;display:block;"></canvas>
        <div style="display:flex;gap:8px;flex-wrap:wrap;margin-top:12px;">
          <button id="fc-start-cam" style="border:0;border-radius:999px;padding:10px 16px;font-weight:800;background:#22C55E;color:#071610;cursor:pointer;">1. Start Rear Camera</button>
          <button id="fc-rec-btn" style="border:0;border-radius:999px;padding:10px 16px;font-weight:800;background:#EF4444;color:#fff;cursor:pointer;">● Record Full Game</button>
          <button id="fc-autoclip-btn" style="border:0;border-radius:999px;padding:10px 16px;font-weight:800;background:#F3BE58;color:#071610;cursor:pointer;">⚡ Auto-Save Hit/K Clips: ON</button>
        </div>
      </div>
    </div>
  `;

  const vid = document.getElementById('fc-raw-vid');
  const cvs = document.getElementById('fc-canvas');
  const c2d = cvs.getContext('2d');
  const statusEl = document.getElementById('fc-status');

  function renderLoop() {
    if (!document.getElementById('fc-canvas')) return;
    c2d.fillStyle = '#050E0A';
    c2d.fillRect(0, 0, 1280, 720);
    if (vid.readyState >= 2) {
      c2d.drawImage(vid, 0, 0, 1280, 720);
    }
    // Draw Broadcast TV Scorebug in top-left
    c2d.fillStyle = 'rgba(7, 22, 16, 0.90)';
    c2d.fillRect(28, 24, 460, 118);
    c2d.strokeStyle = '#F3BE58';
    c2d.lineWidth = 2.5;
    c2d.strokeRect(28, 24, 460, 118);
    c2d.fillStyle = '#FFFFFF';
    c2d.font = 'bold 26px system-ui, sans-serif';
    c2d.fillText(`${state.aS || 'AWAY'}  ${Number(state.aR || 0)}`, 46, 62);
    c2d.fillText(`${state.hS || 'HOME'}  ${Number(state.hR || 0)}`, 46, 98);
    c2d.fillStyle = '#F3BE58';
    c2d.font = 'bold 22px system-ui, sans-serif';
    const innTxt = state.over ? 'FINAL' : `${state.hlf === 'top' ? 'TOP' : 'BOT'} ${Number(state.inn || 1)}`;
    c2d.fillText(innTxt, 235, 62);
    c2d.fillStyle = '#AED4C1';
    c2d.font = 'bold 20px system-ui, sans-serif';
    c2d.fillText(`${Number(state.b || 0)}-${Number(state.s || 0)} • ${Number(state.o || 0)} OUT`, 235, 98);
    c2d.font = '15px system-ui, sans-serif';
    c2d.fillText(String(state.bat || '').slice(0, 42), 46, 130);
    requestAnimationFrame(renderLoop);
  }
  requestAnimationFrame(renderLoop);

  document.getElementById('fc-start-cam')?.addEventListener('click', async () => {
    try {
      const stream = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: { ideal: 'environment' }, width: { ideal: 1280 }, height: { ideal: 720 } },
        audio: true
      });
      vid.srcObject = stream;
      await vid.play();
      statusEl.textContent = '🟢 Live 720p/1080p Fence Feed Ready';
    } catch (e) {
      statusEl.textContent = 'Camera permission needed: ' + e.message;
    }
  });

  function saveBlobDownload(blob, label) {
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `Diamond_${label}_${Date.now()}.webm`;
    a.click();
  }

  document.getElementById('fc-rec-btn')?.addEventListener('click', (ev) => {
    const btn = ev.currentTarget;
    if (recorder && recorder.state === 'recording') {
      recorder.stop();
      btn.textContent = '● Record Full Game';
      return;
    }
    const canvasStream = cvs.captureStream(30);
    const rawTracks = vid.srcObject ? vid.srcObject.getAudioTracks() : [];
    rawTracks.forEach(t => canvasStream.addTrack(t));
    chunks = [];
    recorder = new MediaRecorder(canvasStream);
    recorder.ondataavailable = (e) => { if (e.data && e.data.size > 0) chunks.push(e.data); };
    recorder.onstop = () => saveBlobDownload(new Blob(chunks, { type: 'video/webm' }), `${state.aS}_vs_${state.hS}`);
    recorder.start(1000);
    btn.textContent = '■ Stop & Save Video';
    statusEl.textContent = '🔴 Recording with Live Dugout Scorebug...';
  });

  document.getElementById('fc-autoclip-btn')?.addEventListener('click', (ev) => {
    autoClipOn = !autoClipOn;
    ev.currentTarget.textContent = `⚡ Auto-Save Hit/K Clips: ${autoClipOn ? 'ON' : 'OFF'}`;
  });

  if (castId) {
    try {
      const es = new EventSource(`https://ntfy.sh/dsk-${encodeURIComponent(castId)}/sse`);
      activeCastSource = es;
      es.onmessage = (ev) => {
        try {
          const env = JSON.parse(ev.data);
          if (env.message) {
            const parsed = JSON.parse(env.message);
            if (parsed && parsed.aS) {
              state = parsed;
              const topPlay = Array.isArray(state.fplays) ? state.fplays[0] : null;
              if (autoClipOn && topPlay && topPlay.idx !== lastClippedIdx && ['1B', '2B', '3B', 'HR', 'K', 'KC'].includes(topPlay.code)) {
                lastClippedIdx = topPlay.idx;
                if (recorder && recorder.state === 'recording' && chunks.length > 0) {
                  const recentSlice = chunks.slice(-15);
                  saveBlobDownload(new Blob(recentSlice, { type: 'video/webm' }), `Clip_${topPlay.code}`);
                }
              }
            }
          }
        } catch {}
      };
    } catch {}
  }
}

function routeFromHash() {
  const hash = window.location.hash.replace(/^#/, '');
  if (hash.startsWith('fencecam=')) {
    const params = new URLSearchParams(hash);
    const castId = params.get('fencecam') || '';
    const snap = params.get('s') ? decodeUrlSafeBase64Json(params.get('s')) : null;
    return renderRemoteFenceCam(castId, snap);
  }
  if (hash.startsWith('dugout=')) {
    const params = new URLSearchParams(hash);
    const castId = params.get('dugout') || '';
    const snap = params.get('s') ? decodeUrlSafeBase64Json(params.get('s')) : null;
    return renderDugoutCoachBoard(castId, snap);
  }
  if (hash.startsWith('cast=')) {
    const params = new URLSearchParams(hash);
    const castId = params.get('cast') || '';
    const snap = params.get('s') ? decodeUrlSafeBase64Json(params.get('s')) : null;
    return renderParentGamedayCast(castId, snap);
  }
  bottomNav?.classList.remove('hidden');
  if (hash.startsWith('live/')) {
    const [, gameId, mode] = hash.split('/');
    if (gameId) return ctx.navigate('live-game', { gameId: decodeURIComponent(gameId), mode: mode || 'pitch' });
  }
  if (hash.startsWith('scorebook/')) {
    const [, gameId] = hash.split('/');
    if (gameId) return ctx.navigate('scorebook', { gameId: decodeURIComponent(gameId) });
  }
  if (hash === 'teams') return ctx.navigate('teams');
  if (hash === 'new-game') return ctx.navigate('new-game');
  return ctx.navigate('home');
}

async function boot() {
  await ensureStarterData();
  await initThemeAndAccent();
  updateConnectivityBadge();

  if (updateBtn) {
    updateBtn.innerHTML = icon('update', 19);
    updateBtn.addEventListener('click', openGitHubUpdaterSheet);
  }

  document.getElementById('nav-brand')?.addEventListener('click', () => ctx.navigate('home'));
  document.querySelectorAll('[data-route]').forEach(btn => {
    btn.addEventListener('click', () => ctx.navigate(btn.dataset.route));
  });

  window.addEventListener('hashchange', routeFromHash);
  routeFromHash();

  if (window.AndroidNative) {
    window.print = () => {
      window.AndroidNative.printScorebook(document.title || 'Diamond_Scorekeeper');
    };
    window.__handleAndroidBack = () => {
      if (!modalRoot.classList.contains('hidden')) {
        ctx.closeModal();
        return true;
      }
      const hash = window.location.hash.replace(/^#/, '');
      if (hash.startsWith('scorebook/')) {
        const [, gameId] = hash.split('/');
        if (gameId) {
          ctx.navigate('live-game', { gameId: decodeURIComponent(gameId), mode: 'pitch' });
          return true;
        }
      }
      if (hash && hash !== 'home') {
        ctx.navigate('home');
        return true;
      }
      return false;
    };
  } else if ('serviceWorker' in navigator && window.location.protocol.startsWith('http')) {
    let refreshing = false;
    const hadController = Boolean(navigator.serviceWorker.controller);
    navigator.serviceWorker.addEventListener('controllerchange', () => {
      if (hadController && !refreshing) {
        refreshing = true;
        window.location.reload();
      }
    });
    navigator.serviceWorker.register('./sw.js').then((reg) => reg.update()).catch(() => {});
  }
}

boot();
