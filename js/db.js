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
  const seeded = await getSetting('starterSeeded', false);
  if (seeded) return;
  const existing = await getAllTeams();
  if (existing.length > 0) {
    await setSetting('starterSeeded', true);
    return;
  }

  const sampleTeams = [
    {
      id: 'team_bb_hawks',
      name: 'Valley Hawks 11U',
      shortName: 'HAWKS',
      sport: 'baseball',
      division: '11U / Majors',
      color: '#1d4ed8',
      players: [
        { id: 'p_h1', number: '7', name: 'Mason Miller', bats: 'R', throws: 'R', age: 11, primaryPos: 'SS', secondaryPos: 'P' },
        { id: 'p_h2', number: '12', name: 'Carter Reed', bats: 'L', throws: 'L', age: 11, primaryPos: 'CF', secondaryPos: 'P' },
        { id: 'p_h3', number: '24', name: 'Liam Brooks', bats: 'R', throws: 'R', age: 11, primaryPos: '1B', secondaryPos: '3B' },
        { id: 'p_h4', number: '9', name: 'Owen Snyder', bats: 'R', throws: 'R', age: 11, primaryPos: 'C', secondaryPos: '3B' },
        { id: 'p_h5', number: '3', name: 'Logan Weaver', bats: 'R', throws: 'R', age: 10, primaryPos: 'P', secondaryPos: '2B' },
        { id: 'p_h6', number: '18', name: 'Eli Kauffman', bats: 'S', throws: 'R', age: 11, primaryPos: '3B', secondaryPos: 'SS' },
        { id: 'p_h7', number: '5', name: 'Noah Hess', bats: 'R', throws: 'R', age: 10, primaryPos: '2B', secondaryPos: 'RF' },
        { id: 'p_h8', number: '14', name: 'Wyatt Zimmerman', bats: 'L', throws: 'R', age: 11, primaryPos: 'LF', secondaryPos: '1B' },
        { id: 'p_h9', number: '21', name: 'Caleb Landis', bats: 'R', throws: 'R', age: 10, primaryPos: 'RF', secondaryPos: 'LF' },
        { id: 'p_h10', number: '10', name: 'Gavin Hostetter', bats: 'R', throws: 'R', age: 10, primaryPos: '2B', secondaryPos: 'LF' }
      ]
    },
    {
      id: 'team_bb_ridge',
      name: 'Ridge Runners 11U',
      shortName: 'RIDGE',
      sport: 'baseball',
      division: '11U / Majors',
      color: '#b91c1c',
      players: [
        { id: 'p_r1', number: '2', name: 'Jackson Keller', bats: 'R', throws: 'R', age: 11, primaryPos: 'CF', secondaryPos: 'SS' },
        { id: 'p_r2', number: '11', name: 'Lucas Martin', bats: 'R', throws: 'R', age: 11, primaryPos: 'SS', secondaryPos: 'P' },
        { id: 'p_r3', number: '27', name: 'Colton Frey', bats: 'L', throws: 'L', age: 11, primaryPos: '1B', secondaryPos: 'P' },
        { id: 'p_r4', number: '8', name: 'Hudson Stoltz', bats: 'R', throws: 'R', age: 11, primaryPos: 'C', secondaryPos: '1B' },
        { id: 'p_r5', number: '16', name: 'Bryce Wagner', bats: 'R', throws: 'R', age: 11, primaryPos: 'P', secondaryPos: '3B' },
        { id: 'p_r6', number: '4', name: 'Aiden Yoder', bats: 'R', throws: 'R', age: 10, primaryPos: '2B', secondaryPos: 'SS' },
        { id: 'p_r7', number: '19', name: 'Dylan Horst', bats: 'R', throws: 'R', age: 11, primaryPos: '3B', secondaryPos: 'LF' },
        { id: 'p_r8', number: '6', name: 'Evan Burkholder', bats: 'L', throws: 'R', age: 10, primaryPos: 'LF', secondaryPos: 'RF' },
        { id: 'p_r9', number: '23', name: 'Parker Shenk', bats: 'R', throws: 'R', age: 10, primaryPos: 'RF', secondaryPos: '2B' },
        { id: 'p_r10', number: '15', name: 'Tanner Good', bats: 'R', throws: 'R', age: 10, primaryPos: 'LF', secondaryPos: 'C' }
      ]
    },
    {
      id: 'team_sb_storm',
      name: 'Keystone Storm 12U',
      shortName: 'STORM',
      sport: 'softball',
      division: '12U Fastpitch',
      color: '#7c3aed',
      players: [
        { id: 'p_s1', number: '4', name: 'Maya Dietrich', bats: 'L', throws: 'R', age: 12, primaryPos: 'CF', secondaryPos: '2B' },
        { id: 'p_s2', number: '11', name: 'Addison Kreider', bats: 'R', throws: 'R', age: 12, primaryPos: 'SS', secondaryPos: '3B' },
        { id: 'p_s3', number: '22', name: 'Claire Becker', bats: 'R', throws: 'R', age: 12, primaryPos: 'P', secondaryPos: '1B' },
        { id: 'p_s4', number: '15', name: 'Hannah Boyer', bats: 'R', throws: 'R', age: 12, primaryPos: 'C', secondaryPos: '3B' },
        { id: 'p_s5', number: '8', name: 'Chloe Nissley', bats: 'L', throws: 'L', age: 11, primaryPos: '1B', secondaryPos: 'RF' },
        { id: 'p_s6', number: '17', name: 'Sadie Metzler', bats: 'R', throws: 'R', age: 12, primaryPos: '3B', secondaryPos: 'C' },
        { id: 'p_s7', number: '3', name: 'Brooke Harnish', bats: 'L', throws: 'R', age: 11, primaryPos: '2B', secondaryPos: 'LF' },
        { id: 'p_s8', number: '9', name: 'Ava Rohrer', bats: 'R', throws: 'R', age: 11, primaryPos: 'LF', secondaryPos: 'CF' },
        { id: 'p_s9', number: '13', name: 'Kenna Eby', bats: 'R', throws: 'R', age: 11, primaryPos: 'RF', secondaryPos: 'P' },
        { id: 'p_s10', number: '6', name: 'Rylee Musser', bats: 'R', throws: 'R', age: 11, primaryPos: 'LF', secondaryPos: '2B' }
      ]
    },
    {
      id: 'team_sb_blazers',
      name: 'Creekside Blazers 12U',
      shortName: 'BLAZE',
      sport: 'softball',
      division: '12U Fastpitch',
      color: '#0d9488',
      players: [
        { id: 'p_b1', number: '1', name: 'Paige Glick', bats: 'L', throws: 'R', age: 12, primaryPos: 'SS', secondaryPos: 'CF' },
        { id: 'p_b2', number: '7', name: 'Kinsley Martin', bats: 'R', throws: 'R', age: 12, primaryPos: '2B', secondaryPos: 'SS' },
        { id: 'p_b3', number: '18', name: 'Ella Groff', bats: 'R', throws: 'R', age: 12, primaryPos: 'P', secondaryPos: '1B' },
        { id: 'p_b4', number: '20', name: 'Natalie Sensenig', bats: 'R', throws: 'R', age: 12, primaryPos: 'C', secondaryPos: '1B' },
        { id: 'p_b5', number: '12', name: 'Gianna Leaman', bats: 'R', throws: 'R', age: 12, primaryPos: '3B', secondaryPos: 'SS' },
        { id: 'p_b6', number: '25', name: 'Kendall Brubaker', bats: 'L', throws: 'L', age: 11, primaryPos: '1B', secondaryPos: 'RF' },
        { id: 'p_b7', number: '5', name: 'Makenna Herr', bats: 'R', throws: 'R', age: 11, primaryPos: 'CF', secondaryPos: 'LF' },
        { id: 'p_b8', number: '14', name: 'Sydney Wenger', bats: 'R', throws: 'R', age: 11, primaryPos: 'LF', secondaryPos: '2B' },
        { id: 'p_b9', number: '10', name: 'Lydia Nolt', bats: 'R', throws: 'R', age: 11, primaryPos: 'RF', secondaryPos: '3B' }
      ]
    }
  ];

  for (const t of sampleTeams) {
    await saveTeam(t);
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
