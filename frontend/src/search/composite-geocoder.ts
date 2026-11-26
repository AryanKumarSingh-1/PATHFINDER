import { LocalOsmGeocoder } from './local-geocoder';
import { NominatimGeocoder } from './nominatim-geocoder';
import type { GeocodingProvider, GeocodingResult } from './types';

export class CompositeGeocoder implements GeocodingProvider {
  readonly local = new LocalOsmGeocoder();
  private readonly remote = new NominatimGeocoder();

  constructor() {
    void this.local.load();
  }

  async search(query: string, signal?: AbortSignal): Promise<GeocodingResult[]> {
    const q = query.trim();
    if (!q) return [];

    const localResults = await this.local.search(q);
    // If we have enough exact or strong local matches or query is short, return local immediately
    if (localResults.length >= 4 || q.length < 3) {
      return localResults;
    }

    try {
      const remoteResults = await this.remote.search(q, signal);
      return this.mergeResults(localResults, remoteResults);
    } catch {
      return localResults;
    }
  }

  private mergeResults(local: GeocodingResult[], remote: GeocodingResult[]): GeocodingResult[] {
    const combined: GeocodingResult[] = [...local];
    const seenNames = new Set(local.map((l) => l.name.toLowerCase()));

    for (const r of remote) {
      const key = r.name.toLowerCase();
      if (!seenNames.has(key)) {
        seenNames.add(key);
        combined.push(r);
      }
      if (combined.length >= 10) break;
    }

    return combined;
  }
}
