import { useEffect, useMemo, useState } from 'react'
import { Destination, discoverDestinations, getFavoriteDestinations, setDestinationFavorite, addDestinationToTrip, Trip } from './api'
import { MapContainer, Marker, Popup, TileLayer, useMap } from 'react-leaflet'
import L from 'leaflet'
import './destination-discovery.css'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png'
import markerShadow from 'leaflet/dist/images/marker-shadow.png'

const destinationIcon = new L.Icon({ iconUrl: markerIcon, iconRetinaUrl: markerIcon2x, shadowUrl: markerShadow, iconSize: [25, 41], iconAnchor: [12, 41], popupAnchor: [1, -34], shadowSize: [41, 41] })

export function DestinationDiscovery({ token, trips, onSelectTrip }: { token: string; trips: Trip[]; onSelectTrip: (trip: Trip) => void }) {
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState('')
  const [favoritesOnly, setFavoritesOnly] = useState(false)
  const [items, setItems] = useState<Destination[]>([])
  const [selected, setSelected] = useState<Destination | null>(null)
  const [tripId, setTripId] = useState(trips[0]?.id ?? '')
  const [busyId, setBusyId] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')

  async function load() {
    setError('')
    try { setItems(favoritesOnly ? await getFavoriteDestinations(token) : await discoverDestinations(token, { q: query, category })) }
    catch (e) { setError(e instanceof Error ? e.message : 'Không tải được địa điểm') }
  }
  useEffect(() => { const timer = window.setTimeout(() => { void load() }, 180); return () => window.clearTimeout(timer) }, [query, category, favoritesOnly, token])

  const countries = useMemo(() => [...new Set(items.map(item => item.country))], [items])
  async function toggleFavorite(item: Destination) {
    setBusyId(item.id); setError('')
    try { await setDestinationFavorite(token, item.id, !item.favorite); await load() }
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

  return <section className="discovery-page">
    <header className="discovery-heading"><div><p className="eyebrow">DESTINATION DISCOVERY</p><h2>Khám phá địa điểm</h2><p>Tìm điểm đến, xem vị trí trên bản đồ và lưu nơi bạn muốn ghé thăm.</p></div><button className={`outline ${favoritesOnly ? 'selected' : ''}`} onClick={() => setFavoritesOnly(value => !value)}>{favoritesOnly ? '♥ Địa điểm yêu thích' : '♡ Yêu thích'}</button></header>
    <div className="discovery-toolbar"><label className="discovery-search">Tìm địa điểm<input value={query} onChange={event => setQuery(event.target.value)} placeholder="Tên địa điểm, thành phố hoặc quốc gia"/></label><label>Danh mục<select value={category} onChange={event => setCategory(event.target.value)}><option value="">Tất cả danh mục</option><option value="CULTURE">Văn hóa</option><option value="NATURE">Thiên nhiên</option><option value="SIGHTSEEING">Tham quan</option><option value="FOOD">Ẩm thực</option><option value="SHOPPING">Mua sắm</option></select></label><label>Thêm vào chuyến<select value={tripId} onChange={event => setTripId(event.target.value)}><option value="">Chọn chuyến đi</option>{trips.map(trip => <option value={trip.id} key={trip.id}>{trip.name}</option>)}</select></label></div>
    {message && <p className="notice">{message}</p>}{error && <p className="error">{error}</p>}
    <div className="discovery-layout"><div className="destination-results"><div className="discovery-result-count">{items.length} địa điểm{countries.length > 1 ? ` · ${countries.length} quốc gia` : ''}</div>{items.map(item => <article className={`destination-card ${selected?.id === item.id ? 'active' : ''}`} key={item.id} onClick={() => setSelected(item)}><div className="destination-card-mark">⌖</div><div className="destination-card-copy"><div className="destination-card-title"><h3>{item.name}</h3><button className="favorite-button" disabled={busyId === item.id} aria-label={item.favorite ? 'Bỏ yêu thích' : 'Thêm yêu thích'} onClick={event => { event.stopPropagation(); void toggleFavorite(item) }}>{item.favorite ? '♥' : '♡'}</button></div><p>{item.city} · {item.country}</p><span className="destination-category">{item.category}</span><p className="destination-description">{item.description}</p><div className="destination-tags">{item.tags.map(tag => <span key={tag}>{tag}</span>)}</div><button className="primary destination-add" disabled={busyId === item.id || !tripId} onClick={event => { event.stopPropagation(); void addToTrip(item) }}>＋ Thêm vào chuyến đi</button></div></article>)}{items.length === 0 && !error && <div className="destination-empty"><strong>Chưa tìm thấy địa điểm</strong><p>Thử từ khóa khác hoặc bỏ bộ lọc yêu thích.</p></div>}</div>
      <aside className="destination-map-panel"><p className="eyebrow">BẢN ĐỒ ĐIỂM ĐẾN</p>{selected && <div className="destination-map-caption"><strong>{selected.name}</strong><span>{selected.address}</span></div>}<MapContainer center={[16.5, 106.5]} zoom={5} scrollWheelZoom className="destination-map"><DestinationMapViewport destinations={items}/><TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"/><DestinationMarkers destinations={items} onSelect={setSelected}/></MapContainer><small className="destination-map-note">Dữ liệu danh mục mẫu; tọa độ và nguồn được lưu riêng theo từng địa điểm.</small></aside></div>
  </section>
}

function DestinationMarkers({ destinations, onSelect }: { destinations: Destination[]; onSelect: (item: Destination) => void }) {
  return <>{destinations.map(item => <Marker key={item.id} position={[item.latitude, item.longitude]} icon={destinationIcon} eventHandlers={{ click: () => onSelect(item) }}><Popup><strong>{item.name}</strong><br/>{item.city}, {item.country}</Popup></Marker>)}</>
}
function DestinationMapViewport({ destinations }: { destinations: Destination[] }) {
  const map = useMap()
  useEffect(() => { if (destinations.length === 1) map.setView([destinations[0].latitude, destinations[0].longitude], 12); else if (destinations.length > 1) map.fitBounds(destinations.map(item => [item.latitude, item.longitude] as [number, number]), { padding: [24, 24], maxZoom: 6 }); else map.setView([16.5, 106.5], 5) }, [destinations, map])
  return null
}
