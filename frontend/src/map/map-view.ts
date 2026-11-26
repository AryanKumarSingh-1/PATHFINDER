import 'maplibre-gl/dist/maplibre-gl.css';
import { LngLatBounds, Map as MapLibreMap, Marker, Popup, setWorkerUrl, type GeoJSONSource, type StyleSpecification } from 'maplibre-gl';
import mapLibreWorkerUrl from 'maplibre-gl/dist/maplibre-gl-worker.mjs?url';
import { api, type FeatureCollection, type RouteResponse } from '../api';
import type { GeocodingResult } from '../search/types';
import { NIGHT_CYAN, type Theme } from '../theme';
import { formatDistance } from '../utils/format';
import { RoutePreviewController, type RoutePreviewState } from './route-preview';

declare global { interface Window { map?: MapLibreMap } }

const EMPTY: FeatureCollection = { type: 'FeatureCollection', features: [] };
const CONTEXT_ROAD_DISTANCE_OPACITY: unknown[] = ['interpolate', ['linear'], ['get', 'visualDistanceKm'],
  0, 0.78, 1, 0.68, 2, 0.56, 4, 0.39, 6, 0.25, 8, 0.14, 9.5, 0.07];
const CONTEXT_ROAD_CLASS_OPACITY: unknown[] = ['match', ['get', 'roadType'],
  'motorway', 1, 'trunk', 0.94, 'primary', 0.86, 'secondary', 0.76, 'tertiary', 0.66,
  'residential', 0.56, 'unclassified', 0.50, 'living_street', 0.46, 'service', 0.4, 'track', 0.32, 0.42];
const CONTEXT_ROAD_OPACITY: unknown[] = ['*', CONTEXT_ROAD_DISTANCE_OPACITY, CONTEXT_ROAD_CLASS_OPACITY];
const ROAD_WIDTH_METERS: unknown[] = [
  'case',
  ['>', ['to-number', ['get', 'width'], 0], 0], ['to-number', ['get', 'width'], 0],
  ['>', ['to-number', ['get', 'lanes'], 0], 0], ['*', ['to-number', ['get', 'lanes'], 0], 3.25],
  ['match', ['get', 'roadType'], 'motorway', 16, 'trunk', 14, 'primary', 12, 'secondary', 9,
    'tertiary', 7, 'residential', 5.8, 'unclassified', 5.8, 'living_street', 5.2, 'service', 4.2, 'track', 3.4, 5.5],
];
function roadWidth(scale: number): never {
  return ['interpolate', ['linear'], ['zoom'], 12, ['max', 0.35, ['*', ROAD_WIDTH_METERS, 0.045 * scale]],
    14, ['*', ROAD_WIDTH_METERS, 0.17 * scale], 16, ['*', ROAD_WIDTH_METERS, 0.48 * scale],
    18, ['*', ROAD_WIDTH_METERS, 0.96 * scale]] as never;
}

setWorkerUrl(mapLibreWorkerUrl);
const baseStyle: StyleSpecification = {
  version: 8,
  sources: {},
  layers: [{ id: 'bg', type: 'background', paint: { 'background-color': NIGHT_CYAN.ground } }],
};

export type MapLayerState = {
  roads: boolean;
  buildings: boolean;
  terrain: boolean;
  hillshade: boolean;
  water: boolean;
  landuse: boolean;
  places: boolean;
  route: boolean;
};
export type PickedNode = { id: string; lat: number; lon: number };

export class CityMap {
  readonly map: MapLibreMap;
  private readonly routePreview = new RoutePreviewController();
  private activeRoute: RouteResponse | null = null;
  private ready: Promise<void>;
  private layersInstalled = false;
  private routeMarker?: Marker;
  private startMarker?: Marker;
  private endMarker?: Marker;
  private sourcePlaceMarker?: Marker;
  private destinationPlaceMarker?: Marker;
  private placeMarkers: Marker[] = [];
  private roads: FeatureCollection = EMPTY;
  private buildings: FeatureCollection = EMPTY;
  private places: FeatureCollection = EMPTY;
  private landuse: FeatureCollection = EMPTY;
  private contextBuildings: FeatureCollection = EMPTY;
  private contextRoads: FeatureCollection = EMPTY;
  private contextLanduse: FeatureCollection = EMPTY;
  private theme: Theme = NIGHT_CYAN;
  private onPick?: (lat: number, lon: number) => void;
  private onRoadPick?: (edgeId: string) => void;
  private onBearing?: (bearing: number) => void;
  private placeCategoryFilter: Set<string> | null = null;
  private corridorPlaceIds: Set<string> | null = null;

  constructor(container: HTMLElement, center: [number, number]) {
    let resolveReady!: () => void;
    let rejectReady!: (error: unknown) => void;
    this.ready = new Promise<void>((resolve, reject) => { resolveReady = resolve; rejectReady = reject; });
    void this.ready.catch(() => undefined);
    this.map = new MapLibreMap({
      container,
      style: baseStyle,
      center,
      zoom: 15.2,
      pitch: 62,
      bearing: 28,
      minZoom: 12,
      maxZoom: 19,
      maxPitch: 78,
      attributionControl: false,
      logoPosition: 'bottom-left',
      cooperativeGestures: true,
    });
    window.map = this.map;
    this.map.once('load', () => {
      try { this.installLayers(); this.layersInstalled = true; resolveReady(); }
      catch (error) { rejectReady(error); }
    });
    this.map.on('error', (event) => { if (!this.layersInstalled) rejectReady(event.error); });
    this.map.on('click', (event) => {
      const road = this.map.queryRenderedFeatures(event.point, { layers: this.map.getLayer('roads-core') ? ['roads-core'] : [] })[0];
      const edgeId = road?.properties?.edgeId;
      if (typeof edgeId === 'string' && this.onRoadPick) this.onRoadPick(edgeId);
      else this.onPick?.(event.lngLat.lat, event.lngLat.lng);
    });
    this.map.on('rotate', () => this.onBearing?.(this.map.getBearing()));
  }

  private installLayers(): void {
    // 3D Terrain DEM source (AWS Open Data Terrarium: 3DEP / SRTM 30m / Copernicus GLO-30)
    this.map.addSource('terrain-dem', {
      type: 'raster-dem',
      tiles: ['https://s3.amazonaws.com/elevation-tiles-prod/terrarium/{z}/{x}/{y}.png'],
      tileSize: 256,
      encoding: 'terrarium',
      maxzoom: 15,
    });
    this.map.setTerrain({ source: 'terrain-dem', exaggeration: 1.0 });

    this.map.addSource('visual-context-landuse', { type: 'geojson', data: this.contextLanduse as never });
    this.map.addSource('visual-context-roads', { type: 'geojson', data: this.contextRoads as never });
    this.map.addSource('visual-context-buildings', { type: 'geojson', data: this.contextBuildings as never });
    this.map.addSource('lane-markings', { type: 'geojson', data: EMPTY as never });
    this.map.addSource('crossings', { type: 'geojson', data: EMPTY as never });
    this.map.addSource('landuse', { type: 'geojson', data: this.landuse as never });
    this.map.addSource('roads', { type: 'geojson', data: this.roads as never, promoteId: 'edgeId' });
    this.map.addSource('buildings', { type: 'geojson', data: this.buildings as never });
    this.map.addSource('route', { type: 'geojson', data: EMPTY as never });
    this.map.addSource('route-alt', { type: 'geojson', data: EMPTY as never });
    this.map.addSource('closed', { type: 'geojson', data: EMPTY as never });

    // Terrain Hillshade — Topographic relief matched to regional terrain and hills
    this.map.addLayer({
      id: 'terrain-hillshade', type: 'hillshade', source: 'terrain-dem',
      paint: {
        'hillshade-exaggeration': 0.32,
        'hillshade-shadow-color': '#020612',
        'hillshade-highlight-color': '#3a5278',
        'hillshade-accent-color': '#22324c',
      },
    });

    // Real Environmental Layers — Agricultural Fields, Farmland & Forest Ridges
    this.map.addLayer({ id: 'visual-context-farmland-fill', type: 'fill', source: 'visual-context-landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'farmland'], ['==', ['get', 'landuse'], 'farmyard'], ['==', ['get', 'landuse'], 'orchard'], ['==', ['get', 'landuse'], 'allotments'], ['==', ['get', 'landuse'], 'plant_nursery']],
      paint: { 'fill-color': this.theme.farmland, 'fill-opacity': 0.50, 'fill-outline-color': '#1a3322' } });
    this.map.addLayer({ id: 'core-farmland-fill', type: 'fill', source: 'landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'farmland'], ['==', ['get', 'landuse'], 'farmyard'], ['==', ['get', 'landuse'], 'orchard'], ['==', ['get', 'landuse'], 'allotments'], ['==', ['get', 'landuse'], 'plant_nursery']],
      paint: { 'fill-color': this.theme.farmland, 'fill-opacity': 0.55, 'fill-outline-color': '#1d3826' } });

    this.map.addLayer({ id: 'visual-context-forest-fill', type: 'fill', source: 'visual-context-landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'forest'], ['==', ['get', 'natural'], 'wood'], ['==', ['get', 'natural'], 'scrub'], ['==', ['get', 'natural'], 'heath']],
      paint: { 'fill-color': this.theme.forest, 'fill-opacity': 0.55, 'fill-outline-color': '#132a1c' } });
    this.map.addLayer({ id: 'core-forest-fill', type: 'fill', source: 'landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'forest'], ['==', ['get', 'natural'], 'wood'], ['==', ['get', 'natural'], 'scrub'], ['==', ['get', 'natural'], 'heath']],
      paint: { 'fill-color': this.theme.forest, 'fill-opacity': 0.60, 'fill-outline-color': '#153020' } });

    this.map.addLayer({ id: 'visual-context-grass-fill', type: 'fill', source: 'visual-context-landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'meadow'], ['==', ['get', 'landuse'], 'grass'], ['==', ['get', 'natural'], 'grassland'], ['==', ['get', 'leisure'], 'park'], ['==', ['get', 'leisure'], 'pitch'], ['==', ['get', 'leisure'], 'garden'], ['==', ['get', 'leisure'], 'recreation_ground']],
      paint: { 'fill-color': this.theme.grass, 'fill-opacity': 0.45 } });
    this.map.addLayer({ id: 'core-grass-fill', type: 'fill', source: 'landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'meadow'], ['==', ['get', 'landuse'], 'grass'], ['==', ['get', 'natural'], 'grassland'], ['==', ['get', 'leisure'], 'park'], ['==', ['get', 'leisure'], 'pitch'], ['==', ['get', 'leisure'], 'garden'], ['==', ['get', 'leisure'], 'recreation_ground']],
      paint: { 'fill-color': this.theme.grass, 'fill-opacity': 0.50 } });

    this.map.addLayer({ id: 'visual-context-urban-fill', type: 'fill', source: 'visual-context-landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'residential'], ['==', ['get', 'landuse'], 'industrial'], ['==', ['get', 'landuse'], 'commercial'], ['==', ['get', 'landuse'], 'construction']],
      paint: { 'fill-color': this.theme.urbanLanduse, 'fill-opacity': 0.38 } });
    this.map.addLayer({ id: 'core-urban-fill', type: 'fill', source: 'landuse',
      filter: ['any', ['==', ['get', 'landuse'], 'residential'], ['==', ['get', 'landuse'], 'industrial'], ['==', ['get', 'landuse'], 'commercial'], ['==', ['get', 'landuse'], 'construction']],
      paint: { 'fill-color': this.theme.urbanLanduse, 'fill-opacity': 0.42 } });

    // Real Water Bodies & Waterways (Krishna River, Canals, Cheruvu Tanks, Reservoirs)
    this.map.addLayer({ id: 'visual-context-water-fill', type: 'fill', source: 'visual-context-landuse',
      filter: ['any', ['==', ['get', 'natural'], 'water'], ['==', ['get', 'waterway'], 'riverbank'], ['has', 'water']],
      paint: { 'fill-color': this.theme.water, 'fill-opacity': 0.90, 'fill-outline-color': '#163f6a' } });
    this.map.addLayer({ id: 'core-water-fill', type: 'fill', source: 'landuse',
      filter: ['any', ['==', ['get', 'natural'], 'water'], ['==', ['get', 'waterway'], 'riverbank'], ['has', 'water']],
      paint: { 'fill-color': this.theme.water, 'fill-opacity': 0.92, 'fill-outline-color': '#1a4878' } });

    this.map.addLayer({ id: 'visual-context-waterway-lines', type: 'line', source: 'visual-context-landuse',
      filter: ['all', ['==', ['geometry-type'], 'LineString'], ['in', ['get', 'waterway'], ['literal', ['river', 'canal', 'stream', 'drain', 'ditch']]]],
      paint: { 'line-color': this.theme.water, 'line-width': ['interpolate', ['linear'], ['zoom'], 12, 1.3, 16, 3.8], 'line-opacity': 0.85 } });
    this.map.addLayer({ id: 'core-waterway-lines', type: 'line', source: 'landuse',
      filter: ['all', ['==', ['geometry-type'], 'LineString'], ['in', ['get', 'waterway'], ['literal', ['river', 'canal', 'stream', 'drain', 'ditch']]]],
      paint: { 'line-color': this.theme.water, 'line-width': ['interpolate', ['linear'], ['zoom'], 12, 1.5, 16, 4.2], 'line-opacity': 0.88 } });

    this.map.addLayer({ id: 'visual-context-roads-casing', type: 'line', source: 'visual-context-roads',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.roadCasing, 'line-opacity': ['*', CONTEXT_ROAD_OPACITY, 0.48] as never, 'line-width': roadWidth(2.25) } });
    this.map.addLayer({ id: 'visual-context-roads', type: 'line', source: 'visual-context-roads',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.roadCore, 'line-opacity': CONTEXT_ROAD_OPACITY as never, 'line-width': roadWidth(1.65) } });
    this.map.addLayer({ id: 'visual-context-buildings-3d', type: 'fill-extrusion', source: 'visual-context-buildings',
      paint: { 'fill-extrusion-color': ['interpolate', ['linear'], ['get', 'height'], 5, this.theme.buildingLow, 60, this.theme.buildingHigh],
        'fill-extrusion-height': ['get', 'height'], 'fill-extrusion-base': ['coalesce', ['get', 'minHeight'], 0],
        'fill-extrusion-opacity': this.theme.contextBuildingOpacity, 'fill-extrusion-vertical-gradient': true } });
    this.map.addLayer({ id: 'roads-casing', type: 'line', source: 'roads',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.roadCasing, 'line-width': roadWidth(2.25) } });
    this.map.addLayer({ id: 'roads-core', type: 'line', source: 'roads',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.roadCore, 'line-opacity': 0.86, 'line-width': roadWidth(1.45) } });
    this.map.addLayer({ id: 'lane-markings', type: 'line', source: 'lane-markings',
      filter: ['==', ['get', 'laneMarkings'], 'yes'], layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.roadMarking, 'line-opacity': 0.76,
        'line-width': ['interpolate', ['linear'], ['zoom'], 13, 0.7, 16, 1.1, 18, 1.5], 'line-dasharray': [1.4, 1.1] } });
    this.map.addLayer({ id: 'crossings', type: 'circle', source: 'crossings',
      paint: { 'circle-radius': ['case', ['==', ['get', 'crossingMarkings'], 'yes'], 5, 3.5],
        'circle-color': ['case', ['==', ['get', 'crossingMarkings'], 'yes'], this.theme.roadMarking, this.theme.roadCore],
        'circle-stroke-color': this.theme.route, 'circle-stroke-width': 1.2, 'circle-opacity': 0.92 } });
    this.map.addLayer({ id: 'buildings-3d', type: 'fill-extrusion', source: 'buildings',
      paint: {
        'fill-extrusion-color': ['interpolate', ['linear'], ['get', 'height'], 5, this.theme.buildingLow, 60, this.theme.buildingHigh],
        'fill-extrusion-height': ['get', 'height'],
        'fill-extrusion-base': ['coalesce', ['get', 'minHeight'], 0],
        'fill-extrusion-opacity': this.theme.buildingOpacity,
        'fill-extrusion-vertical-gradient': true,
      } });
    this.map.addLayer({ id: 'closed-halo', type: 'line', source: 'closed',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.workZone, 'line-width': 8, 'line-opacity': 0.16, 'line-blur': 1.2, 'line-dasharray': [1.2, 1.2] } });
    this.map.addLayer({ id: 'closed-core', type: 'line', source: 'closed',
      paint: { 'line-color': this.theme.closed, 'line-width': 3.5 } });
    this.map.addLayer({ id: 'route-alt-glow', type: 'line', source: 'route-alt',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.routeAlt, 'line-width': 7, 'line-opacity': 0.10, 'line-blur': 1.2 } });
    this.map.addLayer({ id: 'route-alt-core', type: 'line', source: 'route-alt',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.routeAlt, 'line-width': 3, 'line-opacity': 0.78, 'line-dasharray': [1.6, 1.1] } });
    this.map.addLayer({ id: 'route-glow', type: 'line', source: 'route',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.routeGlow, 'line-width': 7, 'line-opacity': 0.11, 'line-blur': 1.2 } });
    this.map.addLayer({ id: 'route-core', type: 'line', source: 'route',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': this.theme.route, 'line-width': 3.5 } });
    this.map.addLayer({ id: 'route-highlight', type: 'line', source: 'route',
      layout: { 'line-cap': 'round', 'line-join': 'round' },
      paint: { 'line-color': '#d6e8e9', 'line-width': 0.7, 'line-opacity': 0.32 } });
    this.routePreview.attach(this.map);
    this.applySky();
  }

  async loadData(): Promise<void> {
    const [roads, buildings, places, landuseResponse, contextBuildings, contextRoads, contextLanduse, laneMarkings, crossings] = await Promise.all([
      api.roads(), api.buildings(), api.places(), fetch('/map-data/landuse.geojson').then(async (res) => {
        if (!res.ok) throw new Error(`Land use data returned ${res.status}`);
        return await res.json() as FeatureCollection;
      }),
      fetch('/map-data/visual-context/buildings.geojson').then((response) => readMapAsset('Visual context buildings', response)),
      fetch('/map-data/visual-context/roads.geojson').then((response) => readMapAsset('Visual context roads', response)),
      fetch('/map-data/visual-context/landuse.geojson').then((response) => readMapAsset('Visual context land use', response)),
      fetch('/map-data/visual-context/lane-markings.geojson').then((response) => readMapAsset('OSM lane markings', response)),
      fetch('/map-data/visual-context/crossings.geojson').then((response) => readMapAsset('OSM crossings', response)),
    ]);
    this.roads = roads;
    this.buildings = buildings;
    this.places = places;
    this.landuse = landuseResponse;
    this.contextBuildings = contextBuildings;
    this.contextRoads = contextRoads;
    this.contextLanduse = contextLanduse;
    await this.ready;
    this.setSourceData('roads', roads);
    this.setSourceData('buildings', buildings);
    this.setSourceData('landuse', landuseResponse);
    this.setSourceData('visual-context-buildings', contextBuildings);
    this.setSourceData('visual-context-roads', contextRoads);
    this.setSourceData('visual-context-landuse', contextLanduse);
    this.setSourceData('lane-markings', laneMarkings);
    this.setSourceData('crossings', crossings);
    this.placeMarkers.forEach((marker) => marker.remove());
    this.placeMarkers = [];
    for (const feature of places.features) {
      if (feature.geometry.type !== 'Point' || !Array.isArray(feature.geometry.coordinates)) continue;
      const [lon, lat] = feature.geometry.coordinates as [number, number];
      const markerEl = document.createElement('button');
      markerEl.type = 'button';
      markerEl.className = 'place-dot';
      markerEl.setAttribute('aria-label', String(feature.properties.name ?? feature.properties.category ?? 'Map place'));
      markerEl.title = `${String(feature.properties.name ?? 'Unnamed place')} · ${String(feature.properties.category ?? 'place')}`;
      markerEl.addEventListener('click', (event) => {
        event.stopPropagation();
        const detail = document.createElement('div');
        detail.className = 'place-popup-content';
        const name = document.createElement('strong');
        name.textContent = String(feature.properties.name ?? 'Unnamed OSM place');
        const category = document.createElement('span');
        category.textContent = String(feature.properties.category ?? 'place');
        const osmId = document.createElement('small');
        osmId.textContent = String(feature.properties.id ?? feature.id ?? 'OpenStreetMap');
        detail.append(name, category, osmId);
        new Popup({ closeButton: true, closeOnClick: true, offset: 16 })
          .setLngLat([lon, lat]).setDOMContent(detail).addTo(this.map);
      });
      const marker = new Marker({ element: markerEl, anchor: 'center' }).setLngLat([lon, lat]).addTo(this.map);
      this.placeMarkers.push(marker);
    }
  }

  setRoute(route: RouteResponse | null, alternative: RouteResponse | null = null): void {
    this.activeRoute = route;
    const source = this.map.getSource('route') as GeoJSONSource | undefined;
    source?.setData(route ? {
      type: 'FeatureCollection', features: [{
        type: 'Feature', properties: { datasetId: route.datasetId, graphVersion: route.graphVersion },
        geometry: route.geometry,
      }],
    } as never : EMPTY as never);
    this.routePreview.setRoute(route);
    this.setAlternativeRoute(alternative);
    this.routeMarker?.remove();
    this.startMarker?.remove();
    this.endMarker?.remove();
    const frameRoute = route ?? alternative;
    if (!frameRoute || frameRoute.geometry.coordinates.length < 2) return;
    const coords = frameRoute.geometry.coordinates;
    const start = coords[0];
    const end = coords[coords.length - 1];
    this.startMarker = this.makePin('A', 'route-pin start-pin').setLngLat(start).addTo(this.map);
    this.endMarker = this.makePin('B', 'route-pin end-pin').setLngLat(end).addTo(this.map);
    const midpoint = coords[Math.floor(coords.length / 2)];
    if (route) {
      this.routeMarker = new Marker({ element: this.distanceChip(formatDistance(route.distanceMeters)), anchor: 'bottom' })
        .setLngLat(midpoint).addTo(this.map);
    }
    const bounds = new LngLatBounds(start, start);
    coords.forEach((point) => bounds.extend(point));
    const first = coords[0];
    const last = coords[coords.length - 1];
    this.map.once('moveend', () => this.maximizeRouteFrame(coords));
    const mobile = this.map.getContainer().clientWidth <= 820;
    this.map.fitBounds(bounds, { padding: mobile
      ? { top: 132, bottom: 112, left: 20, right: 20 }
      : { top: 118, bottom: 138, left: 300, right: 320 },
      maxZoom: mobile ? 15.6 : 14.8, pitch: 62, bearing: 28, duration: 1400 });
  }

  setAlternativeRoute(alternative: RouteResponse | null): void {
    const source = this.map.getSource('route-alt') as GeoJSONSource | undefined;
    const primary = this.activeRoute;
    const sameEndpoints = alternative && (!primary || (primary.datasetId === alternative.datasetId
      && primary.sourceNodeId === alternative.sourceNodeId
      && primary.destinationNodeId === alternative.destinationNodeId));
    const samePath = primary && alternative && primary.edgeIds.length === alternative.edgeIds.length
      && primary.edgeIds.every((edgeId, index) => edgeId === alternative.edgeIds[index]);
    source?.setData(sameEndpoints && alternative && !samePath ? {
      type: 'FeatureCollection', features: [{
        type: 'Feature', properties: { datasetId: alternative.datasetId, graphVersion: alternative.graphVersion, algorithm: alternative.algorithm },
        geometry: alternative.geometry,
      }],
    } as never : EMPTY as never);
  }

  private maximizeRouteFrame(coords: [number, number][]): void {
    const { clientWidth: width, clientHeight: height } = this.map.getContainer();
    if (width < 900 || width <= 680 || height <= 210 || coords.length === 0) return;

    const safe = { left: 300, right: width - 320, top: 118, bottom: height - 138 };
    if (safe.right <= safe.left || safe.bottom <= safe.top) return;
    const projectedBounds = () => {
      const points = coords.map((coordinate) => this.map.project(coordinate));
      return {
        minX: Math.min(...points.map((point) => point.x)),
        maxX: Math.max(...points.map((point) => point.x)),
        minY: Math.min(...points.map((point) => point.y)),
        maxY: Math.max(...points.map((point) => point.y)),
      };
    };
    const fits = () => {
      const bounds = projectedBounds();
      return bounds.minX >= safe.left + 8 && bounds.maxX <= safe.right - 8
        && bounds.minY >= safe.top + 8 && bounds.maxY <= safe.bottom - 8;
    };

    const bounds = projectedBounds();
    const routeCenter = [(bounds.minX + bounds.maxX) / 2, (bounds.minY + bounds.maxY) / 2] as const;
    const targetCenter = [(safe.left + safe.right) / 2, safe.top + (safe.bottom - safe.top) * 0.62] as const;
    const screenCenter = this.map.project(this.map.getCenter());
    this.map.jumpTo({ center: this.map.unproject([
      screenCenter.x - (targetCenter[0] - routeCenter[0]),
      screenCenter.y - (targetCenter[1] - routeCenter[1]),
    ]) });

    const routeFrameMaxZoom = 14.8;
    const startZoom = this.map.getZoom();
    let bestZoom = startZoom;
    for (let step = 1; step <= 20; step += 1) {
      const candidate = Math.min(routeFrameMaxZoom, startZoom + step * 0.1);
      this.map.jumpTo({ zoom: candidate });
      if (!fits()) break;
      bestZoom = candidate;
      if (candidate >= routeFrameMaxZoom) break;
    }
    this.map.jumpTo({ zoom: bestZoom });
  }

  showClosedEdges(closedEdgeIds: string[]): void {
    const closed = new Set(closedEdgeIds);
    const features = this.roads.features.filter((feature) => closed.has(String(feature.properties.edgeId)));
    this.setSourceData('closed', { type: 'FeatureCollection', features });
  }

  setLayerState(state: MapLayerState): void {
    if (state.terrain) {
      this.map.setTerrain({ source: 'terrain-dem', exaggeration: 1.0 });
    } else {
      this.map.setTerrain(null);
    }

    const visibility: [string, boolean][] = [
      ['terrain-hillshade', state.hillshade],
      ['visual-context-water-fill', state.water], ['core-water-fill', state.water],
      ['visual-context-waterway-lines', state.water], ['core-waterway-lines', state.water],
      ['visual-context-farmland-fill', state.landuse], ['core-farmland-fill', state.landuse],
      ['visual-context-forest-fill', state.landuse], ['core-forest-fill', state.landuse],
      ['visual-context-grass-fill', state.landuse], ['core-grass-fill', state.landuse],
      ['visual-context-urban-fill', state.landuse], ['core-urban-fill', state.landuse],
      ['visual-context-roads-casing', state.roads], ['visual-context-roads', state.roads],
      ['roads-casing', state.roads], ['roads-core', state.roads],
      ['lane-markings', state.roads], ['crossings', state.roads],
      ['visual-context-buildings-3d', state.buildings], ['buildings-3d', state.buildings],
      ['route-glow', state.route], ['route-core', state.route], ['route-highlight', state.route],
      ['route-alt-glow', state.route], ['route-alt-core', state.route],
    ];
    for (const [id, visible] of visibility) if (this.map.getLayer(id)) this.map.setLayoutProperty(id, 'visibility', visible ? 'visible' : 'none');
    this.placeMarkers.forEach((marker) => marker.getElement().classList.toggle('is-hidden', !state.places));
    this.sourcePlaceMarker?.getElement().classList.toggle('is-hidden', !state.places);
    this.destinationPlaceMarker?.getElement().classList.toggle('is-hidden', !state.places);
  }

  setSourcePlaceMarker(place: GeocodingResult | null): void {
    this.sourcePlaceMarker?.remove();
    this.sourcePlaceMarker = undefined;
    if (!place) return;
    const el = document.createElement('div');
    el.className = 'place-search-pin source-place-pin';
    el.innerHTML = `<span class="search-pin-dot"></span><span class="search-pin-label">${place.name}</span>`;
    this.sourcePlaceMarker = new Marker({ element: el, anchor: 'bottom' })
      .setLngLat([place.lon, place.lat])
      .addTo(this.map);
  }

  setDestinationPlaceMarker(place: GeocodingResult | null): void {
    this.destinationPlaceMarker?.remove();
    this.destinationPlaceMarker = undefined;
    if (!place) return;
    const el = document.createElement('div');
    el.className = 'place-search-pin destination-place-pin';
    el.innerHTML = `<span class="search-pin-dot"></span><span class="search-pin-label">${place.name}</span>`;
    this.destinationPlaceMarker = new Marker({ element: el, anchor: 'bottom' })
      .setLngLat([place.lon, place.lat])
      .addTo(this.map);
  }

  setPlaceCategories(categories: Set<string> | null): void {
    this.placeCategoryFilter = categories;
    this.applyPlaceFilters();
  }

  setCorridorPlaceIds(placeIds: Set<string> | null): void {
    this.corridorPlaceIds = placeIds;
    this.applyPlaceFilters();
  }

  private applyPlaceFilters(): void {
    const filters: unknown[] = [];
    if (this.placeCategoryFilter !== null) {
      filters.push(['in', ['get', 'category'], ['literal', [...this.placeCategoryFilter]]]);
    }
    if (this.corridorPlaceIds !== null) {
      filters.push(['in', ['get', 'id'], ['literal', [...this.corridorPlaceIds]]]);
    }
    this.placeMarkers.forEach((marker, index) => {
      const feature = this.places.features[index];
      const category = String(feature?.properties.category ?? 'other');
      const id = String(feature?.properties.id ?? feature?.id ?? '');
      const includedInCorridor = this.corridorPlaceIds === null || this.corridorPlaceIds.has(id);
      marker.getElement().classList.toggle('is-hidden', !categoriesHas(this.placeCategoryFilter, category) || !includedInCorridor);
    });
  }

  applyTheme(theme: Theme): void {
    this.theme = theme;
    const paint: [string, string, unknown][] = [
      ['bg', 'background-color', theme.ground],
      ['visual-context-water-fill', 'fill-color', theme.water],
      ['core-water-fill', 'fill-color', theme.water],
      ['visual-context-waterway-lines', 'line-color', theme.water],
      ['core-waterway-lines', 'line-color', theme.water],
      ['visual-context-farmland-fill', 'fill-color', theme.farmland],
      ['core-farmland-fill', 'fill-color', theme.farmland],
      ['visual-context-forest-fill', 'fill-color', theme.forest],
      ['core-forest-fill', 'fill-color', theme.forest],
      ['visual-context-grass-fill', 'fill-color', theme.grass],
      ['core-grass-fill', 'fill-color', theme.grass],
      ['visual-context-urban-fill', 'fill-color', theme.urbanLanduse],
      ['core-urban-fill', 'fill-color', theme.urbanLanduse],
      ['visual-context-roads-casing', 'line-color', theme.roadCasing],
      ['visual-context-roads', 'line-color', theme.roadCore],
      ['visual-context-buildings-3d', 'fill-extrusion-color', ['interpolate', ['linear'], ['get', 'height'], 5, theme.buildingLow, 60, theme.buildingHigh]],
      ['visual-context-buildings-3d', 'fill-extrusion-opacity', theme.contextBuildingOpacity],
      ['roads-casing', 'line-color', theme.roadCasing], ['roads-core', 'line-color', theme.roadCore],
      ['buildings-3d', 'fill-extrusion-color', ['interpolate', ['linear'], ['get', 'height'], 5, theme.buildingLow, 60, theme.buildingHigh]],
      ['buildings-3d', 'fill-extrusion-opacity', theme.buildingOpacity],
      ['lane-markings', 'line-color', theme.roadMarking], ['crossings', 'circle-stroke-color', theme.route],
      ['closed-halo', 'line-color', theme.workZone], ['closed-core', 'line-color', theme.closed],
      ['closed-halo', 'line-color', theme.workZone], ['closed-core', 'line-color', theme.closed],
      ['route-glow', 'line-color', theme.routeGlow], ['route-glow', 'line-width', 7],
      ['route-glow', 'line-opacity', 0.11], ['route-glow', 'line-blur', 1.2],
      ['route-core', 'line-color', theme.route], ['route-core', 'line-width', 3.5],
      ['route-alt-glow', 'line-color', theme.routeAlt], ['route-alt-glow', 'line-width', 7],
      ['route-alt-glow', 'line-opacity', 0.10], ['route-alt-glow', 'line-blur', 1.2],
      ['route-alt-core', 'line-color', theme.routeAlt], ['route-alt-core', 'line-width', 3],
      ['route-alt-core', 'line-opacity', 0.78],
      ['route-alt-glow', 'line-opacity', 0.55],
      ['route-alt-core', 'line-color', theme.routeAlt],
    ];
    for (const [layer, property, value] of paint) if (this.map.getLayer(layer)) this.map.setPaintProperty(layer as never, property as never, value as never);
    if (this.map.getLayer('terrain-hillshade')) {
      const isDaylight = theme.name === 'daylight-clay';
      this.map.setPaintProperty('terrain-hillshade', 'hillshade-shadow-color', isDaylight ? '#8ea2bc' : '#020612');
      this.map.setPaintProperty('terrain-hillshade', 'hillshade-highlight-color', isDaylight ? '#ffffff' : '#3a5278');
      this.map.setPaintProperty('terrain-hillshade', 'hillshade-accent-color', isDaylight ? '#b8c9dc' : '#22324c');
    }
    this.routePreview.setArrowColor(theme.routeArrow);
    this.applySky();
  }

  setPickHandler(handler: ((lat: number, lon: number) => void) | undefined): void { this.onPick = handler; }
  setRoadPickHandler(handler: ((edgeId: string) => void) | undefined): void { this.onRoadPick = handler; }
  setBearingHandler(handler: ((bearing: number) => void) | undefined): void { this.onBearing = handler; }
  setPreviewStateHandler(handler: ((state: RoutePreviewState) => void) | undefined): void { this.routePreview.setStateChangeHandler(handler); }
  playRoutePreview(): void { this.routePreview.play(); }
  pauseRoutePreview(): void { this.routePreview.pause(); }
  resetRoutePreview(): void { this.routePreview.reset(); }
  setRoutePreviewRate(rate: number): void { this.routePreview.setPlaybackRate(rate); }
  setRoutePreviewFollow(follow: boolean): void { this.routePreview.setFollowCamera(follow); }
  realignRoutePreview(): void { this.routePreview.realignCamera(); }
  resetNorth(): void { this.map.easeTo({ bearing: 0, duration: 500 }); }
  resetCamera(center: [number, number]): void { this.map.easeTo({ center, zoom: 15.2, pitch: 62, bearing: 28, duration: 900 }); }
  zoomIn(): void { this.map.zoomIn({ duration: 250 }); }
  zoomOut(): void { this.map.zoomOut({ duration: 250 }); }

  private setSourceData(id: string, data: FeatureCollection): void {
    (this.map.getSource(id) as GeoJSONSource | undefined)?.setData(data as never);
  }

  private applySky(): void {
    this.map.setLight({ anchor: 'viewport', color: this.theme.light.color, intensity: this.theme.light.intensity,
      position: this.theme.light.position } as never);
    const mapWithSky = this.map as MapLibreMap & { setSky?: (options: Record<string, unknown>) => void };
    mapWithSky.setSky?.({ 'sky-color': this.theme.skyTop, 'horizon-color': this.theme.skyHorizon,
      'fog-color': this.theme.fog, 'sky-horizon-blend': 0.40, 'horizon-fog-blend': 0.7,
      'fog-ground-blend': 0.34, 'atmosphere-blend': 0.55 });
  }

  private makePin(label: string, className: string): Marker {
    const element = document.createElement('div');
    element.className = className;
    const text = document.createElement('span');
    text.textContent = label;
    element.append(text);
    return new Marker({ element, anchor: 'bottom' });
  }

  private distanceChip(label: string): HTMLElement {
    const element = document.createElement('div');
    element.className = 'route-distance-chip';
    element.textContent = label;
    return element;
  }
}

async function readMapAsset(label: string, response: Response): Promise<FeatureCollection> {
  if (!response.ok) throw new Error(`${label} returned ${response.status}`);
  return await response.json() as FeatureCollection;
}

function categoriesHas(categories: Set<string> | null, category: string): boolean {
  return categories === null || categories.has(category);
}

