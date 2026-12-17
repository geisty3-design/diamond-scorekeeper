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

const APP_VERSION = '4.1.0';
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

function routeFromHash() {
  const hash = window.location.hash.replace(/^#/, '');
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
