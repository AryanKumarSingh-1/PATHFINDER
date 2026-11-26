import { Marker, type Map as MapLibreMap } from 'maplibre-gl';
import type { RouteResponse } from '../api';

export type PreviewPhase = 'idle' | 'playing' | 'braking' | 'paused' | 'complete';
export type RoutePreviewState = {
  hasRoute: boolean;
  phase: PreviewPhase;
  progress: number;
  remainingMeters: number;
  followCamera: boolean;
  playbackRate: number;
  reducedMotion: boolean;
};

type Position = [number, number];
type RoutePoint = { position: Position; distanceFromStart: number };

const EARTH_RADIUS_METERS = 6_371_008.8;
const BASE_PLAYBACK_METERS_PER_SECOND = 16;
const ACCELERATION_METERS_PER_SECOND_SQUARED = 26;
const REDUCED_MOTION_QUERY = '(prefers-reduced-motion: reduce)';

/** Simulates a navigation arrow along Java-returned route geometry; it does not render a vehicle model. */
export class RoutePreviewController {
  private map?: MapLibreMap;
  private arrowMarker?: Marker;
  private arrowElement?: HTMLDivElement;
  private routePoints: RoutePoint[] = [];
  private routeLengthMeters = 0;
  private traveledMeters = 0;
  private position?: Position;
  private headingDegrees = 0;
  private phase: PreviewPhase = 'idle';
  private velocityMetersPerSecond = 0;
  private playbackRate = 4;
  private followCamera = true;
  private frameId = 0;
  private previousFrameTime = 0;
  private lastFollowUpdate = 0;
  private lastStateUpdate = 0;
  private stateChangeHandler?: (state: RoutePreviewState) => void;
  private arrowTint = '#1fd8f5';

  constructor() {
    this.createArrowMarker();
  }

  private createArrowMarker(): void {
    const el = document.createElement('div');
    el.className = 'nav-arrow-marker';
    el.setAttribute('role', 'img');
    el.setAttribute('aria-label', 'Navigation arrow');
    el.innerHTML = `
      <div class="nav-arrow-pulse"></div>
      <div class="nav-arrow-halo"></div>
      <svg class="nav-arrow-svg" viewBox="0 0 44 44" width="44" height="44">
        <defs>
          <linearGradient id="nav-arrow-gradient-left" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#ffffff" />
            <stop offset="40%" stop-color="#2de3ff" />
            <stop offset="100%" stop-color="#0088b3" />
          </linearGradient>
          <linearGradient id="nav-arrow-gradient-right" x1="0%" y1="0%" x2="100%" y2="100%">
            <stop offset="0%" stop-color="#e0f8ff" />
            <stop offset="40%" stop-color="#12b5ce" />
            <stop offset="100%" stop-color="#005d7a" />
          </linearGradient>
          <filter id="nav-arrow-glow" x="-30%" y="-30%" width="160%" height="160%">
            <feDropShadow dx="0" dy="2" stdDeviation="4" flood-color="#1fd8f5" flood-opacity="0.95" />
          </filter>
        </defs>
        <!-- Dark contrast outer shield for clear visibility against any road or satellite backdrop -->
        <path
          class="nav-arrow-shield"
          d="M22 3 L38 41 L22 31 L6 41 Z"
          fill="#030c1d"
          stroke="#1fd8f5"
          stroke-width="2.5"
          stroke-linejoin="round"
          stroke-linecap="round"
          filter="url(#nav-arrow-glow)"
        />
        <!-- Left wing (highlighted for 3D bevel lighting) -->
        <path
          d="M22 6 L22 29.5 L10 37.5 Z"
          fill="url(#nav-arrow-gradient-left)"
        />
        <!-- Right wing (shaded for 3D bevel lighting) -->
        <path
          d="M22 6 L34 37.5 L22 29.5 Z"
          fill="url(#nav-arrow-gradient-right)"
        />
        <!-- Center illuminated guideline / spine -->
        <line x1="22" y1="8" x2="22" y2="29" stroke="#ffffff" stroke-width="2" stroke-linecap="round" />
        <!-- Tip cockpit dot -->
        <circle cx="22" cy="7" r="2.2" fill="#ffffff" />
      </svg>
    `;
    this.arrowElement = el;
    this.arrowMarker = new Marker({
      element: el,
      anchor: 'center',
      rotationAlignment: 'map',
      pitchAlignment: 'map',
    });
  }

  attach(map: MapLibreMap): void {
    this.map = map;
    if (this.arrowMarker && this.position && this.routePoints.length >= 2) {
      this.arrowMarker.setLngLat(this.position);
      this.arrowMarker.setRotation(this.headingDegrees);
      this.arrowMarker.addTo(map);
    }
    this.emitState(true);
  }

  detach(): void {
    this.stopAnimationLoop();
    this.arrowMarker?.remove();
    this.arrowMarker = undefined;
    this.arrowElement = undefined;
    this.map = undefined;
  }

  setRoute(route: RouteResponse | null): void {
    this.stopAnimationLoop();
    this.routePoints = [];
    this.routeLengthMeters = 0;
    this.traveledMeters = 0;
    this.velocityMetersPerSecond = 0;
    this.phase = 'idle';
    this.position = undefined;
    if (route && route.geometry.coordinates.length >= 2) {
      for (const coordinate of route.geometry.coordinates) {
        const next: Position = [coordinate[0], coordinate[1]];
        const previous = this.routePoints[this.routePoints.length - 1];
        const segmentLength = previous ? distanceMeters(previous.position, next) : 0;
        if (previous && segmentLength < 0.01) continue;
        this.routeLengthMeters += segmentLength;
        this.routePoints.push({ position: next, distanceFromStart: this.routeLengthMeters });
      }
      this.position = this.routePoints[0]?.position;
      this.headingDegrees = this.headingAt(0);
      if (this.arrowMarker && this.position && this.map) {
        this.arrowMarker.setLngLat(this.position);
        this.arrowMarker.setRotation(this.headingDegrees);
        if (!this.arrowMarker.getElement().parentElement) {
          this.arrowMarker.addTo(this.map);
        }
      }
    } else {
      this.arrowMarker?.remove();
    }
    this.emitState(true);
    this.map?.triggerRepaint();
  }

  play(): void {
    if (this.phase === 'complete') {
      this.reset();
    }
    if (this.phase === 'playing' || this.routeLengthMeters <= 0 || !this.position) return;
    this.phase = 'playing';
    this.previousFrameTime = performance.now();
    if (this.followCamera) {
      this.focusArrow(true);
    }
    this.ensureAnimationLoop();
    this.emitState(true);
  }

  pause(): void {
    if (this.phase !== 'playing') return;
    this.phase = 'braking';
    this.ensureAnimationLoop();
    this.emitState(true);
  }

  reset(): void {
    this.stopAnimationLoop();
    this.traveledMeters = 0;
    this.velocityMetersPerSecond = 0;
    this.phase = 'idle';
    this.position = this.routePoints[0]?.position;
    this.headingDegrees = this.headingAt(0);
    if (this.arrowMarker && this.position) {
      this.arrowMarker.setLngLat(this.position);
      this.arrowMarker.setRotation(this.headingDegrees);
    }
    if (this.followCamera) this.focusArrow(false);
    this.map?.triggerRepaint();
    this.emitState(true);
  }

  setPlaybackRate(rate: number): void {
    if (![1, 2, 4].includes(rate)) return;
    this.playbackRate = rate;
    this.emitState(true);
  }

  setFollowCamera(follow: boolean): void {
    this.followCamera = follow;
    if (follow) this.focusArrow(true);
    this.emitState(true);
  }

  realignCamera(): void {
    this.focusArrow(true);
  }

  setArrowColor(color: string): void {
    this.arrowTint = color;
    if (this.arrowElement) {
      this.arrowElement.style.setProperty('--arrow-tint', color);
      const shield = this.arrowElement.querySelector<SVGPathElement>('.nav-arrow-shield');
      if (shield) shield.setAttribute('stroke', color);
    }
    this.map?.triggerRepaint();
  }

  setStateChangeHandler(handler: ((state: RoutePreviewState) => void) | undefined): void {
    this.stateChangeHandler = handler;
    this.emitState(true);
  }

  private ensureAnimationLoop(): void {
    if (!this.frameId) this.frameId = requestAnimationFrame(this.animate);
  }

  private stopAnimationLoop(): void {
    if (this.frameId) cancelAnimationFrame(this.frameId);
    this.frameId = 0;
  }

  private animate = (now: number): void => {
    this.frameId = 0;
    if (!this.map || !this.position || this.routeLengthMeters <= 0) return;
    const deltaSeconds = Math.min(0.05, Math.max(0, (now - this.previousFrameTime) / 1000));
    this.previousFrameTime = now;

    const remaining = Math.max(0, this.routeLengthMeters - this.traveledMeters);
    const maxSpeed = BASE_PLAYBACK_METERS_PER_SECOND * this.playbackRate;
    const brakingSpeed = Math.sqrt(2 * ACCELERATION_METERS_PER_SECOND_SQUARED * remaining);
    const effectiveTarget = this.phase === 'playing' ? Math.min(maxSpeed, brakingSpeed) : 0;
    const speedDelta = ACCELERATION_METERS_PER_SECOND_SQUARED * deltaSeconds;
    if (this.velocityMetersPerSecond < effectiveTarget) {
      this.velocityMetersPerSecond = Math.min(effectiveTarget, this.velocityMetersPerSecond + speedDelta);
    } else if (this.velocityMetersPerSecond > effectiveTarget) {
      this.velocityMetersPerSecond = Math.max(effectiveTarget, this.velocityMetersPerSecond - speedDelta);
    }

    this.traveledMeters = Math.min(this.routeLengthMeters, this.traveledMeters + this.velocityMetersPerSecond * deltaSeconds);
    const sample = this.sampleAt(this.traveledMeters);
    this.position = sample.position;
    this.headingDegrees = this.headingAt(this.traveledMeters);

    if (this.arrowMarker) {
      this.arrowMarker.setLngLat(this.position);
      this.arrowMarker.setRotation(this.headingDegrees);
    }

    if (this.followCamera && now - this.lastFollowUpdate >= 40) {
      this.focusArrow(false);
      this.lastFollowUpdate = now;
    }

    if (this.phase === 'braking' && this.velocityMetersPerSecond <= 0.05) {
      this.velocityMetersPerSecond = 0;
      this.phase = 'paused';
    } else if (this.phase === 'playing' && this.traveledMeters >= this.routeLengthMeters - 0.02 && this.velocityMetersPerSecond <= 0.5) {
      this.traveledMeters = this.routeLengthMeters;
      this.position = this.routePoints[this.routePoints.length - 1].position;
      this.velocityMetersPerSecond = 0;
      this.phase = 'complete';
    }

    this.map.triggerRepaint();
    this.emitState(now - this.lastStateUpdate >= 100);
    this.lastStateUpdate = now;
    if (this.phase === 'playing' || this.phase === 'braking') this.ensureAnimationLoop();
  };

  private sampleAt(distanceFromStart: number): RoutePoint {
    if (distanceFromStart <= 0) return this.routePoints[0];
    const last = this.routePoints[this.routePoints.length - 1];
    if (distanceFromStart >= this.routeLengthMeters) return last;
    let index = 1;
    while (index < this.routePoints.length && this.routePoints[index].distanceFromStart < distanceFromStart) index += 1;
    const before = this.routePoints[index - 1];
    const after = this.routePoints[index];
    const segmentLength = after.distanceFromStart - before.distanceFromStart;
    const fraction = segmentLength > 0 ? (distanceFromStart - before.distanceFromStart) / segmentLength : 0;
    return {
      distanceFromStart,
      position: [
        before.position[0] + (after.position[0] - before.position[0]) * fraction,
        before.position[1] + (after.position[1] - before.position[1]) * fraction,
      ],
    };
  }

  private headingAt(distanceFromStart: number): number {
    if (this.routePoints.length < 2) return 0;
    const before = this.sampleAt(Math.max(0, distanceFromStart - 2.5)).position;
    const after = this.sampleAt(Math.min(this.routeLengthMeters, distanceFromStart + 2.5)).position;
    return initialBearingDegrees(before, after);
  }

  private focusArrow(animate: boolean): void {
    if (!this.map || !this.position) return;
    const map = this.map;
    const viewportHeight = map.getContainer().clientHeight;
    const camera = {
      center: this.position,
      bearing: this.headingDegrees,
      pitch: Math.max(60, Math.min(72, map.getPitch())),
      zoom: animate ? 18.2 : Math.max(17.5, Math.min(19.0, map.getZoom())),
      offset: [0, -viewportHeight * 0.12] as [number, number],
      duration: animate ? 650 : 0,
    };
    if (animate) map.easeTo(camera);
    else map.jumpTo(camera);
  }

  private isReducedMotion(): boolean {
    return window.matchMedia?.(REDUCED_MOTION_QUERY).matches ?? false;
  }

  private emitState(force: boolean): void {
    if (!force && !this.stateChangeHandler) return;
    this.stateChangeHandler?.({
      hasRoute: this.routePoints.length >= 2,
      phase: this.phase,
      progress: this.routeLengthMeters > 0 ? this.traveledMeters / this.routeLengthMeters : 0,
      remainingMeters: Math.max(0, this.routeLengthMeters - this.traveledMeters),
      followCamera: this.followCamera,
      playbackRate: this.playbackRate,
      reducedMotion: this.isReducedMotion(),
    });
  }
}

function distanceMeters(a: Position, b: Position): number {
  const radians = Math.PI / 180;
  const lat1 = a[1] * radians;
  const lat2 = b[1] * radians;
  const deltaLat = (b[1] - a[1]) * radians;
  const deltaLon = (b[0] - a[0]) * radians;
  const value = Math.sin(deltaLat / 2) ** 2
    + Math.cos(lat1) * Math.cos(lat2) * Math.sin(deltaLon / 2) ** 2;
  return 2 * EARTH_RADIUS_METERS * Math.atan2(Math.sqrt(value), Math.sqrt(1 - value));
}

function initialBearingDegrees(a: Position, b: Position): number {
  const radians = Math.PI / 180;
  const lat1 = a[1] * radians;
  const lat2 = b[1] * radians;
  const deltaLon = (b[0] - a[0]) * radians;
  const y = Math.sin(deltaLon) * Math.cos(lat2);
  const x = Math.cos(lat1) * Math.sin(lat2) - Math.sin(lat1) * Math.cos(lat2) * Math.cos(deltaLon);
  return (Math.atan2(y, x) * 180 / Math.PI + 360) % 360;
}
