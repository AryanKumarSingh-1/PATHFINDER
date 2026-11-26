import type { GeocodingProvider, GeocodingResult } from './types';

type NominatimItem = {
  place_id: number;
  display_name: string;
  name?: string;
  category?: string;
  type?: string;
  lat: string;
  lon: string;
  address?: Record<string, string>;
};

export class NominatimGeocoder implements GeocodingProvider {
  private cache = new Map<string, GeocodingResult[]>();
  private lastRequestTime = 0;
  private readonly minRequestIntervalMs = 1000; // Nominatim policy: 1 req/sec max

  async search(query: string, signal?: AbortSignal): Promise<GeocodingResult[]> {
    const q = query.trim().toLowerCase();
    if (q.length < 3) return [];

    if (this.cache.has(q)) {
      return this.cache.get(q)!;
    }

    // Rate-limit check
    const now = performance.now();
    const elapsed = now - this.lastRequestTime;
    if (elapsed < this.minRequestIntervalMs) {
      await new Promise((resolve) => setTimeout(resolve, this.minRequestIntervalMs - elapsed));
    }
    this.lastRequestTime = performance.now();

    const params = new URLSearchParams({
      q: query.trim(),
      format: 'jsonv2',
      addressdetails: '1',
      limit: '5',
      // Bias to SRM University-AP / Amaravati bounding box
      viewbox: '80.44316,16.52497,80.56884,16.40203',
      bounded: '0',
    });

    try {
      const response = await fetch(`https://nominatim.openstreetmap.org/search?${params.toString()}`, {
        headers: {
          'Accept': 'application/json',
          'User-Agent': 'PathfinderX-Digital-Twin/1.0',
        },
        signal,
      });

      if (!response.ok) {
        throw new Error(`Nominatim returned ${response.status}`);
      }

      const raw = await response.json() as NominatimItem[];
      const results: GeocodingResult[] = raw.map((item) => {
        const address = item.address ?? {};
        const title = item.name || address.amenity || address.shop || address.road || item.display_name.split(',')[0].trim();
        const locality = [address.suburb, address.village, address.town, address.city, address.state]
          .filter(Boolean)
          .join(', ') || item.display_name.split(',').slice(1, 3).join(',').trim();

        return {
          id: `nom-${item.place_id}`,
          name: title,
          category: item.type || item.category || 'landmark',
          locality: locality || 'OpenStreetMap Regional',
          lat: parseFloat(item.lat),
          lon: parseFloat(item.lon),
          source: 'OpenStreetMap Nominatim',
          routable: false, // Snapping step will verify if routable
        };
      });

      this.cache.set(q, results);
      return results;
    } catch (err) {
      if (err instanceof Error && err.name === 'AbortError') return [];
      console.warn('Nominatim geocoder error:', err);
      return [];
    }
  }
}
