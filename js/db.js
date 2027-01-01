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

export async function clearAllVaultStores() {
  await Promise.all([
    txOp('teams', 'readwrite', s => s.clear()),
    txOp('games', 'readwrite', s => s.clear())
  ]);
}

function normalizeAndroidPlayerForWeb(p, idx = 0) {
  const id = p.id || p.playerId || `pl_${idx}_${Math.random().toString(36).slice(2, 6)}`;
  return {
    ...p,
    id,
    playerId: p.playerId || id,
    number: String(p.number ?? idx + 1),
    name: p.name || `Player ${idx + 1}`,
    age: Number(p.age) || 11,
    bats: p.bats || 'R',
    throws: p.throws || p.throwsHand || 'R',
    throwsHand: p.throwsHand || p.throws || 'R',
    primaryPos: p.primaryPos || p.startPos || '',
    secondaryPos: p.secondaryPos || '',
    startPos: p.startPos || p.primaryPos || ''
  };
}

function normalizeImportedTeam(t, idx = 0) {
  const players = Array.isArray(t.players)
    ? t.players.map((p, i) => normalizeAndroidPlayerForWeb(p, i))
    : [];
  const hex = t.color || t.colorHex || '#183829';
  return {
    ...t,
    id: t.id || uid('team'),
    name: t.name || 'Club',
    shortName: (t.shortName || t.name || 'CLUB').slice(0, 8).toUpperCase(),
    sport: t.sport || 'baseball',
    division: t.division || '',
    color: hex,
    colorHex: hex,
    players
  };
}

function normalizeImportedSide(side, fallbackName) {
  if (!side) return { name: fallbackName, shortName: fallbackName.slice(0, 4).toUpperCase(), lineup: [], roster: [], defense: {} };
  const lineup = Array.isArray(side.lineup) ? side.lineup.map((p, i) => normalizeAndroidPlayerForWeb(p, i)) : [];
  const roster = Array.isArray(side.roster) && side.roster.length
    ? side.roster.map((p, i) => normalizeAndroidPlayerForWeb(p, i))
    : [...lineup];
  const hex = side.color || side.colorHex || '#183829';
  return {
    ...side,
    name: side.name || fallbackName,
    shortName: (side.shortName || side.name || fallbackName).slice(0, 8).toUpperCase(),
    color: hex,
    colorHex: hex,
    lineup,
    roster,
    defense: side.defense || {}
  };
}

function normalizeImportedGame(g) {
  return {
    ...g,
    id: g.id || uid('game'),
    sport: g.sport || 'baseball',
    presetId: g.presetId || 'bb-ll-majors',
    rules: g.rules || {},
    date: g.date || new Date().toISOString().slice(0, 10),
    location: g.location || '',
    status: g.status || 'live',
    away: normalizeImportedSide(g.away, 'Visitor'),
    home: normalizeImportedSide(g.home, 'Home'),
    events: Array.isArray(g.events) ? g.events : [],
    redoStack: Array.isArray(g.redoStack) ? g.redoStack : []
  };
}

export async function exportBackupJSON() {
  const [teams, games, theme, pitchRules, rawAndroidSettings] = await Promise.all([
    getAllTeams(),
    getAllGames(),
    getSetting('theme', 'daylight'),
    getPitchRules(),
    getSetting('androidVaultSettings', [])
  ]);
  return JSON.stringify({
    format: 'diamond-scorekeeper-full-vault',
    schemaVersion: 18,
    app: 'Diamond Scorekeeper',
    appVersion: '27.1.0',
    exportedAtIso: new Date().toISOString(),
    teamsCount: teams.length,
    gamesCount: games.length,
    teams,
    games,
    settings: Array.isArray(rawAndroidSettings) && rawAndroidSettings.length
      ? rawAndroidSettings
      : [
          { key: 'theme_mode', value: theme },
          { key: 'pitch_rules_json', value: JSON.stringify(pitchRules) }
        ]
  }, null, 2);
}

/**
 * Wave 10 (v27.0.0): Universal Desktop `.dskbackup` Full-Vault & Legacy JSON Reader.
 * Seamlessly imports Android `.dskbackup` SQLite vaults, single-game handoff packets,
 * and web `.json` backups into IndexedDB with Smart Merge or Full Vault Replace.
 */
export async function importBackupJSON(jsonText, options = {}) {
  const data = JSON.parse(String(jsonText || '').trim());
  if (!data || typeof data !== 'object') {
    throw new Error('Empty or invalid backup file.');
  }

  // Support single-game handoff packets (`diamond_game_handoff`) as well as Full-Vault `.dskbackup`
  let rawTeams = [];
  let rawGames = [];
  if (data.format === 'diamond_game_handoff' && data.game) {
    rawGames = [data.game];
    if (data.awayTeam) rawTeams.push(data.awayTeam);
    if (data.homeTeam) rawTeams.push(data.homeTeam);
  } else if (Array.isArray(data.teams) || Array.isArray(data.games)) {
    rawTeams = Array.isArray(data.teams) ? data.teams : [];
    rawGames = Array.isArray(data.games) ? data.games : [];
  } else {
    throw new Error('Unrecognized Diamond Scorekeeper .dskbackup or JSON format.');
  }

  if (options.replaceAll) {
    await clearAllVaultStores();
  }

  const normalizedTeams = rawTeams.map((t, i) => normalizeImportedTeam(t, i));
  const normalizedGames = rawGames.map(g => normalizeImportedGame(g));

  for (const t of normalizedTeams) {
    await saveTeam(t);
  }
  for (const g of normalizedGames) {
    await saveGame(g);
  }

  let passportCount = 0;
  let practiceCount = 0;
  let meritCount = 0;
  let expenseCount = 0;

  // Decode Android `.dskbackup` settings array (`[{key, value}]`) OR web settings object
  if (Array.isArray(data.settings)) {
    await setSetting('androidVaultSettings', data.settings);
    const sMap = Object.fromEntries(data.settings.map(s => [s.key, s.value]));
    if (sMap.pitch_rules_json) {
      try { await savePitchRules(JSON.parse(sMap.pitch_rules_json)); } catch {}
    }
    const safeCount = (raw) => {
      if (!raw) return 0;
      try { const a = JSON.parse(raw); return Array.isArray(a) ? a.length : 0; } catch { return 0; }
    };
    passportCount = safeCount(sMap.ballpark_passport_json);
    practiceCount = safeCount(sMap.practice_plans_json) + safeCount(sMap.bullpen_logs_json);
    meritCount = safeCount(sMap.merit_badge_records_json) + safeCount(sMap.youth_skill_progress_json);
    expenseCount = safeCount(sMap.team_expenses_json);
  } else if (data.settings && typeof data.settings === 'object') {
    if (data.settings.pitchRules) await savePitchRules(data.settings.pitchRules);
    if (data.settings.theme) await setSetting('theme', data.settings.theme);
  }

  const seasons = Array.from(new Set(normalizedGames.map(g => (g.rules?.seasonTag || (g.date || '').slice(0, 4) || '').trim()).filter(Boolean)));
  const summary = {
    format: data.format || 'json-backup',
    appVersion: data.appVersion || String(data.version || '27.4.0'),
    exportedAtIso: data.exportedAtIso || data.exportedAt || new Date().toISOString(),
    teams: normalizedTeams.length,
    games: normalizedGames.length,
    seasons,
    passportCount,
    practiceCount,
    meritCount,
    expenseCount
  };
  await setSetting('lastVaultSummary', summary);
  return summary;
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
