import type { LatLngBoundsExpression } from 'leaflet'

export const VIETNAM_MAP_BOUNDS: LatLngBoundsExpression = [[8.18, 102.14], [23.39, 109.47]]

export function isWithinVietnamMapBounds(latitude: number, longitude: number) {
  return latitude >= 8.18 && latitude <= 23.39 && longitude >= 102.14 && longitude <= 109.47
}
