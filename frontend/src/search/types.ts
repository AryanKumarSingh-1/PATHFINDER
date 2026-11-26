export type GeocodingResult = {
  id: string;
  name: string;
  category: string;
  locality: string;
  lat: number;
  lon: number;
  source: string;
  routable?: boolean;
  snapDistanceMeters?: number | null;
  snappedNodeId?: string | null;
};

export interface GeocodingProvider {
  search(query: string, signal?: AbortSignal): Promise<GeocodingResult[]>;
}
