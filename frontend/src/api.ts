export type CostMode = 'SHORTEST_DISTANCE' | 'ESTIMATED_FASTEST';
export type Algorithm = 'DIJKSTRA' | 'ASTAR';
export type Position = [number, number];
export type LineGeometry = { type: 'LineString'; coordinates: Position[] };

export type GeoFeature = {
  type: 'Feature';
  id?: string | number;
  properties: Record<string, unknown>;
  geometry: { type: string; coordinates: unknown };
};
export type FeatureCollection = {
  type: 'FeatureCollection';
  features: GeoFeature[];
  datasetId?: string;
  graphVersion?: number;
};
export type NearRoutePlacesResponse = FeatureCollection & {
  radiusMeters: number;
  matchedPlaceCount: number;
  datasetId: string;
  graphVersion: number;
};

export type HealthResponse = {
  status: string;
  application: string;
  datasetLoaded: boolean;
  datasetId: string | null;
  graphVersion: number;
  nodeCount: number;
  directedEdgeCount: number;
  warnings: string[];
};

export type GraphMetadata = {
  datasetId: string;
  datasetName: string;
  source: string;
  retrievedAt: string;
  attribution: string;
  graphVersion: number;
  nodeCount: number;
  directedEdgeCount: number;
  physicalRoadCount: number;
  bounds: { west: number; south: number; east: number; north: number };
  supportedCostModes: CostMode[];
  warnings: string[];
};

export type RouteResponse = {
  algorithm: Algorithm;
  costMode: CostMode;
  sourceNodeId: string;
  destinationNodeId: string;
  nodeIds: string[];
  edgeIds: string[];
  geometry: LineGeometry;
  distanceMeters: number;
  estimatedSeconds: number | null;
  cost: number;
  costUnit: 'METRES' | 'SECONDS';
  timeSource: 'TAGGED' | 'ASSUMED' | 'MIXED' | null;
  exploredNodeCount: number;
  settledNodeCount: number;
  relaxationCount: number;
  queuePushCount: number;
  executionTimeNanos: number;
  heuristicMode: 'HAVERSINE' | 'ZERO_FALLBACK' | null;
  datasetId: string;
  graphVersion: number;
};

export type SnapResponse = {
  nodeId: string;
  node: { id: string; lat: number; lon: number; name: string | null };
  snapDistanceMeters: number;
  graphVersion: number;
};

export type EdgeResponse = {
  id: string; from: string; to: string; distanceMeters: number; speedKph: number | null; speedSource: string | null;
  roadType: string; name: string | null; pairedEdgeId: string | null; physicalRoadId: string; closed: boolean; graphVersion: number;
};
export type ClosureState = { graphVersion: number; closedEdgeIds: string[] };
export type ClosureUpdate = ClosureState & { closedNow: string[] };
export type ResetClosureResponse = ClosureState & { reset: boolean };
export type ComparisonAlgorithm = { route: RouteResponse; medianExecutionTimeNanos: number; medianExploredNodeCount: number };
export type CompareResponse = {
  datasetId: string; graphVersion: number; costMode: CostMode; warmupRuns: number; measuredRuns: number;
  sameOptimalCost: boolean; dijkstra: ComparisonAlgorithm; astar: ComparisonAlgorithm;
};

export type ApiErrorBody = { error: { code: string; message: string; details?: Record<string, unknown> } };

export class ApiError extends Error {
  constructor(readonly status: number, readonly code: string, message: string, readonly details: Record<string, unknown> = {}) {
    super(message);
    this.name = 'ApiError';
  }
}

async function request<T>(path: string, init?: RequestInit): Promise<T> {
  const response = await fetch(path, {
    ...init,
    headers: { Accept: 'application/json', ...(init?.body ? { 'Content-Type': 'application/json' } : {}), ...init?.headers },
  });
  if (!response.ok) {
    let body: ApiErrorBody | null = null;
    try { body = await response.json() as ApiErrorBody; } catch { /* use the HTTP status text */ }
    throw new ApiError(response.status, body?.error?.code ?? 'HTTP_ERROR', body?.error?.message ?? response.statusText,
      body?.error?.details ?? {});
  }
  return await response.json() as T;
}

export const api = {
  health: () => request<HealthResponse>('/api/health'),
  graph: () => request<GraphMetadata>('/api/graph'),
  roads: () => request<FeatureCollection>('/api/map/roads'),
  buildings: () => request<FeatureCollection>('/api/map/buildings'),
  places: () => request<FeatureCollection>('/api/map/places'),
  nearRoutePlaces: (edgeIds: string[], radiusMeters: number) => request<NearRoutePlacesResponse>('/api/map/places/near-route', {
    method: 'POST', body: JSON.stringify({ edgeIds, radiusMeters }),
  }),
  snap: (lat: number, lon: number) => request<SnapResponse>('/api/snap', {
    method: 'POST', body: JSON.stringify({ lat, lon }),
  }),
  route: (sourceNodeId: string, destinationNodeId: string, algorithm: Algorithm, costMode: CostMode) =>
    request<RouteResponse>('/api/route', {
      method: 'POST', body: JSON.stringify({ sourceNodeId, destinationNodeId, algorithm, costMode }),
    }),
  edge: (edgeId: string) => request<EdgeResponse>(`/api/graph/edges/${encodeURIComponent(edgeId)}`),
  compare: (sourceNodeId: string, destinationNodeId: string, costMode: CostMode) => request<CompareResponse>('/api/compare', {
    method: 'POST', body: JSON.stringify({ sourceNodeId, destinationNodeId, costMode }),
  }),
  closures: () => request<ClosureState>('/api/simulation/closures'),
  closeEdge: (edgeId: string, closePairedDirection: boolean, expectedGraphVersion: number) => request<ClosureUpdate>('/api/simulation/closures', {
    method: 'POST', body: JSON.stringify({ edgeId, closePairedDirection, expectedGraphVersion }),
  }),
  resetClosures: () => request<ResetClosureResponse>('/api/simulation/reset', { method: 'POST', body: JSON.stringify({}) }),
};
