export type ThemeName = 'night-cyan' | 'ops-neon' | 'daylight-clay';
export type Theme = {
  name: ThemeName;
  ground: string; landuse: string; water: string;
  farmland: string; forest: string; grass: string; urbanLanduse: string;
  buildingLow: string; buildingHigh: string; buildingOpacity: number; contextBuildingOpacity: number;
  roadCasing: string; roadCore: string;
  roadMarking: string; route: string; routeGlow: string; routeAlt: string;
  poi: string; closed: string; workZone: string; routeArrow: string;
  panelBg: string; panelBorder: string; text: string; textDim: string;
  skyTop: string; skyHorizon: string; fog: string;
  light: { color: string; intensity: number; position: [number, number, number] };
};

export const NIGHT_CYAN: Theme = {
  name: 'night-cyan', ground: '#0b1420', landuse: '#192833', water: '#102a36',
  farmland: '#18251f', forest: '#121f19', grass: '#192921', urbanLanduse: '#17212a',
  buildingLow: '#263342', buildingHigh: '#405365', buildingOpacity: 0.97, contextBuildingOpacity: 0.92,
  roadCasing: '#121d27', roadCore: '#8797a6',
  roadMarking: '#c0cbd4', route: '#46aebb', routeGlow: '#58b8c2', routeAlt: '#a27a88',
  poi: '#c49a62', closed: '#bc7776', workZone: '#b99a68', routeArrow: '#dce5e9',
  panelBg: 'rgba(8,16,28,0.90)', panelBorder: 'rgba(126,148,169,0.22)',
  text: '#e4eaf1', textDim: '#99a7b4', skyTop: '#0b1420', skyHorizon: '#687f8c', fog: '#243643',
  light: { color: '#c0ccd2', intensity: 0.54, position: [1.5, 215, 34] },
};

export const OPS_NEON: Theme = {
  ...NIGHT_CYAN, name: 'ops-neon', ground: '#10141e', landuse: '#20252e', water: '#142731',
  farmland: '#1c2822', forest: '#151f1a', grass: '#1d2a22', urbanLanduse: '#1c232d',
  roadCore: '#8d99a5', routeAlt: '#a27a88',
  panelBg: 'rgba(13,16,27,0.91)', panelBorder: 'rgba(155,145,164,0.24)',
  skyHorizon: '#777681', fog: '#30313a', light: { color: '#c3c0c8', intensity: 0.50, position: [1.5, 215, 30] },
};

export const DAYLIGHT_CLAY: Theme = {
  name: 'daylight-clay', ground: '#e9f0fb', landuse: '#d8ead9', water: '#bcd7f2',
  farmland: '#d8e8cf', forest: '#b8d6b8', grass: '#cde4c5', urbanLanduse: '#dbe4f0',
  buildingLow: '#dfe8f6', buildingHigh: '#ffffff', buildingOpacity: 1, contextBuildingOpacity: 0.82,
  roadCasing: '#cfdbee', roadCore: '#f7faff',
  roadMarking: '#ffffff', route: '#17d0ee', routeGlow: '#5ee7ff', routeAlt: '#dc3c9d', poi: '#ff9d1c', closed: '#ff9d1c', workZone: '#ffbf1f', routeArrow: '#8a6fe8',
  panelBg: 'rgba(255,255,255,0.78)', panelBorder: 'rgba(60,110,170,0.25)', text: '#10315a', textDim: '#4d6a8f',
  skyTop: '#cfe3ff', skyHorizon: '#f2f7ff', fog: '#e9f0fb', light: { color: '#ffffff', intensity: 0.55, position: [1.2, 135, 55] },
};

export const THEMES: Record<ThemeName, Theme> = {
  'night-cyan': NIGHT_CYAN,
  'ops-neon': OPS_NEON,
  'daylight-clay': DAYLIGHT_CLAY,
};

export function resolveTheme(name: string): ThemeName {
  return name === 'ops-neon' || name === 'daylight-clay' ? name : 'night-cyan';
}
