// MLB & MiLB Directory (All 30 MLB Franchises + Live 150-Team MLB/MiLB Stats API Roster Importer + Starter Offline Pro Rosters)

const MLB_API_BASE = 'https://statsapi.mlb.com/api/v1';

export const PRO_SPORT_LEVELS = [
  { sportId: 1, key: 'MLB', label: 'MLB (30 Clubs)', divisionTag: 'MLB' },
  { sportId: 11, key: 'AAA', label: 'Triple-A (30 Affiliates)', divisionTag: 'MiLB Triple-A' },
  { sportId: 12, key: 'AA', label: 'Double-A (30 Affiliates)', divisionTag: 'MiLB Double-A' },
  { sportId: 13, key: 'A+', label: 'High-A (30 Affiliates)', divisionTag: 'MiLB High-A' },
  { sportId: 14, key: 'A', label: 'Single-A (30 Affiliates)', divisionTag: 'MiLB Single-A' }
];

// Built-in offline catalog of all 30 MLB Clubs (official statsapi IDs) so browsing & org filtering works offline too
export const OFFLINE_MLB_30 = [
  { mlbId: 109, name: 'Arizona Diamondbacks', abbr: 'AZ', div: 'NL West', color: '#a71930' },
  { mlbId: 144, name: 'Atlanta Braves', abbr: 'ATL', div: 'NL East', color: '#ce1141' },
  { mlbId: 110, name: 'Baltimore Orioles', abbr: 'BAL', div: 'AL East', color: '#df4601' },
  { mlbId: 111, name: 'Boston Red Sox', abbr: 'BOS', div: 'AL East', color: '#bd3039' },
  { mlbId: 112, name: 'Chicago Cubs', abbr: 'CHC', div: 'NL Central', color: '#0e3386' },
  { mlbId: 145, name: 'Chicago White Sox', abbr: 'CWS', div: 'AL Central', color: '#27251f' },
  { mlbId: 113, name: 'Cincinnati Reds', abbr: 'CIN', div: 'NL Central', color: '#c6011f' },
  { mlbId: 114, name: 'Cleveland Guardians', abbr: 'CLE', div: 'AL Central', color: '#00385d' },
  { mlbId: 115, name: 'Colorado Rockies', abbr: 'COL', div: 'NL West', color: '#333366' },
  { mlbId: 116, name: 'Detroit Tigers', abbr: 'DET', div: 'AL Central', color: '#0c2340' },
  { mlbId: 117, name: 'Houston Astros', abbr: 'HOU', div: 'AL West', color: '#eb6e1f' },
  { mlbId: 118, name: 'Kansas City Royals', abbr: 'KC', div: 'AL Central', color: '#004687' },
  { mlbId: 108, name: 'Los Angeles Angels', abbr: 'LAA', div: 'AL West', color: '#ba0021' },
  { mlbId: 119, name: 'Los Angeles Dodgers', abbr: 'LAD', div: 'NL West', color: '#005a9c' },
  { mlbId: 146, name: 'Miami Marlins', abbr: 'MIA', div: 'NL East', color: '#00a3e0' },
  { mlbId: 158, name: 'Milwaukee Brewers', abbr: 'MIL', div: 'NL Central', color: '#12284b' },
  { mlbId: 142, name: 'Minnesota Twins', abbr: 'MIN', div: 'AL Central', color: '#002b5c' },
  { mlbId: 121, name: 'New York Mets', abbr: 'NYM', div: 'NL East', color: '#002d72' },
  { mlbId: 147, name: 'New York Yankees', abbr: 'NYY', div: 'AL East', color: '#003087' },
  { mlbId: 133, name: 'Athletics', abbr: 'ATH', div: 'AL West', color: '#003831' },
  { mlbId: 143, name: 'Philadelphia Phillies', abbr: 'PHI', div: 'NL East', color: '#e81828' },
  { mlbId: 134, name: 'Pittsburgh Pirates', abbr: 'PIT', div: 'NL Central', color: '#27251f' },
  { mlbId: 135, name: 'San Diego Padres', abbr: 'SD', div: 'NL West', color: '#2f241d' },
  { mlbId: 137, name: 'San Francisco Giants', abbr: 'SF', div: 'NL West', color: '#fd5a1e' },
  { mlbId: 136, name: 'Seattle Mariners', abbr: 'SEA', div: 'AL West', color: '#0c2c56' },
  { mlbId: 138, name: 'St. Louis Cardinals', abbr: 'STL', div: 'NL Central', color: '#c41e3a' },
  { mlbId: 139, name: 'Tampa Bay Rays', abbr: 'TB', div: 'AL East', color: '#092c5c' },
  { mlbId: 140, name: 'Texas Rangers', abbr: 'TEX', div: 'AL West', color: '#003278' },
  { mlbId: 141, name: 'Toronto Blue Jays', abbr: 'TOR', div: 'AL East', color: '#134a8e' },
  { mlbId: 120, name: 'Washington Nationals', abbr: 'WSH', div: 'NL East', color: '#ab0003' }
];

// Starter offline pro rosters (MLB + PA MiLB clubs) ready out of the box with zero internet
export const STARTER_PRO_TEAMS = [
  {
    id: 'team_mlb_143',
    mlbId: 143,
    sportId: 1,
    proLevel: 'MLB',
    name: 'Philadelphia Phillies',
    shortName: 'PHI',
    sport: 'baseball',
    division: 'MLB • NL East',
    color: '#e81828',
    players: [
      { id: 'mlb_p_schwarber', number: '12', name: 'Kyle Schwarber', bats: 'L', throws: 'R', age: 33, primaryPos: 'DH', secondaryPos: 'LF' },
      { id: 'mlb_p_turner', number: '7', name: 'Trea Turner', bats: 'R', throws: 'R', age: 33, primaryPos: 'SS', secondaryPos: '' },
      { id: 'mlb_p_harper', number: '3', name: 'Bryce Harper', bats: 'L', throws: 'R', age: 34, primaryPos: '1B', secondaryPos: 'DH' },
      { id: 'mlb_p_bohm', number: '28', name: 'Alec Bohm', bats: 'R', throws: 'R', age: 30, primaryPos: '3B', secondaryPos: '1B' },
      { id: 'mlb_p_stott', number: '5', name: 'Bryson Stott', bats: 'L', throws: 'R', age: 29, primaryPos: '2B', secondaryPos: 'SS' },
      { id: 'mlb_p_realmuto', number: '10', name: 'J.T. Realmuto', bats: 'R', throws: 'R', age: 35, primaryPos: 'C', secondaryPos: '' },
      { id: 'mlb_p_marsh', number: '16', name: 'Brandon Marsh', bats: 'L', throws: 'R', age: 28, primaryPos: 'LF', secondaryPos: 'CF' },
      { id: 'mlb_p_castellanos', number: '8', name: 'Nick Castellanos', bats: 'R', throws: 'R', age: 34, primaryPos: 'RF', secondaryPos: '' },
      { id: 'mlb_p_rojas', number: '18', name: 'Johan Rojas', bats: 'R', throws: 'R', age: 26, primaryPos: 'CF', secondaryPos: '' },
      // Bench
      { id: 'mlb_p_sosa', number: '33', name: 'Edmundo Sosa', bats: 'R', throws: 'R', age: 30, primaryPos: 'SS', secondaryPos: '3B' },
      { id: 'mlb_p_marchan', number: '13', name: 'Rafael Marchán', bats: 'S', throws: 'R', age: 27, primaryPos: 'C', secondaryPos: '' },
      { id: 'mlb_p_wilson', number: '37', name: 'Weston Wilson', bats: 'R', throws: 'R', age: 31, primaryPos: 'LF', secondaryPos: '2B' },
      // Rotation & Bullpen
      { id: 'mlb_p_wheeler', number: '45', name: 'Zack Wheeler', bats: 'L', throws: 'R', age: 36, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_p_nola', number: '27', name: 'Aaron Nola', bats: 'R', throws: 'R', age: 33, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_p_sanchez', number: '61', name: 'Cristopher Sánchez', bats: 'L', throws: 'L', age: 29, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_p_suarez', number: '55', name: 'Ranger Suárez', bats: 'L', throws: 'L', age: 31, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_p_strahm', number: '25', name: 'Matt Strahm', bats: 'R', throws: 'L', age: 34, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_p_alvarado', number: '46', name: 'José Alvarado', bats: 'L', throws: 'L', age: 31, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_p_kerkering', number: '50', name: 'Orion Kerkering', bats: 'R', throws: 'R', age: 25, primaryPos: 'P', secondaryPos: '' }
    ]
  },
  {
    id: 'team_mlb_134',
    mlbId: 134,
    sportId: 1,
    proLevel: 'MLB',
    name: 'Pittsburgh Pirates',
    shortName: 'PIT',
    sport: 'baseball',
    division: 'MLB • NL Central',
    color: '#27251f',
    players: [
      { id: 'mlb_pit_cruz', number: '15', name: 'Oneil Cruz', bats: 'L', throws: 'R', age: 28, primaryPos: 'CF', secondaryPos: 'SS' },
      { id: 'mlb_pit_reynolds', number: '10', name: 'Bryan Reynolds', bats: 'S', throws: 'R', age: 31, primaryPos: 'LF', secondaryPos: 'RF' },
      { id: 'mlb_pit_gonzales', number: '39', name: 'Nick Gonzales', bats: 'R', throws: 'R', age: 27, primaryPos: '2B', secondaryPos: 'SS' },
      { id: 'mlb_pit_bart', number: '14', name: 'Joey Bart', bats: 'R', throws: 'R', age: 29, primaryPos: 'C', secondaryPos: 'DH' },
      { id: 'mlb_pit_hayes', number: '13', name: "Ke'Bryan Hayes", bats: 'R', throws: 'R', age: 29, primaryPos: '3B', secondaryPos: '' },
      { id: 'mlb_pit_horwitz', number: '2', name: 'Spencer Horwitz', bats: 'L', throws: 'R', age: 29, primaryPos: '1B', secondaryPos: '2B' },
      { id: 'mlb_pit_mccutchen', number: '22', name: 'Andrew McCutchen', bats: 'R', throws: 'R', age: 39, primaryPos: 'DH', secondaryPos: 'RF' },
      { id: 'mlb_pit_suwinski', number: '65', name: 'Jack Suwinski', bats: 'L', throws: 'L', age: 28, primaryPos: 'RF', secondaryPos: 'CF' },
      { id: 'mlb_pit_ikf', number: '7', name: 'Isiah Kiner-Falefa', bats: 'R', throws: 'R', age: 31, primaryPos: 'SS', secondaryPos: '3B' },
      // Bench
      { id: 'mlb_pit_davis', number: '32', name: 'Henry Davis', bats: 'R', throws: 'R', age: 27, primaryPos: 'C', secondaryPos: 'RF' },
      { id: 'mlb_pit_triolo', number: '19', name: 'Jared Triolo', bats: 'R', throws: 'R', age: 28, primaryPos: '3B', secondaryPos: '1B' },
      // Rotation & Bullpen
      { id: 'mlb_pit_skenes', number: '30', name: 'Paul Skenes', bats: 'R', throws: 'R', age: 24, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_pit_keller', number: '23', name: 'Mitch Keller', bats: 'R', throws: 'R', age: 30, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_pit_jones', number: '37', name: 'Jared Jones', bats: 'L', throws: 'R', age: 25, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_pit_bednar', number: '51', name: 'David Bednar', bats: 'L', throws: 'R', age: 32, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_pit_holderman', number: '35', name: 'Colin Holderman', bats: 'R', throws: 'R', age: 31, primaryPos: 'P', secondaryPos: '' },
      { id: 'mlb_pit_santana', number: '60', name: 'Dennis Santana', bats: 'R', throws: 'R', age: 30, primaryPos: 'P', secondaryPos: '' }
    ]
  },
  {
    id: 'team_milb_1410',
    mlbId: 1410,
    sportId: 11,
    proLevel: 'AAA',
    parentOrgName: 'Philadelphia Phillies',
    name: 'Lehigh Valley IronPigs (AAA)',
    shortName: 'LHV',
    sport: 'baseball',
    division: 'MiLB Triple-A • International League',
    color: '#8b0000',
    players: [
      { id: 'lhv_1', number: '4', name: 'Justin Crawford', bats: 'L', throws: 'R', age: 22, primaryPos: 'CF', secondaryPos: '' },
      { id: 'lhv_2', number: '9', name: 'Aidan Miller', bats: 'R', throws: 'R', age: 22, primaryPos: 'SS', secondaryPos: '3B' },
      { id: 'lhv_3', number: '21', name: 'Otto Kemp', bats: 'R', throws: 'R', age: 26, primaryPos: '3B', secondaryPos: '2B' },
      { id: 'lhv_4', number: '24', name: 'Darick Hall', bats: 'L', throws: 'R', age: 30, primaryPos: '1B', secondaryPos: 'DH' },
      { id: 'lhv_5', number: '11', name: 'Garrett Stubbs', bats: 'L', throws: 'R', age: 33, primaryPos: 'C', secondaryPos: '' },
      { id: 'lhv_6', number: '17', name: 'Cal Stevenson', bats: 'L', throws: 'L', age: 29, primaryPos: 'RF', secondaryPos: 'CF' },
      { id: 'lhv_7', number: '6', name: 'Buddy Kennedy', bats: 'R', throws: 'R', age: 27, primaryPos: '2B', secondaryPos: 'LF' },
      { id: 'lhv_8', number: '15', name: 'Gabriel Rincones Jr.', bats: 'L', throws: 'R', age: 25, primaryPos: 'LF', secondaryPos: 'RF' },
      { id: 'lhv_9', number: '29', name: 'Kody Clemens', bats: 'L', throws: 'R', age: 30, primaryPos: 'DH', secondaryPos: '1B' },
      { id: 'lhv_10', number: '31', name: 'Andrew Painter', bats: 'R', throws: 'R', age: 23, primaryPos: 'P', secondaryPos: '' },
      { id: 'lhv_11', number: '38', name: 'Mick Abel', bats: 'R', throws: 'R', age: 25, primaryPos: 'P', secondaryPos: '' },
      { id: 'lhv_12', number: '43', name: 'Seth Johnson', bats: 'R', throws: 'R', age: 27, primaryPos: 'P', secondaryPos: '' },
      { id: 'lhv_13', number: '47', name: 'Max Lazar', bats: 'R', throws: 'R', age: 27, primaryPos: 'P', secondaryPos: '' }
    ]
  },
  {
    id: 'team_milb_452',
    mlbId: 452,
    sportId: 12,
    proLevel: 'AA',
    parentOrgName: 'Pittsburgh Pirates',
    name: 'Altoona Curve (AA)',
    shortName: 'ALT',
    sport: 'baseball',
    division: 'MiLB Double-A • Eastern League',
    color: '#991b1b',
    players: [
      { id: 'alt_1', number: '3', name: 'Termarr Johnson', bats: 'L', throws: 'R', age: 22, primaryPos: '2B', secondaryPos: 'SS' },
      { id: 'alt_2', number: '12', name: 'Jack Brannigan', bats: 'R', throws: 'R', age: 25, primaryPos: '3B', secondaryPos: 'SS' },
      { id: 'alt_3', number: '8', name: 'Mitch Jebb', bats: 'L', throws: 'R', age: 24, primaryPos: 'SS', secondaryPos: 'CF' },
      { id: 'alt_4', number: '25', name: 'Shawn Ross', bats: 'R', throws: 'R', age: 26, primaryPos: 'C', secondaryPos: '1B' },
      { id: 'alt_5', number: '18', name: 'nick Cimillo', bats: 'R', throws: 'R', age: 26, primaryPos: '1B', secondaryPos: 'DH' },
      { id: 'alt_6', number: '7', name: 'Lonnie White Jr.', bats: 'R', throws: 'R', age: 23, primaryPos: 'CF', secondaryPos: 'RF' },
      { id: 'alt_7', number: '14', name: 'Hudson Head', bats: 'L', throws: 'L', age: 25, primaryPos: 'LF', secondaryPos: 'RF' },
      { id: 'alt_8', number: '22', name: 'Tres Gonzalez', bats: 'L', throws: 'L', age: 25, primaryPos: 'RF', secondaryPos: 'LF' },
      { id: 'alt_9', number: '34', name: 'abrahan Gutierrez', bats: 'R', throws: 'R', age: 26, primaryPos: 'DH', secondaryPos: 'C' },
      { id: 'alt_10', number: '28', name: 'Bubba Chandler', bats: 'S', throws: 'R', age: 24, primaryPos: 'P', secondaryPos: '' },
      { id: 'alt_11', number: '33', name: 'Thomas Harrington', bats: 'R', throws: 'R', age: 24, primaryPos: 'P', secondaryPos: '' },
      { id: 'alt_12', number: '41', name: 'Anthony Solometo', bats: 'L', throws: 'L', age: 23, primaryPos: 'P', secondaryPos: '' }
    ].map(p => ({ ...p, name: p.name.replace(/\b[a-z]/g, c => c.toUpperCase()) }))
  }
];

let cachedDirectory = null;

/**
 * Fetches all 30 MLB + 120 MiLB teams (150 total) from official MLB Stats API.
 * Falls back to offline 30-MLB catalog if network is unavailable.
 */
export async function fetchProTeamsDirectory() {
  if (cachedDirectory) return cachedDirectory;
  try {
    const res = await fetch(`${MLB_API_BASE}/teams?sportIds=1,11,12,13,14&activeStatus=Y`);
    if (!res.ok) throw new Error(`HTTP ${res.status}`);
    const data = await res.json();
    const levelMap = Object.fromEntries(PRO_SPORT_LEVELS.map(l => [l.sportId, l]));

    const teams = (data.teams || []).map(t => {
      const sportId = t.sport?.id || 1;
      const lvl = levelMap[sportId] || PRO_SPORT_LEVELS[0];
      const offlineMatch = OFFLINE_MLB_30.find(o => o.mlbId === t.id);
      return {
        mlbId: t.id,
        sportId,
        proLevel: lvl.key,
        name: sportId === 1 ? t.name : `${t.name} (${lvl.key})`,
        rawName: t.name,
        shortName: (t.abbreviation || t.teamName || t.name).slice(0, 6).toUpperCase(),
        leagueName: t.league?.name || '',
        divisionName: t.division?.name || t.league?.name || lvl.divisionTag,
        parentOrgId: t.parentOrgId || (sportId === 1 ? t.id : null),
        parentOrgName: t.parentOrgName || (sportId === 1 ? t.name : ''),
        color: offlineMatch?.color || (sportId === 1 ? '#1e3a8a' : '#7c2d12')
      };
    }).sort((a, b) => (a.sportId - b.sportId) || a.name.localeCompare(b.name));

    cachedDirectory = { online: true, teams };
    return cachedDirectory;
  } catch {
    const fallback = OFFLINE_MLB_30.map(o => ({
      mlbId: o.mlbId,
      sportId: 1,
      proLevel: 'MLB',
      name: o.name,
      rawName: o.name,
      shortName: o.abbr,
      leagueName: o.div.split(' ')[0],
      divisionName: o.div,
      parentOrgId: o.mlbId,
      parentOrgName: o.name,
      color: o.color
    }));
    return { online: false, teams: fallback };
  }
}

/**
 * Fetches live active / 40Man / fullRoster for any MLB or MiLB team and normalizes it
 * into a Diamond Scorekeeper offline team object. Automatically falls back to fullRoster
 * during the offseason if active roster has fewer than 9 players.
 */
export async function fetchAndNormalizeProRoster(dirTeam, preferredRosterType = 'active') {
  const tryTypes = preferredRosterType === 'active'
    ? ['active', '40Man', 'fullRoster']
    : [preferredRosterType, 'fullRoster', 'active'];

  let rawRoster = [];
  let usedType = preferredRosterType;

  for (const rType of tryTypes) {
    try {
      const url = `${MLB_API_BASE}/teams/${dirTeam.mlbId}/roster?rosterType=${encodeURIComponent(rType)}&hydrate=person`;
      const res = await fetch(url);
      if (!res.ok) continue;
      const data = await res.json();
      if (Array.isArray(data.roster) && data.roster.length >= 9) {
        rawRoster = data.roster;
        usedType = rType;
        break;
      }
      if (Array.isArray(data.roster) && data.roster.length > rawRoster.length) {
        rawRoster = data.roster;
        usedType = rType;
      }
    } catch {
      // Try next fallback type
    }
  }

  if (!rawRoster.length) {
    throw new Error(`Could not load roster for ${dirTeam.name}. Check your internet connection to sync live rosters.`);
  }

  let ofRotate = 0;
  const ofSpots = ['LF', 'CF', 'RF'];
  let ifRotate = 0;
  const ifSpots = ['2B', 'SS', '3B', '1B'];

  const players = rawRoster.map((entry, idx) => {
    const person = entry.person || {};
    const posAbbr = entry.position?.abbreviation || 'OF';
    let primaryPos = posAbbr;
    let secondaryPos = '';
    let isTwoWay = false;

    if (posAbbr === 'TWP') {
      primaryPos = 'DH';
      secondaryPos = 'P';
      isTwoWay = true;
    } else if (posAbbr === 'OF') {
      primaryPos = ofSpots[ofRotate % 3];
      secondaryPos = ofSpots[(ofRotate + 1) % 3];
      ofRotate++;
    } else if (posAbbr === 'IF' || posAbbr === 'UTL') {
      primaryPos = ifSpots[ifRotate % 4];
      secondaryPos = ifSpots[(ifRotate + 1) % 4];
      ifRotate++;
    } else if (['RHS', 'LHS', 'RHR', 'LHR', 'SP', 'RP', 'CP'].includes(posAbbr)) {
      primaryPos = 'P';
    }

    return {
      id: `mlb_pl_${person.id || (dirTeam.mlbId + '_' + idx)}`,
      mlbPersonId: person.id || null,
      number: entry.jerseyNumber || String(idx + 1),
      name: person.fullName || `Player ${idx + 1}`,
      age: Number(person.currentAge) || 25,
      bats: person.batSide?.code || 'R',
      throws: person.pitchHand?.code || 'R',
      primaryPos,
      secondaryPos,
      isTwoWay
    };
  });

  // Sort position players first, pitchers second so pre-game lineup builder picks 9 hitters cleanly
  players.sort((a, b) => {
    const aIsP = a.primaryPos === 'P' ? 1 : 0;
    const bIsP = b.primaryPos === 'P' ? 1 : 0;
    if (aIsP !== bIsP) return aIsP - bIsP;
    return (Number(a.number) || 99) - (Number(b.number) || 99);
  });

  const idPrefix = dirTeam.sportId === 1 ? 'team_mlb' : 'team_milb';
  const orgSuffix = dirTeam.sportId !== 1 && dirTeam.parentOrgName ? ` • ${dirTeam.parentOrgName}` : '';

  return {
    id: `${idPrefix}_${dirTeam.mlbId}`,
    mlbId: dirTeam.mlbId,
    sportId: dirTeam.sportId,
    proLevel: dirTeam.proLevel,
    parentOrgName: dirTeam.parentOrgName || '',
    name: dirTeam.name,
    shortName: dirTeam.shortName,
    sport: 'baseball',
    division: `${dirTeam.proLevel} • ${dirTeam.divisionName}${orgSuffix} (${usedType})`,
    color: dirTeam.color || '#1e3a8a',
    players
  };
}
