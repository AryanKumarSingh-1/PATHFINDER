import type { GeocodingProvider, GeocodingResult } from './types';

export class LocalOsmGeocoder implements GeocodingProvider {
  private places: GeocodingResult[] = [];
  private loadPromise: Promise<void> | null = null;

  async load(): Promise<void> {
    if (this.places.length > 0) return;
    if (this.loadPromise) return this.loadPromise;

    this.loadPromise = (async () => {
      try {
        const response = await fetch('/map-data/places-index.json');
        if (!response.ok) throw new Error(`HTTP ${response.status}`);
        const data = await response.json() as GeocodingResult[];
        this.places = data;
      } catch (err) {
        console.warn('Could not load places-index.json, fallback to empty local registry:', err);
        this.places = [];
      }
    })();
    return this.loadPromise;
  }

  async search(query: string): Promise<GeocodingResult[]> {
    await this.load();
    const q = query.trim().toLowerCase();
    if (!q) return [];

    const scored: { item: GeocodingResult; score: number }[] = [];

    for (const place of this.places) {
      const name = place.name.toLowerCase();
      const cat = place.category.toLowerCase();
      const loc = place.locality.toLowerCase();

      let score = 0;
      if (name === q) {
        score += 200;
      } else if (name.startsWith(q)) {
        score += 150;
      } else if (name.includes(q)) {
        score += 100;
      }

      if (cat === q) {
        score += 80;
      } else if (cat.includes(q)) {
        score += 40;
      }

      if (loc.includes(q)) {
        score += 20;
      }

      if (place.id.toLowerCase().includes(q) || (place.snappedNodeId && place.snappedNodeId.toLowerCase().includes(q))) {
        score += 90;
      }

      // Routable bonus is only applied as a tie-breaker when there is already a text/id match
      if (score > 0 && place.routable) {
        score += 25;
      }

      if (score > 0) {
        scored.push({ item: place, score });
      }
    }

    scored.sort((a, b) => b.score - a.score);
    return scored.slice(0, 8).map((s) => s.item);
  }

  findNearestPlace(lat: number, lon: number, maxMeters = 150): GeocodingResult | null {
    let bestPlace: GeocodingResult | null = null;
    let minDistance = maxMeters;

    for (const place of this.places) {
      const d = haversineMeters(lat, lon, place.lat, place.lon);
      if (d < minDistance) {
        minDistance = d;
        bestPlace = place;
      }
    }

    return bestPlace;
  }

  getAllPlaces(): GeocodingResult[] {
    return this.places;
  }
}

function haversineMeters(lat1: number, lon1: number, lat2: number, lon2: number): number {
  const R = 6371000;
  const dLat = (lat2 - lat1) * Math.PI / 180;
  const dLon = (lon2 - lon1) * Math.PI / 180;
  const a = Math.sin(dLat / 2) ** 2
    + Math.cos(lat1 * Math.PI / 180) * Math.cos(lat2 * Math.PI / 180) * Math.sin(dLon / 2) ** 2;
  return 2 * R * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
}
