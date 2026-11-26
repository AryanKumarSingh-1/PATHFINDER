import '@fontsource/inter/400.css';
import '@fontsource/inter/500.css';
import '@fontsource/inter/600.css';
import './style.css';
import { api, ApiError, type CostMode, type GraphMetadata, type HealthResponse, type NearRoutePlacesResponse, type RouteResponse } from './api';
import type { CityMap, MapLayerState, PickedNode } from './map/map-view';
import type { RoutePreviewState } from './map/route-preview';
import { CompositeGeocoder } from './search/composite-geocoder';
import type { GeocodingResult } from './search/types';
import { resolveTheme, THEMES, type ThemeName } from './theme';
import { formatDistance } from './utils/format';

type ViewName = 'explorer' | 'arena' | 'simulations' | 'places';
type VisualContextMetadata = {
  buildingCount: number; buildingFallbackHeightCount: number; roadWayCount: number;
  laneMarkedRoadWayCount: number; crossingNodeCount: number; bufferKilometers: number;
};
const app = document.querySelector<HTMLDivElement>('#app');
if (!app) throw new Error('Missing #app root element');

app.innerHTML = `
  <main class="app-shell" id="app-shell" data-experience="real-map">
    <div class="map-backdrop" id="map"></div>
    <div class="scene-vignette" aria-hidden="true"></div>
    <header class="topbar">
      <div class="header-left">
        <a class="brand-lockup" href="#explorer" aria-label="PATHFINDER X Explorer">
          <span class="brand-mark" aria-hidden="true"><svg viewBox="0 0 32 38"><path d="M5 4 26 17 5 34V4Z"/><path d="M5 11 18 19 5 28"/><path d="M12 15v9"/></svg></span>
          <span class="brand-copy"><strong>PATHFINDER X</strong><small>URBAN INTELLIGENCE SYSTEM</small></span>
        </a>
        <div class="experience-selector glass" role="group" aria-label="Choose application experience">
          <button class="experience-option is-active" type="button" data-experience="real-map" aria-pressed="true">Real Map</button>
          <button class="experience-option" type="button" data-experience="demo-city" aria-pressed="false">Demo City</button>
        </div>
      </div>
      <nav class="primary-nav glass" aria-label="Main navigation">
        <button class="nav-item is-active" data-view="explorer">Explorer</button>
        <button class="nav-item" data-view="arena">Algorithm Arena</button>
        <button class="nav-item" data-view="simulations">Simulations</button>
        <button class="nav-item" data-view="places">Places</button>
      </nav>
      <div class="top-actions">
        <div class="engine-chip" id="engine-chip" data-state="checking"><i></i><span id="engine-label">Connecting Java engine</span></div>
        <label class="theme-select-wrap"><span class="sr-only">Scene theme</span><select id="theme-select" aria-label="Scene theme">
          <option value="night-cyan">◉ &nbsp; Night Cyan</option><option value="ops-neon">◉ &nbsp; Ops Neon</option><option value="daylight-clay">◉ &nbsp; Daylight Clay</option>
        </select></label>
        <button class="icon-button top-icon" id="reset-camera" aria-label="Reset camera" title="Reset camera"><span class="icon-target"></span></button>
      </div>
      <div class="demo-provenance" aria-label="Synthetic demonstration environment"><span>DEMO ENVIRONMENT</span><b>· SYNTHETIC CITY</b></div>
    </header>

    <section class="demo-city-workspace" id="demo-city-workspace" aria-label="Demo City synthetic environment" aria-hidden="true">
      <iframe class="demo-city-frame" id="demo-city-frame" title="Aethelgard Metro synthetic demo city" loading="lazy" referrerpolicy="no-referrer" allow="fullscreen" data-src="/demo-city/PATHFINDER_X_Urban_Intelligence_System_fixed.html"></iframe>
    </section>

    <div class="area-chip glass"><span class="pin-mini">⌖</span><span>SRM University-AP / Neerukonda</span></div>
    <section class="left-panel glass" id="left-panel" aria-live="polite"></section>
    <section class="right-panel glass" id="right-panel" aria-live="polite"></section>

    <section class="vehicle-preview glass" id="vehicle-preview" aria-label="Simulated route preview" hidden>
      <div class="vehicle-preview-head">
        <div class="preview-identity"><strong>ROUTE PREVIEW</strong><span class="simulation-tag">SIMULATED</span><small id="preview-phase">READY</small></div>
        <div class="preview-remaining"><small>ROUTE GEOMETRY REMAINING</small><b id="preview-remaining">—</b></div>
        <button class="preview-control preview-toggle" id="preview-toggle" type="button" disabled>Start preview</button>
        <button class="preview-control preview-more" id="preview-more" type="button" aria-expanded="false" aria-controls="preview-actions">Controls</button>
      </div>
      <div class="preview-progress" aria-label="Route preview progress"><span id="preview-progress"></span></div>
      <div class="preview-actions" id="preview-actions">
        <button class="preview-control" id="preview-reset" type="button" disabled>Reset</button>
        <label class="preview-rate-label">Playback rate<select class="preview-control" id="preview-rate" aria-label="Playback rate"><option value="1">1×</option><option value="2">2×</option><option value="4" selected>4×</option></select></label>
        <button class="preview-control" id="preview-follow" type="button" aria-pressed="false" disabled>Follow camera</button>
        <button class="preview-control" id="preview-realign" type="button" disabled>Realign</button>
      </div>
      <small class="preview-note" id="preview-note">A navigation arrow follows the Java-calculated route. Playback is simulated.</small>
    </section>

    <div class="map-hud">
      <div class="zoom-controls glass"><button class="icon-button" id="zoom-in" aria-label="Zoom in">+</button><button class="icon-button" id="zoom-out" aria-label="Zoom out">−</button></div>
      <button class="compass glass" id="compass" title="Reset north" aria-label="Reset map bearing to north">
        <span class="compass-n">N</span><span class="compass-ring"><i class="compass-needle"></i><i class="compass-tail"></i><b></b></span>
      </button>
      <button class="icon-button layers-fab glass" id="layers-fab" aria-expanded="false" aria-label="Toggle map layers" title="Map layers"><span class="layers-icon">▱</span></button>
      <div class="layers-popover glass" id="layers-popover" hidden>
        <strong>MAP LAYERS</strong>
        <label><input type="checkbox" data-layer="roads" checked> Road network</label>
        <label><input type="checkbox" data-layer="buildings" checked> 3D buildings</label>
        <label><input type="checkbox" data-layer="terrain" checked> 3D Terrain</label>
        <label><input type="checkbox" data-layer="hillshade" checked> Hillshade</label>
        <label><input type="checkbox" data-layer="water" checked> Water bodies</label>
        <label><input type="checkbox" data-layer="landuse" checked> Fields &amp; Land Cover</label>
        <label><input type="checkbox" data-layer="places" checked> Places &amp; POIs</label>
        <label><input type="checkbox" data-layer="route" checked> Active route</label>
        <label><input type="checkbox" data-layer="glow" checked> Road glow</label>
      </div>
    </div>
    <div class="bottom-status"><span class="coordinates-readout" id="map-coordinate">80.506, 16.463</span><span class="attribution">© OpenStreetMap contributors</span><span class="height-legend" id="height-legend" hidden></span></div>
    <div class="toast" id="toast" role="status" aria-live="polite"></div>
    <div class="mobile-scrim" id="mobile-scrim"></div>
  </main>`;

const shell = document.querySelector<HTMLElement>('#app-shell')!;
const demoCityWorkspace = document.querySelector<HTMLElement>('#demo-city-workspace')!;
const demoCityFrame = document.querySelector<HTMLIFrameElement>('#demo-city-frame')!;
const leftPanel = document.querySelector<HTMLElement>('#left-panel')!;
const rightPanel = document.querySelector<HTMLElement>('#right-panel')!;
const engineChip = document.querySelector<HTMLElement>('#engine-chip')!;
const engineLabel = document.querySelector<HTMLElement>('#engine-label')!;
const toast = document.querySelector<HTMLElement>('#toast')!;
const mapCoordinate = document.querySelector<HTMLElement>('#map-coordinate')!;
const themeSelect = document.querySelector<HTMLSelectElement>('#theme-select')!;
const layerPopover = document.querySelector<HTMLElement>('#layers-popover')!;
const vehiclePreview = document.querySelector<HTMLElement>('#vehicle-preview')!;
const previewPhase = document.querySelector<HTMLElement>('#preview-phase')!;
const previewRemaining = document.querySelector<HTMLElement>('#preview-remaining')!;
const previewProgress = document.querySelector<HTMLElement>('#preview-progress')!;
const previewToggle = document.querySelector<HTMLButtonElement>('#preview-toggle')!;
const previewReset = document.querySelector<HTMLButtonElement>('#preview-reset')!;
const previewRate = document.querySelector<HTMLSelectElement>('#preview-rate')!;
const previewFollow = document.querySelector<HTMLButtonElement>('#preview-follow')!;
const previewRealign = document.querySelector<HTMLButtonElement>('#preview-realign')!;
const previewMore = document.querySelector<HTMLButtonElement>('#preview-more')!;
const previewNote = document.querySelector<HTMLElement>('#preview-note')!;
const compactLayout = window.matchMedia('(max-width: 820px)');
if (compactLayout.matches) shell.classList.add('left-collapsed');
compactLayout.addEventListener('change', (event) => shell.classList.toggle('left-collapsed', event.matches));

let view: ViewName = 'explorer';
let themeName: ThemeName = 'night-cyan';
type ExperienceName = 'real-map' | 'demo-city';
shell.dataset.theme = themeName;
themeSelect.value = themeName;
let metadata: GraphMetadata | null = null;
let visualContextMetadata: VisualContextMetadata | null = null;
let buildingCount = 0;
let buildingFallbackHeightCount = 0;
let health: HealthResponse | null = null;
let cityMap: CityMap | null = null;
let routeResult: RouteResponse | null = null;
let alternativeRoute: RouteResponse | null = null;
let alternativeRequestVersion = 0;
let closureBefore: RouteResponse | null = null;
let closureAfter: RouteResponse | null = null;
let closureNoRoute = false;
let corridorRadiusMeters = 250;
let corridorResult: NearRoutePlacesResponse | null = null;
let corridorLoading = false;
let sourceNodeId = '';
let destinationNodeId = '';
let sourceDisplayName = '';
let destinationDisplayName = '';
let sourcePlace: GeocodingResult | null = null;
let destinationPlace: GeocodingResult | null = null;
const geocoder = new CompositeGeocoder();
let searchDebounceTimer = 0;
let algorithm: 'DIJKSTRA' | 'ASTAR' = 'ASTAR';
let costMode: CostMode = 'SHORTEST_DISTANCE';
let nextPick: 'source' | 'destination' | null = null;
let busy = false;
let demoClosureEdgeId = '';
let toastTimer = 0;
let previewState: RoutePreviewState = { hasRoute: false, phase: 'idle', progress: 0,
  remainingMeters: 0, followCamera: true, playbackRate: 4, reducedMotion: false };
const layerState: MapLayerState = {
  roads: true,
  buildings: true,
  terrain: true,
  hillshade: true,
  water: true,
  landuse: true,
  places: true,
  route: true,
};

function icon(name: string): string {
  const paths: Record<string, string> = {
    route: '<path d="M5 19c4-2 4-6 8-7s5 2 6 0 0-4-2-4"/><circle cx="5" cy="19" r="2"/><circle cx="17" cy="8" r="2"/>',
    sliders: '<path d="M4 7h8M16 7h4M4 17h4M12 17h8"/><circle cx="14" cy="7" r="2"/><circle cx="10" cy="17" r="2"/>',
    pin: '<path d="M20 10c0 5-8 11-8 11S4 15 4 10a8 8 0 1 1 16 0Z"/><circle cx="12" cy="10" r="2"/>',
    graph: '<path d="M5 18 10 6l5 8 4-6"/><circle cx="5" cy="18" r="2"/><circle cx="10" cy="6" r="2"/><circle cx="15" cy="14" r="2"/><circle cx="19" cy="8" r="2"/>',
    reset: '<path d="M4 8V3m0 0h5M4 3l4 4a8 8 0 1 1-2 8"/>',
    layers: '<path d="m12 3 9 5-9 5-9-5 9-5Z"/><path d="m3 12 9 5 9-5M3 16l9 5 9-5"/>',
  };
  return `<svg viewBox="0 0 24 24" aria-hidden="true">${paths[name] ?? paths.route}</svg>`;
}

function showToast(message: string, kind: 'info' | 'error' | 'success' = 'info'): void {
  toast.textContent = message;
  toast.dataset.kind = kind;
  toast.classList.add('is-visible');
  window.clearTimeout(toastTimer);
  toastTimer = window.setTimeout(() => toast.classList.remove('is-visible'), 3900);
}

function updatePreviewState(next: RoutePreviewState): void {
  previewState = next;
  vehiclePreview.hidden = !next.hasRoute;
  previewPhase.textContent = next.reducedMotion ? 'REDUCED MOTION'
    : next.phase === 'playing' ? 'PLAYING'
      : next.phase === 'braking' ? 'SLOWING TO STOP'
        : next.phase === 'paused' ? 'PAUSED'
          : next.phase === 'complete' ? 'COMPLETE' : 'READY';
  previewRemaining.textContent = next.hasRoute ? formatDistance(next.remainingMeters) : '—';
  previewProgress.style.width = `${Math.min(100, Math.max(0, next.progress * 100))}%`;
  previewToggle.textContent = next.phase === 'playing' ? 'Pause preview'
    : next.phase === 'braking' ? 'Resume preview'
      : next.phase === 'complete' ? 'Replay route' : 'Start preview';
  previewToggle.disabled = !next.hasRoute || next.reducedMotion;
  previewReset.disabled = !next.hasRoute;
  previewRate.disabled = !next.hasRoute;
  previewFollow.disabled = !next.hasRoute;
  previewRealign.disabled = !next.hasRoute;
  previewRate.value = String(next.playbackRate);
  previewFollow.textContent = next.followCamera ? 'Following camera' : 'Follow camera';
  previewFollow.setAttribute('aria-pressed', String(next.followCamera));
  if (next.reducedMotion) previewNote.textContent = 'Reduced motion is enabled in system preferences; route playback is held at its current point.';
  else previewNote.textContent = 'A navigation arrow follows the Java-calculated route. Playback is simulated.';
  const isMoving = next.phase === 'playing' || next.phase === 'braking';
  shell.classList.toggle('preview-running', isMoving);
  if (isMoving) {
    vehiclePreview.classList.add('is-expanded');
    previewMore.setAttribute('aria-expanded', 'true');
    previewMore.textContent = 'Hide controls';
  }
}

function initPreviewControls(): void {
  previewToggle.addEventListener('click', () => {
    if (previewState.phase === 'playing') {
      cityMap?.pauseRoutePreview();
    } else {
      cityMap?.setRoutePreviewFollow(true);
      cityMap?.playRoutePreview();
    }
  });
  previewReset.addEventListener('click', () => cityMap?.resetRoutePreview());
  previewRate.addEventListener('change', () => cityMap?.setRoutePreviewRate(Number(previewRate.value)));
  previewFollow.addEventListener('click', () => cityMap?.setRoutePreviewFollow(!previewState.followCamera));
  previewRealign.addEventListener('click', () => {
    cityMap?.setRoutePreviewFollow(true);
    cityMap?.realignRoutePreview();
  });
  previewMore.addEventListener('click', () => {
    const expanded = !vehiclePreview.classList.contains('is-expanded');
    vehiclePreview.classList.toggle('is-expanded', expanded);
    previewMore.setAttribute('aria-expanded', String(expanded));
    previewMore.textContent = expanded ? 'Hide controls' : 'Controls';
  });
}

function setEngineStatus(nextHealth: HealthResponse | null): void {
  health = nextHealth;
  if (!nextHealth) {
    engineChip.dataset.state = 'offline';
    engineLabel.textContent = 'Java engine offline';
    return;
  }
  if (nextHealth.datasetLoaded) {
    engineChip.dataset.state = 'connected';
    engineLabel.textContent = 'Java Engine Connected';
  } else {
    engineChip.dataset.state = 'offline';
    engineLabel.textContent = 'Graph unavailable';
  }
}

function formatTime(seconds: number | null): string {
  if (seconds === null || !Number.isFinite(seconds)) return '—';
  if (seconds >= 60) return `${Math.floor(seconds / 60)} min ${Math.round(seconds % 60)} sec`;
  return `${Math.max(1, Math.round(seconds))} sec`;
}

function escapeHtml(value: unknown): string {
  return String(value ?? '').replace(/[&<>"']/g, (char) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[char]!);
}

function categoryIcon(category: string): string {
  const cat = (category || '').toLowerCase();
  if (cat.includes('university') || cat.includes('college') || cat.includes('school')) return '🎓';
  if (cat.includes('hostel') || cat.includes('dormitory') || cat.includes('residential')) return '🛏️';
  if (cat.includes('mess') || cat.includes('restaurant') || cat.includes('food') || cat.includes('cafe')) return '🍽️';
  if (cat.includes('hospital') || cat.includes('clinic') || cat.includes('health') || cat.includes('pharmacy')) return '🏥';
  if (cat.includes('water') || cat.includes('reservoir') || cat.includes('lake') || cat.includes('cheruvu') || cat.includes('koneru')) return '🌊';
  if (cat.includes('park') || cat.includes('garden') || cat.includes('grass') || cat.includes('forest') || cat.includes('tree')) return '🌳';
  if (cat.includes('gate') || cat.includes('security')) return '🛡️';
  if (cat.includes('parking')) return '🅿️';
  if (cat.includes('road') || cat.includes('secondary') || cat.includes('tertiary') || cat.includes('track') || cat.includes('highway')) return '🛣️';
  return '📍';
}

function renderExplorer(): void {
  const srcVal = sourceDisplayName || sourceNodeId;
  const dstVal = destinationDisplayName || destinationNodeId;
  leftPanel.innerHTML = `
    <div class="panel-heading"><span class="section-kicker">ROUTE INTELLIGENCE</span><button class="panel-collapse" type="button" aria-expanded="true">⌄</button></div>
    <div class="endpoint-stack">
      <div class="endpoint-row">
        <div class="endpoint-field">
          <span class="endpoint-mark source-mark" title="Source"></span>
          <input id="source-input" aria-label="Source place, landmark or road node" value="${escapeHtml(srcVal)}" placeholder="Search source place, hostel, road…" autocomplete="off">
          <button class="clear-btn ${srcVal ? 'is-visible' : ''}" id="clear-source" title="Clear source" type="button">✕</button>
          <button class="pick-button" data-pick="source" title="Choose source from map" type="button">⌖</button>
        </div>
        <div class="search-dropdown" id="source-dropdown" hidden></div>
      </div>
      <div class="swap-row">
        <button class="swap-btn" id="swap-endpoints" title="Swap source and destination" type="button" aria-label="Swap source and destination">
          <svg viewBox="0 0 24 24"><path d="M7 16V4m0 0L3 8m4-4 4 4m10 4v12m0 0 4-4m-4 4-4-4"/></svg>
        </button>
      </div>
      <div class="endpoint-row">
        <div class="endpoint-field">
          <span class="endpoint-mark destination-mark" title="Destination"></span>
          <input id="destination-input" aria-label="Destination place, landmark or road node" value="${escapeHtml(dstVal)}" placeholder="Search destination place, hostel, road…" autocomplete="off">
          <button class="clear-btn ${dstVal ? 'is-visible' : ''}" id="clear-destination" title="Clear destination" type="button">✕</button>
          <button class="pick-button" data-pick="destination" title="Choose destination from map" type="button">⌖</button>
        </div>
        <div class="search-dropdown" id="destination-dropdown" hidden></div>
      </div>
    </div>
    <div class="form-section"><div class="form-label">ALGORITHM</div><div class="segmented algorithm-segment">
      <button data-algorithm="DIJKSTRA" class="${algorithm === 'DIJKSTRA' ? 'selected' : ''}">Dijkstra</button><span>&</span><button data-algorithm="ASTAR" class="${algorithm === 'ASTAR' ? 'selected' : ''}">A*</button>
    </div></div>
    <div class="form-section"><div class="form-label">OPTIMIZATION</div><div class="segmented mode-segment">
      <button data-cost="SHORTEST_DISTANCE" class="${costMode === 'SHORTEST_DISTANCE' ? 'selected' : ''}">Shortest distance</button>
      <button data-cost="ESTIMATED_FASTEST" ${metadata?.supportedCostModes.includes('ESTIMATED_FASTEST') ? '' : 'disabled title="Estimated fastest is unavailable for this graph"'} class="${costMode === 'ESTIMATED_FASTEST' ? 'selected' : ''}">Estimated fastest</button>
    </div></div>
    <button class="primary-action" id="calculate-route" ${busy || !metadata ? 'disabled' : ''}><span>${icon('route')}</span>${busy ? 'CALCULATING ROUTE…' : 'CALCULATE ROUTE'}</button>
    <div class="map-pick-hint" id="pick-hint">${nextPick ? `Click map to select ${nextPick === 'source' ? 'source' : 'destination'} · Java will snap to a road node` : 'Type a place or road name, choose ⌖, or click a map pin'}</div>
    <details class="tool-section" open><summary>${icon('layers')} Map Layers <span class="chevron">⌄</span></summary><div class="quick-layer-list">
      <label><input type="checkbox" data-layer="roads" ${layerState.roads ? 'checked' : ''}> Road network</label>
      <label><input type="checkbox" data-layer="buildings" ${layerState.buildings ? 'checked' : ''}> 3D buildings</label>
      <label><input type="checkbox" data-layer="terrain" ${layerState.terrain ? 'checked' : ''}> 3D Terrain</label>
      <label><input type="checkbox" data-layer="hillshade" ${layerState.hillshade ? 'checked' : ''}> Hillshade</label>
      <label><input type="checkbox" data-layer="water" ${layerState.water ? 'checked' : ''}> Water bodies</label>
      <label><input type="checkbox" data-layer="landuse" ${layerState.landuse ? 'checked' : ''}> Fields &amp; Land</label>
      <label><input type="checkbox" data-layer="places" ${layerState.places ? 'checked' : ''}> Places</label>
      <label><input type="checkbox" data-layer="route" ${layerState.route ? 'checked' : ''}> Active route</label>
    </div></details>
    <details class="tool-section"><summary>${icon('graph')} Dataset &amp; provenance <span class="chevron">⌄</span></summary><div class="data-note">
      <b>${metadata ? metadata.nodeCount.toLocaleString() : '—'} nodes</b> · ${metadata ? metadata.directedEdgeCount.toLocaleString() : '—'} directed edges<br>${escapeHtml(metadata?.source ?? 'OpenStreetMap')} · ${escapeHtml(metadata?.retrievedAt ?? '—')}<br>Assumed road-class speeds are estimates, not traffic data.<br>Study-area box is project-selected, not an official campus boundary.
      <br>${visualContextMetadata ? `${visualContextMetadata.buildingCount.toLocaleString()} visual-context OSM footprints · ${visualContextMetadata.buildingFallbackHeightCount.toLocaleString()} display-only height estimates · ${visualContextMetadata.roadWayCount.toLocaleString()} context road ways` : 'Visual context is separate from the routing graph.'}
      <br>${visualContextMetadata ? `${visualContextMetadata.laneMarkedRoadWayCount} ways tagged lane_markings=yes · ${visualContextMetadata.crossingNodeCount} OSM crossing nodes` : ''}
    </div></details>
    <div class="panel-footnote">Search places or click the map to snap to the nearest OSM road node.</div>`;
  bindPanelCollapse();
  bindExplorerControls();
}

function renderSummary(): void {
  if (!routeResult) {
    rightPanel.innerHTML = `<div class="section-kicker">ROUTE OPERATIONS</div><p class="empty-result">Choose two road nodes and calculate a Java route.</p>`;
    return;
  }
  const time = formatTime(routeResult.estimatedSeconds);
  const executionMs = routeResult.executionTimeNanos / 1_000_000;
  const estimated = routeResult.estimatedSeconds === null ? '' : `<div class="metric-row"><span>Estimated travel time</span><b>${time}</b></div>`;
  rightPanel.innerHTML = `
    <div class="summary-title"><span class="section-kicker">ROUTE OPERATIONS</span><span class="active-tag"><i></i> Active</span></div>
    <div class="metric-row"><span>Total Route Distance</span><b>${formatDistance(routeResult.distanceMeters)}</b></div>
    ${estimated}
    <div class="metric-row"><span>Nodes Explored</span><b>${routeResult.exploredNodeCount.toLocaleString()}</b></div>
    <div class="metric-row"><span>Algorithm</span><b class="accent-value">${routeResult.algorithm === 'ASTAR' ? 'A*' : 'Dijkstra'}</b></div>
    <div class="metric-row"><span>Graph Status</span><b class="accent-value">${health?.datasetLoaded ? 'Active' : 'Unavailable'}</b></div>
    <div class="metric-divider"></div>
    <div class="route-meta"><span>${routeResult.edgeIds.length} directed edges</span><span>${executionMs.toFixed(3)} ms Java time</span></div>
    <div class="metric-note">Graph v${routeResult.graphVersion} · ${routeResult.costMode === 'ESTIMATED_FASTEST' ? `${escapeHtml(routeResult.timeSource ?? 'Estimated')} speed inputs` : 'Shortest distance · route computed in Java'}</div>`;
}

function renderAlternateView(): void {
  if (view === 'explorer') { renderExplorer(); renderSummary(); return; }
  if (view === 'simulations' && closureBefore === null && routeResult !== null) {
    closureBefore = routeResult;
    closureAfter = null;
    closureNoRoute = false;
  }
  const titles: Record<Exclude<ViewName, 'explorer'>, string> = {
    arena: 'ALGORITHM ARENA', simulations: 'ROAD CLOSURE SIMULATION', places: 'PLACES INTELLIGENCE',
  };
  const description: Record<Exclude<ViewName, 'explorer'>, string> = {
    arena: 'Run a fair Dijkstra vs A* benchmark on the same Java graph snapshot.',
    simulations: 'Select a mapped road, close it in GraphManager, and recalculate the route.',
    places: `${metadata ? metadata.physicalRoadCount.toLocaleString() : '—'} routing road segments · search OSM places along the active Java route.`,
  };
  const content = view === 'places' ? `
    <div class="corridor-search"><label for="corridor-radius">Route corridor radius</label><select id="corridor-radius" aria-label="Route corridor radius">
      <option value="100" ${corridorRadiusMeters === 100 ? 'selected' : ''}>100 m</option>
      <option value="250" ${corridorRadiusMeters === 250 ? 'selected' : ''}>250 m</option>
      <option value="500" ${corridorRadiusMeters === 500 ? 'selected' : ''}>500 m</option>
    </select><p id="corridor-radius-note">Search actual OSM places within ${corridorRadiusMeters} m of the active Java route.</p>
      <button class="primary-action" id="search-route-places" ${!routeResult || corridorLoading ? 'disabled' : ''}>${corridorLoading ? 'SEARCHING OSM PLACES…' : 'SEARCH ALONG ROUTE'}</button></div>
    <div class="places-filter" id="places-filter"><label><input type="checkbox" data-category="all" checked> All categories</label><div class="category-list" id="category-list"></div></div>
    <p class="data-note">Place names, categories and corridor membership come from OSM data and Java processing. No ratings or opening status are implied.</p>` :
    view === 'arena' ? `<div class="arena-inputs"><label>Source node<input id="arena-source" value="${escapeHtml(sourceNodeId)}"></label><label>Destination node<input id="arena-destination" value="${escapeHtml(destinationNodeId)}"></label><button class="primary-action" id="run-benchmark">${icon('graph')} RUN BENCHMARK</button></div>` :
    `<div class="simulation-form"><label>Closed street<select id="closure-edge"><option value="">Select a mapped road…</option></select></label><label class="check-row"><input id="close-paired" type="checkbox" checked> Close paired direction</label><button class="primary-action" id="close-road">SIMULATE CLOSURE</button><button class="secondary-action" id="reset-closures">RESET CLOSURES</button><div id="closure-results"></div></div>`;
  leftPanel.innerHTML = `<div class="panel-heading"><span class="section-kicker">${titles[view]}</span><button class="panel-collapse" type="button" aria-expanded="true">⌄</button></div><p class="view-description">${description[view]}</p>${content}<div class="panel-footnote">${view === 'arena' ? 'JVM warm-up and median timings come from the Java benchmark.' : view === 'simulations' ? 'Closure state is runtime-only and owned by GraphManager.' : 'Tap a place marker to inspect its OSM details.'}</div>`;
  bindPanelCollapse();
  rightPanel.innerHTML = `<div class="section-kicker">${view === 'arena' ? 'MEASURED EXECUTION METRICS' : view === 'simulations' ? 'BEFORE VS AFTER DETOUR' : 'OSM PLACES NEAR ROUTE'}</div><div class="secondary-result" id="secondary-result">${view === 'places' ? renderCorridorSummary() : view === 'arena' ? 'Run the Java benchmark to compare both algorithms on this graph.' : 'Run the action to load Java results.'}</div>`;
  if (view === 'simulations') renderClosureComparison();
  if (view === 'places') {
    cityMap?.setCorridorPlaceIds(corridorResult ? corridorFeatureIds(corridorResult) : null);
    renderPlaceCategories();
    bindPlaceCorridorSearch();
  }
  if (view === 'simulations') populateClosureSelect();
  if (view === 'arena') bindBenchmark();
  if (view === 'simulations') bindSimulation();
}

function corridorFeatureIds(result: NearRoutePlacesResponse): Set<string> {
  return new Set(result.features.map((feature) => String(feature.properties.id ?? feature.id ?? '')).filter(Boolean));
}

function renderCorridorSummary(): string {
  if (!corridorResult) {
    return routeResult
      ? `Select a radius and search the current ${routeResult.edgeIds.length}-edge Java route. Results will include only OSM places within the selected distance.`
      : 'Calculate a route in Explorer before searching for nearby places.';
  }
  const details = corridorResult.features.map((feature) => {
    const properties = feature.properties;
    const tags = properties.tags && typeof properties.tags === 'object' ? properties.tags as Record<string, unknown> : {};
    const extra = ['addr:street', 'addr:housenumber', 'cuisine', 'brand', 'operator']
      .filter((key) => tags[key] !== undefined && tags[key] !== null && String(tags[key]).trim())
      .map((key) => `<span>${escapeHtml(key.replace('addr:', ''))}: ${escapeHtml(tags[key])}</span>`).join('');
    return `<article class="corridor-place"><b>${escapeHtml(properties.name ?? 'Unnamed OSM place')}</b><span>${escapeHtml(properties.category ?? 'place')}</span>${extra}<small>OSM ${escapeHtml(properties.id ?? feature.id ?? 'feature')}</small></article>`;
  }).join('');
  const resultList = corridorResult.matchedPlaceCount === 0
    ? `<p class="empty-result">No mapped OSM places were found within ${corridorResult.radiusMeters} m of this route.</p>`
    : `<div class="corridor-place-list">${details}</div>`;
  return `<div class="corridor-count"><strong>${corridorResult.matchedPlaceCount}</strong> OSM places within <strong>${corridorResult.radiusMeters} m</strong><small>Java route geometry · graph v${corridorResult.graphVersion}</small></div>${resultList}`;
}

function bindPlaceCorridorSearch(): void {
  const radius = document.querySelector<HTMLSelectElement>('#corridor-radius');
  const button = document.querySelector<HTMLButtonElement>('#search-route-places');
  radius?.addEventListener('change', () => {
    corridorRadiusMeters = Number(radius.value);
    corridorResult = null;
    cityMap?.setCorridorPlaceIds(null);
    const note = document.querySelector<HTMLElement>('#corridor-radius-note');
    if (note) note.textContent = `Search actual OSM places within ${corridorRadiusMeters} m of the active Java route.`;
    const summary = document.querySelector<HTMLElement>('#secondary-result');
    if (summary) summary.innerHTML = renderCorridorSummary();
  });
  button?.addEventListener('click', async () => {
    if (!routeResult || corridorLoading) return;
    corridorLoading = true;
    button.disabled = true;
    button.textContent = 'SEARCHING OSM PLACES…';
    try {
      corridorResult = await api.nearRoutePlaces(routeResult.edgeIds, corridorRadiusMeters);
      cityMap?.setCorridorPlaceIds(corridorFeatureIds(corridorResult));
      const summary = document.querySelector<HTMLElement>('#secondary-result');
      if (summary) summary.innerHTML = renderCorridorSummary();
      showToast(`${corridorResult.matchedPlaceCount} OSM places found within ${corridorResult.radiusMeters} m of the Java route.`, 'success');
    } catch (error) {
      corridorResult = null;
      cityMap?.setCorridorPlaceIds(null);
      const summary = document.querySelector<HTMLElement>('#secondary-result');
      if (summary) summary.innerHTML = renderCorridorSummary();
      showToast(error instanceof Error ? error.message : 'OSM corridor search failed.', 'error');
    } finally {
      corridorLoading = false;
      const currentButton = document.querySelector<HTMLButtonElement>('#search-route-places');
      if (currentButton) {
        currentButton.disabled = !routeResult;
        currentButton.textContent = 'SEARCH ALONG ROUTE';
      }
    }
  });
}

async function handleSelectPlace(target: 'source' | 'destination', place: GeocodingResult): Promise<void> {
  const dropdown = document.querySelector<HTMLElement>(target === 'source' ? '#source-dropdown' : '#destination-dropdown');
  if (dropdown) dropdown.hidden = true;

  try {
    const snapped = await api.snap(place.lat, place.lon);
    if (snapped.snapDistanceMeters > 150) {
      showToast(`"${place.name}" is >150m from the routable road graph. Please choose a nearby campus road or routable place.`, 'error');
      return;
    }

    if (target === 'source') {
      sourceNodeId = snapped.nodeId;
      sourceDisplayName = place.name;
      sourcePlace = place;
      cityMap?.setSourcePlaceMarker(sourcePlace);
    } else {
      destinationNodeId = snapped.nodeId;
      destinationDisplayName = place.name;
      destinationPlace = place;
      cityMap?.setDestinationPlaceMarker(destinationPlace);
    }

    renderExplorer();
    showToast(`Selected ${place.name} · snapped ${Math.round(snapped.snapDistanceMeters)} m to road node ${snapped.nodeId}.`, 'success');

    if (sourceNodeId && destinationNodeId) {
      void calculateRoute();
    }
  } catch {
    showToast(`"${place.name}" is outside the routable road graph. Please select another location.`, 'error');
  }
}

function handleSwap(): void {
  const tempId = sourceNodeId;
  sourceNodeId = destinationNodeId;
  destinationNodeId = tempId;

  const tempName = sourceDisplayName;
  sourceDisplayName = destinationDisplayName;
  destinationDisplayName = tempName;

  const tempPlace = sourcePlace;
  sourcePlace = destinationPlace;
  destinationPlace = tempPlace;

  cityMap?.setSourcePlaceMarker(sourcePlace);
  cityMap?.setDestinationPlaceMarker(destinationPlace);

  renderExplorer();
  showToast('Swapped source and destination.', 'info');

  if (sourceNodeId && destinationNodeId) {
    void calculateRoute();
  }
}

function handleClear(target: 'source' | 'destination'): void {
  if (target === 'source') {
    sourceNodeId = '';
    sourceDisplayName = '';
    sourcePlace = null;
    cityMap?.setSourcePlaceMarker(null);
  } else {
    destinationNodeId = '';
    destinationDisplayName = '';
    destinationPlace = null;
    cityMap?.setDestinationPlaceMarker(null);
  }
  clearCorridorResults();
  clearAlternativeRoute();
  routeResult = null;
  cityMap?.setRoute(null);
  renderExplorer();
  renderSummary();
  showToast(`Cleared ${target} endpoint.`);
}

function bindSearchInput(target: 'source' | 'destination'): void {
  const input = document.querySelector<HTMLInputElement>(target === 'source' ? '#source-input' : '#destination-input');
  const dropdown = document.querySelector<HTMLElement>(target === 'source' ? '#source-dropdown' : '#destination-dropdown');
  const clearBtn = document.querySelector<HTMLButtonElement>(target === 'source' ? '#clear-source' : '#clear-destination');
  if (!input || !dropdown) return;

  input.addEventListener('keydown', (e) => {
    if (e.key === 'Escape') {
      dropdown.hidden = true;
      input.blur();
    }
  });

  input.addEventListener('input', () => {
    const query = input.value.trim();
    if (clearBtn) clearBtn.classList.toggle('is-visible', query.length > 0);
    if (target === 'source') {
      sourceDisplayName = query;
      if (query.startsWith('osm-node-')) {
        sourceNodeId = query;
      } else if (sourcePlace && query !== sourcePlace.name) {
        sourceNodeId = '';
        sourcePlace = null;
        cityMap?.setSourcePlaceMarker(null);
      } else if (!query) {
        sourceNodeId = '';
        sourcePlace = null;
        cityMap?.setSourcePlaceMarker(null);
      }
    } else {
      destinationDisplayName = query;
      if (query.startsWith('osm-node-')) {
        destinationNodeId = query;
      } else if (destinationPlace && query !== destinationPlace.name) {
        destinationNodeId = '';
        destinationPlace = null;
        cityMap?.setDestinationPlaceMarker(null);
      } else if (!query) {
        destinationNodeId = '';
        destinationPlace = null;
        cityMap?.setDestinationPlaceMarker(null);
      }
    }

    window.clearTimeout(searchDebounceTimer);
    if (query.length < 2) {
      dropdown.hidden = true;
      dropdown.innerHTML = '';
      return;
    }

    searchDebounceTimer = window.setTimeout(async () => {
      try {
        const results = await geocoder.search(query);
        if (results.length === 0) {
          dropdown.hidden = false;
          dropdown.innerHTML = `<div class="search-item search-empty"><span class="search-item-badge">🔍</span><div class="search-item-info"><strong>No matching places found</strong><small>Try another place name, landmark or road</small></div></div>`;
          return;
        }

        dropdown.hidden = false;
        dropdown.innerHTML = results.map((item, idx) => `
          <div class="search-item" data-idx="${idx}">
            <span class="search-item-badge">${categoryIcon(item.category)}</span>
            <div class="search-item-info">
              <strong>${escapeHtml(item.name)}</strong>
              <small>${escapeHtml(item.locality || item.category)}</small>
            </div>
            ${item.routable ? '<span class="search-item-routable">ROUTABLE</span>' : '<span class="search-item-nonroutable">&gt;150m</span>'}
          </div>
        `).join('');

        dropdown.querySelectorAll<HTMLElement>('.search-item').forEach((itemEl) => {
          const idx = Number(itemEl.dataset.idx);
          const item = results[idx];
          if (!item) return;
          itemEl.addEventListener('click', (e) => {
            e.stopPropagation();
            void handleSelectPlace(target, item);
          });
        });
      } catch {
        dropdown.hidden = true;
      }
    }, 200);
  });

  input.addEventListener('focus', () => {
    if (input.value.trim().length >= 2 && dropdown.innerHTML) {
      dropdown.hidden = false;
    }
  });
}

function bindExplorerControls(): void {
  bindSearchInput('source');
  bindSearchInput('destination');

  document.querySelector<HTMLButtonElement>('#clear-source')?.addEventListener('click', (e) => {
    e.stopPropagation();
    handleClear('source');
  });

  document.querySelector<HTMLButtonElement>('#clear-destination')?.addEventListener('click', (e) => {
    e.stopPropagation();
    handleClear('destination');
  });

  document.querySelector<HTMLButtonElement>('#swap-endpoints')?.addEventListener('click', (e) => {
    e.stopPropagation();
    handleSwap();
  });

  document.querySelectorAll<HTMLButtonElement>('[data-algorithm]').forEach((button) => button.addEventListener('click', () => {
    algorithm = button.dataset.algorithm === 'DIJKSTRA' ? 'DIJKSTRA' : 'ASTAR'; renderExplorer();
  }));
  document.querySelectorAll<HTMLButtonElement>('[data-cost]').forEach((button) => button.addEventListener('click', () => {
    if (button.disabled) return;
    costMode = button.dataset.cost === 'ESTIMATED_FASTEST' ? 'ESTIMATED_FASTEST' : 'SHORTEST_DISTANCE'; renderExplorer();
  }));
  document.querySelectorAll<HTMLButtonElement>('[data-pick]').forEach((button) => button.addEventListener('click', () => {
    nextPick = button.dataset.pick === 'source' ? 'source' : 'destination';
    renderExplorer();
    showToast(`Click the map to set the ${nextPick} point. Java will select the nearest road node.`);
  }));
  document.querySelector<HTMLButtonElement>('#calculate-route')?.addEventListener('click', () => void calculateRoute());
  document.querySelectorAll<HTMLInputElement>('.quick-layer-list [data-layer]').forEach((input) => input.addEventListener('change', () => {
    const key = input.dataset.layer as keyof MapLayerState;
    layerState[key] = input.checked;
    cityMap?.setLayerState(layerState);
    const matching = document.querySelector<HTMLInputElement>(`#layers-popover [data-layer="${key}"]`);
    if (matching) matching.checked = input.checked;
  }));
}

function clearCorridorResults(): void {
  corridorResult = null;
  cityMap?.setCorridorPlaceIds(null);
}

function pathsDiffer(a: RouteResponse, b: RouteResponse): boolean {
  return a.edgeIds.length !== b.edgeIds.length || a.edgeIds.some((edgeId, index) => edgeId !== b.edgeIds[index]);
}

function clearAlternativeRoute(): void {
  alternativeRequestVersion += 1;
  alternativeRoute = null;
  cityMap?.setAlternativeRoute(null);
}

function applyAlternativeRoute(primary: RouteResponse | null, candidate: RouteResponse | null,
                               allowSnapshotDifference = false): void {
  const matches = primary && candidate
    && primary.datasetId === candidate.datasetId
    && primary.sourceNodeId === candidate.sourceNodeId
    && primary.destinationNodeId === candidate.destinationNodeId
    && primary.costMode === candidate.costMode
    && (allowSnapshotDifference || primary.graphVersion === candidate.graphVersion)
    && pathsDiffer(primary, candidate);
  alternativeRoute = matches ? candidate : null;
  cityMap?.setAlternativeRoute(alternativeRoute);
}

function requestAlternativeRoute(primary: RouteResponse): void {
  const requestVersion = ++alternativeRequestVersion;
  alternativeRoute = null;
  cityMap?.setAlternativeRoute(null);
  const alternateAlgorithm = primary.algorithm === 'ASTAR' ? 'DIJKSTRA' : 'ASTAR';
  void api.route(primary.sourceNodeId, primary.destinationNodeId, alternateAlgorithm, primary.costMode)
    .then((candidate) => {
      if (requestVersion !== alternativeRequestVersion || routeResult !== primary) return;
      applyAlternativeRoute(primary, candidate);
    })
    .catch(() => {
      if (requestVersion === alternativeRequestVersion) applyAlternativeRoute(primary, null);
    });
}

function bindPanelCollapse(): void {
  const button = document.querySelector<HTMLButtonElement>('.panel-collapse');
  if (!button) return;
  const update = () => {
    const collapsed = shell.classList.contains('left-collapsed');
    button.setAttribute('aria-expanded', String(!collapsed));
    button.setAttribute('aria-label', collapsed ? 'Expand controls panel' : 'Collapse controls panel');
    button.textContent = collapsed ? '⌃' : '⌄';
  };
  update();
  button.addEventListener('click', () => {
    shell.classList.toggle('left-collapsed');
    update();
  });
}

async function calculateRoute(): Promise<void> {
  const srcText = document.querySelector<HTMLInputElement>('#source-input')?.value.trim() ?? '';
  const dstText = document.querySelector<HTMLInputElement>('#destination-input')?.value.trim() ?? '';

  if (srcText && srcText.startsWith('osm-node-')) sourceNodeId = srcText;
  if (dstText && dstText.startsWith('osm-node-')) destinationNodeId = dstText;

  // If user typed a search term without picking from dropdown, resolve it via geocoder
  if (!sourceNodeId && srcText) {
    const hits = await geocoder.search(srcText);
    const routableHit = hits.find((h) => h.routable) ?? hits[0];
    if (routableHit) {
      try {
        const snap = await api.snap(routableHit.lat, routableHit.lon);
        sourceNodeId = snap.nodeId;
        sourceDisplayName = routableHit.name;
        sourcePlace = routableHit;
        cityMap?.setSourcePlaceMarker(sourcePlace);
      } catch { /* proceed */ }
    }
  }

  if (!destinationNodeId && dstText) {
    const hits = await geocoder.search(dstText);
    const routableHit = hits.find((h) => h.routable) ?? hits[0];
    if (routableHit) {
      try {
        const snap = await api.snap(routableHit.lat, routableHit.lon);
        destinationNodeId = snap.nodeId;
        destinationDisplayName = routableHit.name;
        destinationPlace = routableHit;
        cityMap?.setDestinationPlaceMarker(destinationPlace);
      } catch { /* proceed */ }
    }
  }

  if (!sourceNodeId || !destinationNodeId) {
    showToast('Choose both source and destination places or road nodes.', 'error');
    return;
  }
  busy = true; renderExplorer();
  try {
    const nextRoute = await api.route(sourceNodeId, destinationNodeId, algorithm, costMode);
    clearCorridorResults();
    routeResult = nextRoute;
    closureBefore = nextRoute;
    closureAfter = null;
    closureNoRoute = false;
    cityMap?.setRoute(routeResult);
    requestAlternativeRoute(nextRoute);
    renderExplorer(); renderSummary();
    const fromLabel = sourceDisplayName || sourceNodeId;
    const toLabel = destinationDisplayName || destinationNodeId;
    showToast(`${algorithm === 'ASTAR' ? 'A*' : 'Dijkstra'} route: ${fromLabel} → ${toLabel} (${formatDistance(routeResult.distanceMeters)})`, 'success');
  } catch (error) {
    if (error instanceof ApiError && error.code === 'GRAPH_VERSION_CONFLICT') {
      await refreshHealth();
      showToast('The graph changed. State refreshed; calculate the route again.', 'error');
    } else showToast(error instanceof Error ? error.message : 'Route request failed.', 'error');
  } finally { busy = false; renderExplorer(); renderSummary(); }
}

async function snapPoint(lat: number, lon: number): Promise<void> {
  if (!nextPick) return;
  try {
    const snapped = await api.snap(lat, lon);
    const picked: PickedNode = { id: snapped.nodeId, lat: snapped.node.lat, lon: snapped.node.lon };
    const nearbyPlace = geocoder.local.findNearestPlace(lat, lon, 250);
    const displayName = nearbyPlace ? nearbyPlace.name : `Road Node ${picked.id.replace('osm-node-', '')}`;
    const placeObj: GeocodingResult = {
      id: picked.id,
      name: displayName,
      category: nearbyPlace ? nearbyPlace.category : 'road',
      locality: nearbyPlace ? nearbyPlace.locality : 'Neerukonda / SRM Campus',
      lat: picked.lat,
      lon: picked.lon,
      source: 'OSM Snapped Point',
      routable: true,
      snappedNodeId: picked.id,
      snapDistanceMeters: snapped.snapDistanceMeters,
    };

    if (nextPick === 'source') {
      sourceNodeId = picked.id;
      sourceDisplayName = displayName;
      sourcePlace = placeObj;
      cityMap?.setSourcePlaceMarker(sourcePlace);
    } else {
      destinationNodeId = picked.id;
      destinationDisplayName = displayName;
      destinationPlace = placeObj;
      cityMap?.setDestinationPlaceMarker(destinationPlace);
    }

    clearAlternativeRoute();
    const pickedName = nextPick;
    nextPick = null;
    mapCoordinate.textContent = `${picked.lon.toFixed(5)}, ${picked.lat.toFixed(5)}`;
    renderExplorer();
    renderSummary();
    showToast(`${pickedName === 'source' ? 'Source' : 'Destination'} snapped ${Math.round(snapped.snapDistanceMeters)} m to ${displayName}.`, 'success');

    if (sourceNodeId && destinationNodeId) {
      void calculateRoute();
    }
  } catch (error) { showToast(error instanceof Error ? error.message : 'Could not snap this location.', 'error'); }
}

function updateNav(): void {
  document.querySelectorAll<HTMLButtonElement>('.nav-item').forEach((button) => {
    const active = button.dataset.view === view;
    button.classList.toggle('is-active', active);
    button.setAttribute('aria-current', active ? 'page' : 'false');
  });
  shell.dataset.view = view;
}

function renderPlaceCategories(): void {
  const categoryRoot = document.querySelector<HTMLElement>('#category-list');
  if (!categoryRoot) return;
  const select = document.querySelector<HTMLInputElement>('[data-category="all"]');
  // The Java POI dataset is the only source for category names.
  void api.places().then((collection) => {
    const categories = [...new Set(collection.features.map((feature) => String(feature.properties.category ?? 'other')))].sort();
    categoryRoot.innerHTML = categories.map((category) => `<label><input type="checkbox" data-category="${escapeHtml(category)}" checked>${escapeHtml(category.replaceAll('_', ' '))}</label>`).join('');
    categoryRoot.querySelectorAll<HTMLInputElement>('[data-category]').forEach((input) => input.addEventListener('change', () => {
      if (select) select.checked = false;
      const active = new Set<string>();
      categoryRoot.querySelectorAll<HTMLInputElement>('input:checked').forEach((item) => { if (item.dataset.category) active.add(item.dataset.category); });
      if (select && active.size === categories.length) select.checked = true;
      cityMap?.setPlaceCategories(active.has('all') ? null : active);
    }));
    select?.addEventListener('change', () => {
      categoryRoot.querySelectorAll<HTMLInputElement>('[data-category]').forEach((input) => { input.checked = select.checked; });
      cityMap?.setPlaceCategories(select.checked ? null : new Set());
    });
  }).catch((error: unknown) => showToast(error instanceof Error ? error.message : 'Could not load place categories.', 'error'));
}

async function populateClosureSelect(): Promise<void> {
  const select = document.querySelector<HTMLSelectElement>('#closure-edge');
  if (!select) return;
  try {
    const roads = await api.roads();
    select.innerHTML = `<option value="">Select a mapped road…</option>` + roads.features.map((feature) => {
      const id = String(feature.properties.edgeId ?? '');
      const name = String(feature.properties.name ?? feature.properties.roadType ?? 'OSM road');
      return `<option value="${escapeHtml(id)}">${escapeHtml(name)} · ${escapeHtml(id)}</option>`;
    }).join('');
    if (demoClosureEdgeId && [...select.options].some((option) => option.value === demoClosureEdgeId)) select.value = demoClosureEdgeId;
    cityMap?.setRoadPickHandler((edgeId) => { select.value = edgeId; showToast(`Selected OSM edge ${edgeId}.`); });
    const closureState = await api.closures();
    cityMap?.showClosedEdges(closureState.closedEdgeIds);
  } catch (error) { showToast(error instanceof Error ? error.message : 'Could not load roads.', 'error'); }
}

function bindBenchmark(): void {
  const button = document.querySelector<HTMLButtonElement>('#run-benchmark');
  button?.addEventListener('click', async () => {
    const source = document.querySelector<HTMLInputElement>('#arena-source')?.value.trim() ?? '';
    const destination = document.querySelector<HTMLInputElement>('#arena-destination')?.value.trim() ?? '';
    if (!source || !destination) { showToast('Choose both routing nodes first.', 'error'); return; }
    button.disabled = true;
    try {
      const result = await api.compare(source, destination, costMode);
      const active = routeResult;
      if (active && active.sourceNodeId === source && active.destinationNodeId === destination
          && active.costMode === result.costMode && active.graphVersion === result.graphVersion) {
        const alternate = active.algorithm === 'ASTAR' ? result.dijkstra.route : result.astar.route;
        applyAlternativeRoute(active, alternate);
      }
      const summary = document.querySelector<HTMLElement>('#secondary-result');
      if (summary) {
        const maxNodes = Math.max(result.dijkstra.medianExploredNodeCount, result.astar.medianExploredNodeCount, 1);
        const dijkstraWidth = Math.max(2, result.dijkstra.medianExploredNodeCount / maxNodes * 100);
        const astarWidth = Math.max(2, result.astar.medianExploredNodeCount / maxNodes * 100);
        const heuristic = result.astar.route.heuristicMode === 'HAVERSINE' ? 'Haversine lower bound' : 'Zero fallback';
        summary.innerHTML = `<div class="benchmark-grid"><article class="benchmark-card dijkstra-card"><div class="benchmark-card-heading"><b>DIJKSTRA</b><small>No heuristic</small></div><strong>${(result.dijkstra.medianExecutionTimeNanos / 1e6).toFixed(3)} ms</strong><span>Median execution time</span><div class="benchmark-stat"><span>Median nodes explored</span><b>${result.dijkstra.medianExploredNodeCount}</b></div><div class="benchmark-stat"><span>Path cost</span><b>${formatDistance(result.dijkstra.route.distanceMeters)}</b></div></article><article class="benchmark-card astar-card"><div class="benchmark-card-heading"><b>A*</b><small>${heuristic}</small></div><strong>${(result.astar.medianExecutionTimeNanos / 1e6).toFixed(3)} ms</strong><span>Median execution time</span><div class="benchmark-stat"><span>Median nodes explored</span><b>${result.astar.medianExploredNodeCount}</b></div><div class="benchmark-stat"><span>Path cost</span><b>${formatDistance(result.astar.route.distanceMeters)}</b></div></article></div><div class="explored-chart"><div class="explored-heading"><b>MEDIAN NODES EXPLORED</b><span>${result.sameOptimalCost ? 'Optimal costs agree' : 'Cost mismatch'}</span></div><div class="explored-bar-row"><span>Dijkstra</span><i><b style="width:${dijkstraWidth}%"></b></i><strong>${result.dijkstra.medianExploredNodeCount}</strong></div><div class="explored-bar-row astar-bar"><span>A*</span><i><b style="width:${astarWidth}%"></b></i><strong>${result.astar.medianExploredNodeCount}</strong></div></div><p class="data-note">${result.warmupRuns} warm-ups · ${result.measuredRuns} alternating measurements · graph v${result.graphVersion} · same Java graph snapshot</p>`;
      }
    } catch (error) { showToast(error instanceof Error ? error.message : 'Benchmark failed.', 'error'); }
    finally { button.disabled = false; }
  });
}

function bindSimulation(): void {
  const closeButton = document.querySelector<HTMLButtonElement>('#close-road');
  closeButton?.addEventListener('click', async () => {
    const edgeId = document.querySelector<HTMLSelectElement>('#closure-edge')?.value;
    if (!edgeId) { showToast('Select a road from the real OSM dataset first.', 'error'); return; }
    if (!sourceNodeId || !destinationNodeId) { showToast('Choose route endpoints on Explorer before simulating a closure.', 'error'); return; }
    try {
      const edge = await api.edge(edgeId);
      const original = await api.route(sourceNodeId, destinationNodeId, algorithm, costMode);
      closureBefore = original;
      closureNoRoute = false;
      const state = await api.closeEdge(edgeId, document.querySelector<HTMLInputElement>('#close-paired')?.checked ?? false, edge.graphVersion);
      cityMap?.showClosedEdges(state.closedEdgeIds);
      const detour = await api.route(sourceNodeId, destinationNodeId, algorithm, costMode);
      clearCorridorResults();
      clearAlternativeRoute();
      routeResult = detour;
      closureAfter = routeResult;
      cityMap?.setRoute(routeResult, original);
      applyAlternativeRoute(routeResult, original, true);
      const target = document.querySelector<HTMLElement>('#closure-results');
      if (target) target.innerHTML = `<div class="closure-notice">SIMULATED ROAD CLOSURE<br><small>${escapeHtml(edge.name ?? edge.id)} · graph v${state.graphVersion}</small></div>`;
      renderClosureComparison(); showToast('Road closure simulated in GraphManager; route recalculated by Java.', 'success');
    } catch (error) {
      if (error instanceof ApiError && error.code === 'NO_ROUTE') {
        clearCorridorResults();
        routeResult = null;
        closureAfter = null;
        closureNoRoute = true;
        clearAlternativeRoute();
        alternativeRoute = closureBefore;
        cityMap?.setRoute(null, closureBefore);
        renderClosureComparison();
      }
      showToast(error instanceof Error ? error.message : 'Closure could not be applied.', 'error');
    }
  });
  document.querySelector<HTMLButtonElement>('#reset-closures')?.addEventListener('click', async () => {
    try {
      const state = await api.resetClosures();
      cityMap?.showClosedEdges(state.closedEdgeIds);
      clearCorridorResults();
      const notice = document.querySelector<HTMLElement>('#closure-results');
      if (notice) notice.textContent = `CLOSURES RESET · graph v${state.graphVersion}`;
      if (sourceNodeId && destinationNodeId) {
        routeResult = await api.route(sourceNodeId, destinationNodeId, algorithm, costMode);
        closureBefore = routeResult; closureAfter = null;
        closureNoRoute = false;
        clearAlternativeRoute();
        cityMap?.setRoute(routeResult);
        requestAlternativeRoute(routeResult);
        renderClosureComparison();
      }
      showToast(`All closures reset · graph version ${state.graphVersion}.`, 'success');
    } catch (error) { showToast(error instanceof Error ? error.message : 'Could not reset closures.', 'error'); }
  });
}

function renderClosureComparison(): void {
  if (view !== 'simulations') return;
  const before = closureBefore;
  const after = closureAfter;
  const root = document.querySelector<HTMLElement>('#secondary-result');
  if (!root) return;
  const samePath = before && after && before.edgeIds.length === after.edgeIds.length && before.edgeIds.every((id, index) => id === after.edgeIds[index]);
  root.innerHTML = `<div class="before-after"><article><small>ORIGINAL ROUTE</small><b>${before ? formatDistance(before.distanceMeters) : '—'}</b><span>${before ? `${formatTime(before.estimatedSeconds)} · graph v${before.graphVersion}` : 'Choose endpoints in Explorer'}</span><em>${before ? 'Calculated before closure' : 'No route loaded'}</em></article><article class="after-card"><small>${closureNoRoute ? 'NO ROUTE AVAILABLE' : after ? 'RECALCULATED ROUTE' : 'CURRENT ROUTE'}</small><b>${closureNoRoute ? '—' : after ? formatDistance(after.distanceMeters) : before ? formatDistance(before.distanceMeters) : '—'}</b><span>${closureNoRoute ? 'Current closures block every path' : after ? `${formatTime(after.estimatedSeconds)} · graph v${after.graphVersion}` : before ? `${formatTime(before.estimatedSeconds)} · graph v${before.graphVersion}` : 'No route loaded'}</span><em>${closureNoRoute ? 'No alternative route' : after ? samePath ? 'Path unchanged · selected edge was not used' : 'Java-calculated detour' : 'No active detour'}</em></article></div>${before && after && !samePath ? `<div class="delta-stat">Distance change <b>${after.distanceMeters >= before.distanceMeters ? '+' : '−'}${formatDistance(Math.abs(after.distanceMeters - before.distanceMeters))}</b><small>Calculated from both Java route responses</small></div>` : !before ? '<p class="data-note">Run a route on Explorer, then select a road to simulate its closure.</p>' : ''}`;
}

async function refreshHealth(): Promise<void> {
  try { setEngineStatus(await api.health()); }
  catch { setEngineStatus(null); }
}

function initGlobalControls(): void {
  initPreviewControls();
  document.querySelectorAll<HTMLButtonElement>('.experience-option').forEach((button) => button.addEventListener('click', () => {
    const nextExperience = button.dataset.experience as ExperienceName;
    shell.dataset.experience = nextExperience;
    demoCityWorkspace.setAttribute('aria-hidden', String(nextExperience !== 'demo-city'));
    document.querySelectorAll<HTMLButtonElement>('.experience-option').forEach((option) => {
      const selected = option.dataset.experience === nextExperience;
      option.classList.toggle('is-active', selected);
      option.setAttribute('aria-pressed', String(selected));
    });
    if (nextExperience === 'demo-city' && !demoCityFrame.hasAttribute('src')) {
      const source = demoCityFrame.dataset.src;
      if (source) demoCityFrame.src = source;
    }
  }));
  document.querySelectorAll<HTMLButtonElement>('.nav-item').forEach((button) => button.addEventListener('click', () => {
    view = button.dataset.view as ViewName;
    if (view !== 'places') cityMap?.setCorridorPlaceIds(null);
    cityMap?.setRoadPickHandler(undefined);
    updateNav(); renderAlternateView();
  }));
  themeSelect.addEventListener('change', () => {
    themeName = resolveTheme(themeSelect.value);
    shell.dataset.theme = themeName;
    cityMap?.applyTheme(THEMES[themeName]);
  });
  document.querySelector<HTMLButtonElement>('#zoom-in')?.addEventListener('click', () => cityMap?.zoomIn());
  document.querySelector<HTMLButtonElement>('#zoom-out')?.addEventListener('click', () => cityMap?.zoomOut());
  document.querySelector<HTMLButtonElement>('#compass')?.addEventListener('click', () => cityMap?.resetNorth());
  document.querySelector<HTMLButtonElement>('#reset-camera')?.addEventListener('click', () => {
    if (metadata && cityMap) cityMap.resetCamera([(metadata.bounds.west + metadata.bounds.east) / 2, (metadata.bounds.south + metadata.bounds.north) / 2]);
  });
  document.querySelector<HTMLButtonElement>('#layers-fab')?.addEventListener('click', (event) => {
    const button = event.currentTarget as HTMLButtonElement;
    const open = layerPopover.hidden;
    layerPopover.hidden = !open;
    button.setAttribute('aria-expanded', String(open));
  });
  layerPopover.querySelectorAll<HTMLInputElement>('[data-layer]').forEach((input) => input.addEventListener('change', () => {
    const key = input.dataset.layer as keyof MapLayerState;
    layerState[key] = input.checked;
    cityMap?.setLayerState(layerState);
    document.querySelectorAll<HTMLInputElement>(`.quick-layer-list [data-layer="${key}"]`).forEach((mirror) => { mirror.checked = input.checked; });
  }));
}

async function start(): Promise<void> {
  initGlobalControls();
  try {
    const [healthResult, graphResult, demo, visualContext] = await Promise.all([
      api.health(), api.graph(), fetch('/map-data/dataset-metadata.json').then(async (res) => {
        if (!res.ok) throw new Error(`Dataset metadata returned ${res.status}`);
        return await res.json() as { closureDemoPair: { available: boolean; sourceNodeId?: string; destinationNodeId?: string; closedEdgeId?: string }; buildingCount: number; buildingFallbackHeightCount: number };
      }),
      fetch('/map-data/visual-context/metadata.json').then(async (res) => {
        if (!res.ok) throw new Error(`Visual context metadata returned ${res.status}`);
        return await res.json() as VisualContextMetadata;
      }),
    ]);
    metadata = graphResult;
    visualContextMetadata = visualContext;
    buildingCount = demo.buildingCount;
    buildingFallbackHeightCount = demo.buildingFallbackHeightCount;
    const heightLegend = document.querySelector<HTMLElement>('#height-legend');
    if (heightLegend && buildingFallbackHeightCount > 0) {
      heightLegend.hidden = false;
      heightLegend.textContent = `OSM context ${visualContext.buildingCount.toLocaleString()} buildings · ${visualContext.buildingFallbackHeightCount.toLocaleString()} display-only heights estimated`;
      heightLegend.title = `Verified OSM context: ${visualContext.buildingCount.toLocaleString()} footprints and ${visualContext.roadWayCount.toLocaleString()} road ways within ${visualContext.bufferKilometers} km. Context fallback heights: ${visualContext.buildingFallbackHeightCount.toLocaleString()}/${visualContext.buildingCount.toLocaleString()}; core fallback heights: ${buildingFallbackHeightCount}/${buildingCount}. Fallback heights affect display only.`;
    }
    setEngineStatus(healthResult);
    if (!healthResult.datasetLoaded) throw new Error(healthResult.warnings[0] ?? 'The Java API has no loaded routing graph.');
    if (!demo.closureDemoPair.available || !demo.closureDemoPair.sourceNodeId || !demo.closureDemoPair.destinationNodeId) {
      throw new Error('The imported OSM graph has no verified reachable source/destination pair.');
    }
    sourceNodeId = demo.closureDemoPair.sourceNodeId;
    destinationNodeId = demo.closureDemoPair.destinationNodeId;
    demoClosureEdgeId = demo.closureDemoPair.closedEdgeId ?? '';
    if (!graphResult.supportedCostModes.includes('ESTIMATED_FASTEST')) costMode = 'SHORTEST_DISTANCE';
    const center: [number, number] = [(graphResult.bounds.west + graphResult.bounds.east) / 2, (graphResult.bounds.south + graphResult.bounds.north) / 2];
    const { CityMap } = await import('./map/map-view');
    cityMap = new CityMap(document.querySelector<HTMLElement>('#map')!, center);
    cityMap.setPickHandler((lat, lon) => void snapPoint(lat, lon));
    cityMap.setPreviewStateHandler(updatePreviewState);
    cityMap.setBearingHandler((bearing) => { document.documentElement.style.setProperty('--bearing', `${-bearing}deg`); });
    await cityMap.loadData();

    // Initialize friendly place names and markers for default endpoints
    await geocoder.local.load();
    const initialSrcPlace = geocoder.local.findNearestPlace(16.4630795, 80.4996192, 250);
    const initialDstPlace = geocoder.local.findNearestPlace(16.4643373, 80.5085638, 250);
    sourceDisplayName = initialSrcPlace ? initialSrcPlace.name : 'Nirukonda / SRM Campus';
    destinationDisplayName = initialDstPlace ? initialDstPlace.name : 'Gate - 3 / Campus Exit';
    sourcePlace = initialSrcPlace ?? { id: sourceNodeId, name: sourceDisplayName, category: 'neighbourhood', locality: 'Neerukonda', lat: 16.4630795, lon: 80.4996192, source: 'osm', routable: true };
    destinationPlace = initialDstPlace ?? { id: destinationNodeId, name: destinationDisplayName, category: 'building', locality: 'SRM Campus', lat: 16.4643373, lon: 80.5085638, source: 'osm', routable: true };
    cityMap.setSourcePlaceMarker(sourcePlace);
    cityMap.setDestinationPlaceMarker(destinationPlace);

    routeResult = await api.route(sourceNodeId, destinationNodeId, algorithm, costMode);
    cityMap.setRoute(routeResult);
    requestAlternativeRoute(routeResult);
    renderExplorer(); renderSummary();
  } catch (error) {
    setEngineStatus(null);
    renderExplorer(); renderSummary();
    const detail = error instanceof Error ? error.message : 'Unexpected application startup error.';
    showToast(`PATHFINDER X could not load: ${detail}`, 'error');
    console.error('PATHFINDER X startup failed:', error);
  }
}

document.addEventListener('click', (e) => {
  const target = e.target as HTMLElement;
  if (!target.closest('.endpoint-row')) {
    const srcDropdown = document.querySelector<HTMLElement>('#source-dropdown');
    const dstDropdown = document.querySelector<HTMLElement>('#destination-dropdown');
    if (srcDropdown) srcDropdown.hidden = true;
    if (dstDropdown) dstDropdown.hidden = true;
  }
});

updateNav();
void start();
window.setInterval(() => { void refreshHealth(); }, 15000);
