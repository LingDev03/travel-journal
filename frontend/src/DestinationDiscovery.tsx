import { useEffect, useState } from 'react'
import { Destination, DestinationFacet, addDestinationToTrip, getFavoriteDestinations, searchDestinations, setDestinationFavorite, suggestDestinations, Trip } from './api'
import { MapContainer, Marker, Popup, TileLayer, useMap, useMapEvents } from 'react-leaflet'
import L from 'leaflet'
import { VIETNAM_MAP_BOUNDS } from './vietnam'
import './destination-discovery.css'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png'
import markerShadow from 'leaflet/dist/images/marker-shadow.png'

const destinationIcon = new L.Icon({ iconUrl: markerIcon, iconRetinaUrl: markerIcon2x, shadowUrl: markerShadow, iconSize: [25, 41], iconAnchor: [12, 41], popupAnchor: [1, -34], shadowSize: [41, 41] })
type MapBounds = { north: number; south: number; east: number; west: number }

export function DestinationDiscovery({ token, trips, onSelectTrip }: { token: string; trips: Trip[]; onSelectTrip: (trip: Trip) => void }) {
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState('')
  const [favoritesOnly, setFavoritesOnly] = useState(false)
  const [city, setCity] = useState('')
  const country = 'Việt Nam'
  const [tag, setTag] = useState('')
  const [radiusKm, setRadiusKm] = useState(0)
  const [mapAreaOnly, setMapAreaOnly] = useState(false)
  const [bounds, setBounds] = useState<MapBounds | null>(null)
  const [page, setPage] = useState(0)
  const [items, setItems] = useState<Destination[]>([])
  const [total, setTotal] = useState(0)
  const [categoryFacets, setCategoryFacets] = useState<DestinationFacet[]>([])
  const [cityFacets, setCityFacets] = useState<DestinationFacet[]>([])
  const [countryFacets, setCountryFacets] = useState<DestinationFacet[]>([])
  const [tagFacets, setTagFacets] = useState<DestinationFacet[]>([])
  const [suggestions, setSuggestions] = useState<Destination[]>([])
  const [selected, setSelected] = useState<Destination | null>(null)
  const [tripId, setTripId] = useState(trips[0]?.id ?? '')
  const [busyId, setBusyId] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => {
    let active = true
    const timer = window.setTimeout(async () => {
      setBusy(true); setError('')
      try {
        if (radiusKm > 0 && (!selected || selected.latitude == null || selected.longitude == null)) { setError('Chọn một địa điểm có tọa độ xác thực trước khi lọc theo bán kính.'); return }
        const base = { q: query, category: category || undefined, city: city || undefined, country: country || undefined, tag: tag || undefined, page, size: 12,
          ...(radiusKm > 0 && selected ? { latitude: selected.latitude!, longitude: selected.longitude!, radiusKm } : {}),
          ...(mapAreaOnly && bounds ? bounds : {}) }
        if (favoritesOnly) {
          const favorites = await getFavoriteDestinations(token)
          const filtered = favorites.filter(item => (!query || `${item.name} ${item.city} ${item.country} ${item.tags.join(' ')}`.toLowerCase().includes(query.toLowerCase())) && (!category || item.category === category) && (!city || item.city === city) && (!country || item.country === country) && (!tag || item.tags.includes(tag)))
          if (active) { setItems(filtered.slice(page * 12, page * 12 + 12)); setTotal(filtered.length); setCategoryFacets(makeFacets(favorites.map(item => item.category))); setCityFacets(makeFacets(favorites.map(item => item.city))); setCountryFacets(makeFacets(favorites.map(item => item.country))); setTagFacets(makeFacets(favorites.flatMap(item => item.tags))) }
        } else {
          const result = await searchDestinations(token, base)
          if (active) { setItems(result.results); setTotal(result.total); setCategoryFacets(result.categories); setCityFacets(current => city ? current : result.cities); setCountryFacets(result.countries); setTagFacets(result.tags) }
        }
      } catch (e) { if (active) setError(e instanceof Error ? e.message : 'Không tải được kết quả tìm kiếm') }
      finally { if (active) setBusy(false) }
    }, query ? 220 : 0)
    return () => { active = false; window.clearTimeout(timer) }
  }, [token, query, category, city, country, tag, radiusKm, mapAreaOnly, mapAreaOnly ? bounds?.north : undefined, mapAreaOnly ? bounds?.south : undefined, mapAreaOnly ? bounds?.east : undefined, mapAreaOnly ? bounds?.west : undefined, page, favoritesOnly, radiusKm > 0 ? selected?.id : undefined])

  useEffect(() => {
    let active = true
    if (query.trim().length < 2) { setSuggestions([]); return () => { active = false } }
    const timer = window.setTimeout(() => { suggestDestinations(token, query.trim()).then(result => { if (active) setSuggestions(result.slice(0, 6)) }).catch(() => { if (active) setSuggestions([]) }) }, 180)
    return () => { active = false; window.clearTimeout(timer) }
  }, [query, token])

  async function toggleFavorite(item: Destination) {
    setBusyId(item.id); setError('')
    try { await setDestinationFavorite(token, item.id, !item.favorite); setItems(current => current.map(row => row.id === item.id ? { ...row, favorite: !row.favorite } : row)) }
    catch (e) { setError(e instanceof Error ? e.message : 'Không lưu được địa điểm yêu thích') }
    finally { setBusyId('') }
  }
  async function addToTrip(item: Destination) {
    if (!tripId) { setError('Tạo chuyến đi trước khi lưu địa điểm.'); return }
    const trip = trips.find(candidate => candidate.id === tripId)
    if (!trip) return
    setBusyId(item.id); setError(''); setMessage('')
    try { await addDestinationToTrip(token, tripId, item.id); setMessage(`Đã thêm ${item.name} vào ${trip.name}.`); onSelectTrip(trip) }
    catch (e) { setError(e instanceof Error ? e.message : 'Không thêm được địa điểm') }
    finally { setBusyId('') }
  }
  function chooseSuggestion(item: Destination) { setQuery(item.name); setSelected(item); setSuggestions([]); setPage(0) }
  function updateFilter(setter: (value: string) => void, value: string) { setter(value); setPage(0) }
  function updateBounds(value: MapBounds) { setBounds(current => current && Object.keys(value).every(key => Math.abs(current[key as keyof MapBounds] - value[key as keyof MapBounds]) < 0.0002) ? current : value) }

  return <section className="discovery-page">
    <header className="discovery-heading"><div><p className="eyebrow">DESTINATION DISCOVERY · ELASTICSEARCH</p><h2>Khám phá địa điểm</h2><p>Tìm bằng tên gần đúng, lọc theo khu vực và xem các điểm đến trên bản đồ.</p></div><button className={`outline ${favoritesOnly ? 'selected' : ''}`} onClick={() => { setFavoritesOnly(value => !value); setPage(0) }}>{favoritesOnly ? '♥ Địa điểm yêu thích' : '♡ Yêu thích'}</button></header>
    <div className="discovery-toolbar"><label className="discovery-search">Tìm địa điểm<input value={query} onChange={event => { setQuery(event.target.value); setPage(0) }} placeholder="Tên địa điểm, thành phố hoặc quốc gia"/><span className="discovery-suggestions">{suggestions.map(item => <button type="button" key={item.id} onClick={() => chooseSuggestion(item)}><strong>{item.name}</strong><small>{item.city} · {item.country}</small></button>)}</span></label>
      <label>Danh mục<select value={category} onChange={event => updateFilter(setCategory, event.target.value)}><option value="">Mọi danh mục</option>{categoryFacets.map(facet => <option value={facet.value} key={facet.value}>{facet.value} · {facet.count}</option>)}{categoryFacets.length === 0 && <><option value="CULTURE">Văn hóa</option><option value="NATURE">Thiên nhiên</option><option value="SIGHTSEEING">Tham quan</option><option value="FOOD">Ẩm thực</option><option value="SHOPPING">Mua sắm</option></>}</select></label>
      <label>Thành phố<select value={city} onChange={event => updateFilter(setCity, event.target.value)}><option value="">Mọi thành phố</option>{cityFacets.map(facet => <option key={facet.value} value={facet.value}>{facet.value} · {facet.count}</option>)}</select></label>
      <label>Chủ đề<select value={tag} onChange={event => updateFilter(setTag, event.target.value)}><option value="">Mọi chủ đề</option>{tagFacets.map(facet => <option key={facet.value} value={facet.value}>{facet.value} · {facet.count}</option>)}</select></label>
      <label>Thêm vào chuyến<select value={tripId} onChange={event => setTripId(event.target.value)}><option value="">Chọn chuyến đi</option>{trips.map(trip => <option value={trip.id} key={trip.id}>{trip.name}</option>)}</select></label>
    </div>
    {message && <p className="notice">{message}</p>}{error && <p className="error">{error}</p>}
    <div className="discovery-layout"><div className="destination-results"><div className="discovery-result-count">{busy ? 'Đang tìm…' : `${total} địa điểm`}{!favoritesOnly && cityFacets.length > 0 ? ` · ${countryFacets.length} quốc gia` : ''}</div>{items.map(item => <article className={`destination-card ${selected?.id === item.id ? 'active' : ''}`} key={item.id} onClick={() => setSelected(item)}><div className="destination-card-mark">⌖</div><div className="destination-card-copy"><div className="destination-card-title"><h3>{item.name}</h3><button className="favorite-button" disabled={busyId === item.id} aria-label={item.favorite ? 'Bỏ yêu thích' : 'Thêm yêu thích'} onClick={event => { event.stopPropagation(); void toggleFavorite(item) }}>{item.favorite ? '♥' : '♡'}</button></div><p>{item.city} · {item.country}</p><span className="destination-category">{item.category}</span><p className="destination-description">{item.description}</p>{item.category === 'FOOD' && item.recommendedMenu && <p className="destination-menu"><strong>Món nên thử</strong><span>{item.recommendedMenu}</span></p>}<div className="destination-tags">{item.tags.map(value => <span key={value}>{value}</span>)}</div><div className="destination-card-actions"><a className="outline destination-map-link" href={googleMapsUrl(item)} target="_blank" rel="noopener noreferrer" aria-label={`Mở ${item.name} trên Google Maps`} onClick={event => event.stopPropagation()}>↗ Mở Google Maps</a><button className="primary destination-add" disabled={busyId === item.id || !tripId || item.latitude == null || item.longitude == null} title={item.latitude == null || item.longitude == null ? "Chưa có tọa độ xác thực để thêm vào bản đồ chuyến đi" : undefined} onClick={event => { event.stopPropagation(); void addToTrip(item) }}>{item.latitude == null || item.longitude == null ? "Chưa có tọa độ" : "＋ Thêm vào chuyến đi"}</button></div></div></article>)}{items.length === 0 && !busy && !error && <div className="destination-empty"><strong>Chưa tìm thấy địa điểm</strong><p>Thử từ khóa khác hoặc bỏ bớt bộ lọc.</p></div>}{total > 12 && <div className="search-pagination"><button className="outline" disabled={page === 0 || busy} onClick={() => setPage(value => Math.max(0, value - 1))}>Trước</button><span>Trang {page + 1} / {Math.ceil(total / 12)}</span><button className="outline" disabled={(page + 1) * 12 >= total || busy} onClick={() => setPage(value => value + 1)}>Tiếp</button></div>}</div>
      <aside className="destination-map-panel"><div className="destination-map-heading"><p className="eyebrow">BẢN ĐỒ VIỆT NAM</p><button className={`outline ${mapAreaOnly ? 'selected' : ''}`} onClick={() => { setMapAreaOnly(value => !value); setPage(0) }}>{mapAreaOnly ? 'Đang lọc vùng bản đồ' : 'Tìm trong khung bản đồ'}</button></div>{selected && <div className="destination-map-caption"><strong>{selected.name}</strong><span>{selected.address}</span><label>Trong bán kính<select value={radiusKm} onChange={event => setRadiusKm(Number(event.target.value))}><option value="0">Tắt lọc bán kính</option><option value="25">25 km</option><option value="100">100 km</option><option value="250">250 km</option><option value="500">500 km</option></select></label></div>}<MapContainer center={[16.5, 106.5]} zoom={5} minZoom={5} maxBounds={VIETNAM_MAP_BOUNDS} maxBoundsViscosity={1} scrollWheelZoom className="destination-map"><DestinationMapViewport destinations={items} fitResults={!mapAreaOnly} onBounds={updateBounds}/><TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"/><DestinationMarkers destinations={items} onSelect={setSelected}/></MapContainer><small className="destination-map-note">Chỉ hiển thị địa điểm thuộc Việt Nam.</small></aside></div>
  </section>
}

function googleMapsUrl(item: Destination): string {
  const query = item.latitude != null && item.longitude != null
    ? `${item.latitude},${item.longitude}`
    : [item.name, item.address, item.city, 'Việt Nam'].filter(Boolean).join(', ')
  return `https://www.google.com/maps/search/?${new URLSearchParams({ api: '1', query })}`
}

function makeFacets(values: string[]): DestinationFacet[] {
  const counts = new Map<string, number>()
  for (const value of values) counts.set(value, (counts.get(value) ?? 0) + 1)
  return [...counts].map(([value, count]) => ({ value, count })).sort((a, b) => a.value.localeCompare(b.value))
}

function DestinationMarkers({ destinations, onSelect }: { destinations: Destination[]; onSelect: (item: Destination) => void }) {
  return <>{destinations.filter(item => item.latitude != null && item.longitude != null).map(item => <Marker key={item.id} position={[item.latitude!, item.longitude!]} icon={destinationIcon} eventHandlers={{ click: () => onSelect(item) }}><Popup><strong>{item.name}</strong><br/>{item.city}, {item.country}</Popup></Marker>)}</>
}
function DestinationMapViewport({ destinations, fitResults, onBounds }: { destinations: Destination[]; fitResults: boolean; onBounds: (bounds: MapBounds) => void }) {
  const map = useMap()
  useMapEvents({ moveend: () => { const bounds = map.getBounds(); onBounds({ north: bounds.getNorth(), south: bounds.getSouth(), east: bounds.getEast(), west: bounds.getWest() }) } })
  useEffect(() => { if (!fitResults) return; const located = destinations.filter(item => item.latitude != null && item.longitude != null); if (located.length === 1) map.setView([located[0].latitude!, located[0].longitude!], 12); else if (located.length > 1) map.fitBounds(located.map(item => [item.latitude!, item.longitude!] as [number, number]), { padding: [24, 24], maxZoom: 6 }); else map.setView([16.5, 106.5], 5) }, [destinations, map, fitResults])
  return null
}
