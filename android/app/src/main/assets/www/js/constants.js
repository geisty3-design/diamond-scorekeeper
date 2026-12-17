// Core constants: Sport presets (Youth, Softball, MLB & MiLB), Pitch Smart tables, positions, and outcome definitions

export const POSITIONS = [
  { num: 1, code: 'P', name: 'Pitcher' },
  { num: 2, code: 'C', name: 'Catcher' },
  { num: 3, code: '1B', name: 'First Base' },
  { num: 4, code: '2B', name: 'Second Base' },
  { num: 5, code: '3B', name: 'Third Base' },
  { num: 6, code: 'SS', name: 'Shortstop' },
  { num: 7, code: 'LF', name: 'Left Field' },
  { num: 8, code: 'CF', name: 'Center Field' },
  { num: 9, code: 'RF', name: 'Right Field' },
  { num: 10, code: 'SF', name: 'Short Fielder / 4th OF' }
];

export const CODE_TO_POS_NUM = Object.fromEntries(POSITIONS.map(p => [p.code, p.num]));
export const NUM_TO_POS_CODE = Object.fromEntries(POSITIONS.map(p => [p.num, p.code]));

export const DEFAULT_PITCH_RULES = {
  ageMaxes: [
    { minAge: 6, maxAge: 8, maxPitches: 50, label: 'League Age 7–8' },
    { minAge: 9, maxAge: 10, maxPitches: 75, label: 'League Age 9–10' },
    { minAge: 11, maxAge: 12, maxPitches: 85, label: 'League Age 11–12' },
    { minAge: 13, maxAge: 16, maxPitches: 95, label: 'League Age 13–16' },
    { minAge: 17, maxAge: 22, maxPitches: 105, label: 'League Age 17–18+' },
    { minAge: 23, maxAge: 60, maxPitches: 125, label: 'Pro / Adult Advisory' }
  ],
  restTiers: [
    { min: 1, max: 20, restDays: 0, label: '1–20 pitches (0 days rest)' },
    { min: 21, max: 35, restDays: 1, label: '21–35 pitches (1 calendar day)' },
    { min: 36, max: 50, restDays: 2, label: '36–50 pitches (2 calendar days)' },
    { min: 51, max: 65, restDays: 3, label: '51–65 pitches (3 calendar days)' },
    { min: 66, max: 999, restDays: 4, label: '66+ pitches (4 calendar days)' }
  ],
  warnBuffer: 5
};

export const RULE_PRESETS = [
  {
    id: 'mlb-regular',
    sport: 'baseball',
    level: 'mlb',
    name: 'MLB — Official Regular Season (9 Innings)',
    badge: 'MLB',
    rules: {
      innings: 9,
      lineupMode: 'dh', // Universal DH (9 batters, SP does not bat unless twoWayDH)
      twoWayDH: true, // Ohtani rule enabled
      allowReEntry: false,
      freeDefensiveSubs: false,
      fourOutfielders: false,
      runCapPerInning: 0,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: true,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: false,
      tiebreakerRunnerOn2nd: true, // 10th+ inning automatic runner on 2nd
      mercyRules: [],
      trackPitchLimits: false,
      // Pro MLB / MiLB Rule Mechanics
      proRules: true,
      threeBatterMinimum: true,
      autoIBBZeroPitches: true,
      disengagementLimit: 2, // 2 step-offs/pickoffs per PA; 3rd failed = Balk
      moundVisitLimit: 4, // +1 in extra innings
      absChallengeLimit: 2, // Retained if successful
      replayChallengeLimit: 1, // Retained if successful (+1 in extras if 0)
      pitchClockEmptySec: 15,
      pitchClockRunnersSec: 18,
      shiftRestrictions: true,
      timeLimitMinutes: 0
    }
  },
  {
    id: 'mlb-postseason',
    sport: 'baseball',
    level: 'mlb',
    name: 'MLB — Official Postseason (No Extra-Inn Ghost Runner)',
    badge: 'MLB Postseason',
    rules: {
      innings: 9,
      lineupMode: 'dh',
      twoWayDH: true,
      allowReEntry: false,
      freeDefensiveSubs: false,
      fourOutfielders: false,
      runCapPerInning: 0,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: true,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: false,
      tiebreakerRunnerOn2nd: false, // Postseason plays straight extra innings!
      mercyRules: [],
      trackPitchLimits: false,
      proRules: true,
      threeBatterMinimum: true,
      autoIBBZeroPitches: true,
      disengagementLimit: 2,
      moundVisitLimit: 5,
      absChallengeLimit: 2,
      replayChallengeLimit: 2,
      pitchClockEmptySec: 15,
      pitchClockRunnersSec: 18,
      shiftRestrictions: true,
      timeLimitMinutes: 0
    }
  },
  {
    id: 'milb-9inn',
    sport: 'baseball',
    level: 'milb',
    name: 'MiLB — Official AAA / AA / A+ / A (9 Innings)',
    badge: 'MiLB 9-Inn',
    rules: {
      innings: 9,
      lineupMode: 'dh',
      twoWayDH: true,
      allowReEntry: false,
      freeDefensiveSubs: false,
      fourOutfielders: false,
      runCapPerInning: 0,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: true,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: false,
      tiebreakerRunnerOn2nd: true,
      mercyRules: [],
      trackPitchLimits: false,
      proRules: true,
      threeBatterMinimum: true,
      autoIBBZeroPitches: true,
      disengagementLimit: 2,
      moundVisitLimit: 5,
      absChallengeLimit: 2,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 15,
      pitchClockRunnersSec: 18,
      shiftRestrictions: true,
      timeLimitMinutes: 0
    }
  },
  {
    id: 'milb-7inn-dh',
    sport: 'baseball',
    level: 'milb',
    name: 'MiLB — Official Doubleheader (7 Innings)',
    badge: 'MiLB 7-Inn DH',
    rules: {
      innings: 7,
      lineupMode: 'dh',
      twoWayDH: true,
      allowReEntry: false,
      freeDefensiveSubs: false,
      fourOutfielders: false,
      runCapPerInning: 0,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: true,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: false,
      tiebreakerRunnerOn2nd: true, // Starts in 8th inning
      mercyRules: [],
      trackPitchLimits: false,
      proRules: true,
      threeBatterMinimum: true,
      autoIBBZeroPitches: true,
      disengagementLimit: 2,
      moundVisitLimit: 4,
      absChallengeLimit: 2,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 15,
      pitchClockRunnersSec: 18,
      shiftRestrictions: true,
      timeLimitMinutes: 0
    }
  },
  {
    id: 'bb-ll-majors',
    sport: 'baseball',
    level: 'youth',
    name: 'Baseball — Little League / 46-60 (9U–12U)',
    badge: 'Baseball 9U–12U',
    rules: {
      innings: 6,
      lineupMode: 'continuous',
      twoWayDH: false,
      allowReEntry: true,
      freeDefensiveSubs: true,
      fourOutfielders: false,
      runCapPerInning: 5,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: false,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: true,
      tiebreakerRunnerOn2nd: true,
      mercyRules: [
        { inning: 4, diff: 10 },
        { inning: 5, diff: 8 }
      ],
      trackPitchLimits: true,
      proRules: false,
      threeBatterMinimum: false,
      autoIBBZeroPitches: true,
      disengagementLimit: 0,
      moundVisitLimit: 0,
      absChallengeLimit: 0,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 0,
      pitchClockRunnersSec: 0,
      shiftRestrictions: false,
      timeLimitMinutes: 105
    }
  },
  {
    id: 'bb-8u-coach',
    sport: 'baseball',
    level: 'youth',
    name: 'Baseball — 8U Coach / Machine Pitch',
    badge: 'Baseball 8U',
    rules: {
      innings: 6,
      lineupMode: 'continuous',
      twoWayDH: false,
      allowReEntry: true,
      freeDefensiveSubs: true,
      fourOutfielders: true,
      runCapPerInning: 5,
      uncappedFinalInning: false,
      coachPitch: true,
      allowWalks: false,
      allowSteals: false,
      allowLeadoffs: false,
      droppedThirdStrike: false,
      infieldFly: false,
      courtesyRunner: true,
      tiebreakerRunnerOn2nd: false,
      mercyRules: [
        { inning: 4, diff: 15 },
        { inning: 5, diff: 10 }
      ],
      trackPitchLimits: false,
      proRules: false,
      threeBatterMinimum: false,
      autoIBBZeroPitches: false,
      disengagementLimit: 0,
      moundVisitLimit: 0,
      absChallengeLimit: 0,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 0,
      pitchClockRunnersSec: 0,
      shiftRestrictions: false,
      timeLimitMinutes: 90
    }
  },
  {
    id: 'bb-6090',
    sport: 'baseball',
    level: 'hs',
    name: 'Baseball — 50/70 & 60/90 (13U+ / JV / Varsity)',
    badge: 'Baseball 13U+',
    rules: {
      innings: 7,
      lineupMode: 'dh',
      twoWayDH: true,
      allowReEntry: true,
      freeDefensiveSubs: false,
      fourOutfielders: false,
      runCapPerInning: 0,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: true,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: true,
      tiebreakerRunnerOn2nd: false,
      mercyRules: [
        { inning: 5, diff: 10 }
      ],
      trackPitchLimits: true,
      proRules: false,
      threeBatterMinimum: false,
      autoIBBZeroPitches: true,
      disengagementLimit: 0,
      moundVisitLimit: 0,
      absChallengeLimit: 0,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 0,
      pitchClockRunnersSec: 0,
      shiftRestrictions: false,
      timeLimitMinutes: 120
    }
  },
  {
    id: 'sb-10u-rec',
    sport: 'softball',
    level: 'youth',
    name: 'Softball — 8U / 10U Rec Fastpitch',
    badge: 'Softball 8U/10U',
    rules: {
      innings: 6,
      lineupMode: 'continuous',
      twoWayDH: false,
      allowReEntry: true,
      freeDefensiveSubs: true,
      fourOutfielders: true,
      runCapPerInning: 5,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: false,
      droppedThirdStrike: false,
      infieldFly: false,
      courtesyRunner: true,
      tiebreakerRunnerOn2nd: true,
      mercyRules: [
        { inning: 3, diff: 15 },
        { inning: 4, diff: 12 },
        { inning: 5, diff: 8 }
      ],
      trackPitchLimits: false,
      proRules: false,
      threeBatterMinimum: false,
      autoIBBZeroPitches: false,
      disengagementLimit: 0,
      moundVisitLimit: 0,
      absChallengeLimit: 0,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 0,
      pitchClockRunnersSec: 0,
      shiftRestrictions: false,
      timeLimitMinutes: 90
    }
  },
  {
    id: 'sb-12u-plus',
    sport: 'softball',
    level: 'hs',
    name: 'Softball — 12U / 14U+ Travel & HS Fastpitch',
    badge: 'Softball 12U+',
    rules: {
      innings: 7,
      lineupMode: 'dpflex',
      twoWayDH: false,
      allowReEntry: true,
      freeDefensiveSubs: true,
      fourOutfielders: false,
      runCapPerInning: 0,
      uncappedFinalInning: true,
      coachPitch: false,
      allowWalks: true,
      allowSteals: true,
      allowLeadoffs: false,
      droppedThirdStrike: true,
      infieldFly: true,
      courtesyRunner: true,
      tiebreakerRunnerOn2nd: true,
      mercyRules: [
        { inning: 3, diff: 15 },
        { inning: 4, diff: 12 },
        { inning: 5, diff: 8 }
      ],
      trackPitchLimits: false,
      proRules: false,
      threeBatterMinimum: false,
      autoIBBZeroPitches: true,
      disengagementLimit: 0,
      moundVisitLimit: 0,
      absChallengeLimit: 0,
      replayChallengeLimit: 0,
      pitchClockEmptySec: 0,
      pitchClockRunnersSec: 0,
      shiftRestrictions: false,
      timeLimitMinutes: 90
    }
  }
];

export const PLAY_OUTCOMES = {
  hits: [
    { code: '1B', label: 'Single', bases: 1, category: 'hit', ab: true, hit: true },
    { code: '2B', label: 'Double', bases: 2, category: 'hit', ab: true, hit: true },
    { code: '3B', label: 'Triple', bases: 3, category: 'hit', ab: true, hit: true },
    { code: 'HR', label: 'Home Run', bases: 4, category: 'hit', ab: true, hit: true },
    { code: 'BUNT1B', label: 'Bunt 1B', short: '1B', bases: 1, category: 'hit', ab: true, hit: true }
  ],
  freePasses: [
    { code: 'BB', label: 'Walk (BB)', bases: 1, category: 'walk', ab: false, hit: false },
    { code: 'IBB', label: 'Auto Int. Walk', bases: 1, category: 'walk', ab: false, hit: false },
    { code: 'HBP', label: 'Hit By Pitch', bases: 1, category: 'hbp', ab: false, hit: false },
    { code: 'CI', label: "Catcher's Int.", bases: 1, category: 'ci', ab: false, hit: false }
  ],
  outs: [
    { code: 'K', label: 'Strikeout Swinging', short: 'K', outs: 1, category: 'strikeout', ab: true },
    { code: 'KC', label: 'Strikeout Looking', short: 'ꓘ', outs: 1, category: 'strikeout', ab: true },
    { code: 'GO', label: 'Ground Out', outs: 1, category: 'out', ab: true, needsFielders: true, defaultNotation: '6-3' },
    { code: 'FO', label: 'Fly Out', outs: 1, category: 'out', ab: true, needsFielders: true, defaultNotation: 'F8' },
    { code: 'LO', label: 'Line Out', outs: 1, category: 'out', ab: true, needsFielders: true, defaultNotation: 'L6' },
    { code: 'PO', label: 'Pop Out', outs: 1, category: 'out', ab: true, needsFielders: true, defaultNotation: 'P4' },
    { code: 'IFF', label: 'Infield Fly', outs: 1, category: 'out', ab: true, needsFielders: true, defaultNotation: 'IFF' },
    { code: 'DP', label: 'Double Play', outs: 2, category: 'dp', ab: true, needsFielders: true, defaultNotation: '6-4-3 DP' },
    { code: 'SAC', label: 'Sac Bunt', outs: 1, category: 'sac', ab: false, needsFielders: true, defaultNotation: 'SAC 1-3' },
    { code: 'SF', label: 'Sac Fly', outs: 1, category: 'sf', ab: false, needsFielders: true, defaultNotation: 'SF8' }
  ],
  reachedSpecial: [
    { code: 'ROE', label: 'Reached on Error', short: 'E', bases: 1, category: 'error', ab: true, needsFielders: true, defaultNotation: 'E6' },
    { code: 'FC', label: "Fielder's Choice", short: 'FC', bases: 1, category: 'fc', ab: true, needsFielders: true, defaultNotation: 'FC' },
    { code: 'D3K', label: 'Dropped 3rd Strike (Safe)', short: 'D3K', bases: 1, category: 'd3k', ab: true, strikeoutCredit: true }
  ]
};

export const HIT_LOCATIONS = [
  { id: 'LF', label: 'Left Field', pos: 7 },
  { id: 'LCF', label: 'Left-Center', pos: 8 },
  { id: 'CF', label: 'Center Field', pos: 8 },
  { id: 'RCF', label: 'Right-Center', pos: 8 },
  { id: 'RF', label: 'Right Field', pos: 9 },
  { id: '3B', label: '3rd Base', pos: 5 },
  { id: 'SS', label: 'Shortstop', pos: 6 },
  { id: '2B', label: '2nd Base', pos: 4 },
  { id: '1B', label: '1st Base', pos: 3 },
  { id: 'P', label: 'Pitcher', pos: 1 },
  { id: 'C', label: 'Catcher / Plate', pos: 2 }
];
