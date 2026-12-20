// IndexedDB Persistence Layer for 100% Offline Scorekeeping
import { DEFAULT_PITCH_RULES } from './constants.js';
import { STARTER_PRO_TEAMS } from './proDirectory.js';

const DB_NAME = 'diamond_scorekeeper_db';
const DB_VERSION = 1;

let dbPromise = null;

export function uid(prefix = 'id') {
  return `${prefix}_${Date.now().toString(36)}_${Math.random().toString(36).slice(2, 8)}`;
}

export function openDB() {
  if (dbPromise) return dbPromise;
  dbPromise = new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, DB_VERSION);
    req.onupgradeneeded = (e) => {
      const db = e.target.result;
      if (!db.objectStoreNames.contains('teams')) {
        db.createObjectStore('teams', { keyPath: 'id' });
      }
      if (!db.objectStoreNames.contains('games')) {
        const store = db.createObjectStore('games', { keyPath: 'id' });
        store.createIndex('date', 'date', { unique: false });
      }
      if (!db.objectStoreNames.contains('settings')) {
        db.createObjectStore('settings', { keyPath: 'key' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
  return dbPromise;
}

async function txOp(storeName, mode, fn) {
  const db = await openDB();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(storeName, mode);
    const store = tx.objectStore(storeName);
    const req = fn(store);
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

export async function getAllTeams() {
  const teams = await txOp('teams', 'readonly', s => s.getAll());
  return teams.sort((a, b) => a.name.localeCompare(b.name));
}

export async function getTeam(id) {
  return txOp('teams', 'readonly', s => s.get(id));
}

export async function saveTeam(team) {
  const copy = { ...team, updatedAt: new Date().toISOString() };
  if (!copy.id) copy.id = uid('team');
  await txOp('teams', 'readwrite', s => s.put(copy));
  return copy;
}

export async function deleteTeam(id) {
  return txOp('teams', 'readwrite', s => s.delete(id));
}

export async function getAllGames() {
  const games = await txOp('games', 'readonly', s => s.getAll());
  return games.sort((a, b) => (b.date || '').localeCompare(a.date || ''));
}

export async function getGame(id) {
  return txOp('games', 'readonly', s => s.get(id));
}

export async function saveGame(game) {
  const copy = { ...game, updatedAt: new Date().toISOString() };
  if (!copy.id) copy.id = uid('game');
  await txOp('games', 'readwrite', s => s.put(copy));
  return copy;
}

export async function deleteGame(id) {
  return txOp('games', 'readwrite', s => s.delete(id));
}

export async function getSetting(key, fallback = null) {
  const row = await txOp('settings', 'readonly', s => s.get(key));
  return row ? row.value : fallback;
}

export async function setSetting(key, value) {
  return txOp('settings', 'readwrite', s => s.put({ key, value }));
}

export async function getPitchRules() {
  const custom = await getSetting('pitchRules', null);
  return custom || structuredClone(DEFAULT_PITCH_RULES);
}

export async function savePitchRules(rules) {
  return setSetting('pitchRules', rules);
}

export async function exportBackupJSON() {
  const [teams, games, theme, pitchRules] = await Promise.all([
    getAllTeams(),
    getAllGames(),
    getSetting('theme', 'daylight'),
    getPitchRules()
  ]);
  return JSON.stringify({
    app: 'Diamond Scorekeeper',
    version: 1,
    exportedAt: new Date().toISOString(),
    teams,
    games,
    settings: { theme, pitchRules }
  }, null, 2);
}

export async function importBackupJSON(jsonText) {
  const data = JSON.parse(jsonText);
  if (!data || !Array.isArray(data.teams) || !Array.isArray(data.games)) {
    throw new Error('Invalid Diamond Scorekeeper backup file.');
  }
  for (const t of data.teams) {
    await saveTeam(t);
  }
  for (const g of data.games) {
    await saveGame(g);
  }
  if (data.settings?.pitchRules) {
    await savePitchRules(data.settings.pitchRules);
  }
  if (data.settings?.theme) {
    await setSetting('theme', data.settings.theme);
  }
  return { teams: data.teams.length, games: data.games.length };
}

export async function ensureStarterData() {
  const purged = await getSetting('purgedDemoYouth_v11_1', false);
  if (!purged) {
    const games = await getAllGames();
    const usedIds = new Set();
    for (const g of games) {
      if (g?.away?.teamId) usedIds.add(g.away.teamId);
      if (g?.home?.teamId) usedIds.add(g.home.teamId);
    }
    for (const demoId of ['team_bb_hawks', 'team_bb_ridge', 'team_sb_storm', 'team_sb_blazers']) {
      if (!usedIds.has(demoId)) {
        await deleteTeam(demoId);
      }
    }
    await setSetting('purgedDemoYouth_v11_1', true);
  }
  await setSetting('starterSeeded', true);
  await ensureProStarterData();
}

export async function ensureProStarterData() {
  const proSeeded = await getSetting('proStarterSeeded', false);
  if (proSeeded) return;
  const existing = await getAllTeams();
  const existingIds = new Set(existing.map(t => t.id));
  for (const pt of STARTER_PRO_TEAMS) {
    if (!existingIds.has(pt.id)) {
      await saveTeam(structuredClone(pt));
    }
  }
  await setSetting('proStarterSeeded', true);
}
