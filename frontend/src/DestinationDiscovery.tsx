import { useEffect, useState } from 'react'
import { Destination, DestinationFacet, DestinationReview, PublicDestinationReview, addDestinationToTrip, getFavoriteDestinations, getMyDestinationReview, listDestinationReviews, loadReviewPhoto, searchDestinations, setDestinationFavorite, submitDestinationReview, suggestDestinations, Trip } from './api'
import { CircleMarker, MapContainer, Marker, Popup, TileLayer, ZoomControl, useMap, useMapEvents } from 'react-leaflet'
import L from 'leaflet'
import { isWithinVietnamMapBounds, VIETNAM_MAP_BOUNDS } from './vietnam'
import { MarkdownView } from './MarkdownView'
import { DESTINATION_CATEGORIES, destinationCategoryLabel } from './destination-category'
import './destination-discovery.css'
import markerIcon from 'leaflet/dist/images/marker-icon.png'
import markerIcon2x from 'leaflet/dist/images/marker-icon-2x.png'
import markerShadow from 'leaflet/dist/images/marker-shadow.png'

const destinationIcon = new L.Icon({ iconUrl: markerIcon, iconRetinaUrl: markerIcon2x, shadowUrl: markerShadow, iconSize: [25, 41], iconAnchor: [12, 41], popupAnchor: [1, -34], shadowSize: [41, 41] })
const selectedDestinationIcon = new L.Icon({ iconUrl: markerIcon, iconRetinaUrl: markerIcon2x, shadowUrl: markerShadow, iconSize: [25, 41], iconAnchor: [12, 41], popupAnchor: [1, -34], shadowSize: [41, 41], className: 'destination-marker-selected' })
type MapBounds = { north: number; south: number; east: number; west: number }
type UserLocation = { latitude: number; longitude: number }

export function DestinationDiscovery({ token, trips, onSelectTrip, onRequireLogin }: { token?: string; trips: Trip[]; onSelectTrip: (trip: Trip) => void; onRequireLogin?: () => void }) {
  const [query, setQuery] = useState('')
  const [category, setCategory] = useState('')
  const [favoritesOnly, setFavoritesOnly] = useState(false)
  const [city, setCity] = useState('')
  const [cityFromNearMe, setCityFromNearMe] = useState(false)
  const [ward, setWard] = useState('')
  const country = 'Việt Nam'
  const [tag, setTag] = useState('')
  const [dish, setDish] = useState('')
  const [radiusKm, setRadiusKm] = useState(0)
  const [nearMe, setNearMe] = useState(false)
  const [nearRadiusKm, setNearRadiusKm] = useState(25)
  const [userLocation, setUserLocation] = useState<UserLocation | null>(null)
  const [locating, setLocating] = useState(false)
  const [mapAreaOnly, setMapAreaOnly] = useState(false)
  const [bounds, setBounds] = useState<MapBounds | null>(null)
  const [page, setPage] = useState(0)
  const [items, setItems] = useState<Destination[]>([])
  const [total, setTotal] = useState(0)
  const [categoryFacets, setCategoryFacets] = useState<DestinationFacet[]>([])
  const [cityFacets, setCityFacets] = useState<DestinationFacet[]>([])
  const [countryFacets, setCountryFacets] = useState<DestinationFacet[]>([])
  const [tagFacets, setTagFacets] = useState<DestinationFacet[]>([])
  const [wardFacets, setWardFacets] = useState<DestinationFacet[]>([])
  const [dishFacets, setDishFacets] = useState<DestinationFacet[]>([])
  const [suggestions, setSuggestions] = useState<Destination[]>([])
  const [selected, setSelected] = useState<Destination | null>(null)
  const [mapFocus, setMapFocus] = useState<Destination | null>(null)
  const [suggestOpen, setSuggestOpen] = useState(false)
  const [narrow, setNarrow] = useState(false)
  const [sheet, setSheet] = useState<'filters' | 'results' | 'detail' | null>(null)
  const [tripId, setTripId] = useState(trips[0]?.id ?? '')
  const [busyId, setBusyId] = useState('')
  const [message, setMessage] = useState('')
  const [error, setError] = useState('')
  const [busy, setBusy] = useState(false)

  useEffect(() => { if (!narrow) setSheet(null) }, [narrow])
  useEffect(() => {
    let active = true
    const timer = window.setTimeout(async () => {
      setBusy(true); setError('')
      try {
        if (!nearMe && radiusKm > 0 && (!selected || selected.latitude == null || selected.longitude == null)) { setError('Chọn một địa điểm có tọa độ xác thực trước khi lọc theo bán kính.'); return }
        const nearby = nearMe && userLocation ? { latitude: userLocation.latitude, longitude: userLocation.longitude, radiusKm: nearRadiusKm } : {}
        const aroundPlace = !nearMe && radiusKm > 0 && selected ? { latitude: selected.latitude!, longitude: selected.longitude!, radiusKm } : {}
        const base = { q: query, category: category || undefined, city: city || undefined, ward: ward || undefined, country: country || undefined, tag: tag || undefined, dish: category === 'FOOD' && dish ? dish : undefined, page, size: 12, ...nearby, ...aroundPlace, ...(mapAreaOnly && bounds ? bounds : {}) }
        if (favoritesOnly && token) {
          const favorites = await getFavoriteDestinations(token)
          const filtered = favorites.filter(item => (!query || `${item.name} ${item.city} ${item.ward ?? ''} ${item.country} ${item.tags.join(' ')}`.toLowerCase().includes(query.toLowerCase())) && (!category || item.category === category) && (!city || item.city === city) && (!ward || item.ward === ward) && (!country || item.country === country) && (!tag || item.tags.includes(tag)) && (category !== 'FOOD' || !dish || destinationDishes(item).includes(dish)))
          if (active) { setItems(filtered.slice(page * 12, page * 12 + 12)); setTotal(filtered.length); setCategoryFacets(makeFacets(favorites.map(item => item.category))); setCityFacets(makeFacets(favorites.map(item => item.city))); setWardFacets(makeFacets(favorites.filter(item => !city || item.city === city).map(item => item.ward).filter((value): value is string => !!value))); setCountryFacets(makeFacets(favorites.map(item => item.country))); setTagFacets(makeFacets(favorites.flatMap(item => item.tags))); setDishFacets(makeFacets(favorites.filter(item => item.category === 'FOOD').flatMap(destinationDishes))) }
        } else {
          const result = await searchDestinations(token, base)
          if (active) { setItems(result.results); setTotal(result.total); setCategoryFacets(current => category && current.length ? current : result.categories); setCityFacets(current => city ? current : result.cities); setWardFacets(current => ward && current.length ? current : result.wards ?? []); setCountryFacets(result.countries); setTagFacets(result.tags); setDishFacets(current => dish && current.length ? current : result.dishes ?? []) }
        }
      } catch (e) { if (active) setError(e instanceof Error ? e.message : 'Không tải được kết quả tìm kiếm') }
      finally { if (active) setBusy(false) }
    }, query ? 220 : 0)
    return () => { active = false; window.clearTimeout(timer) }
  }, [token, query, category, city, ward, country, tag, dish, radiusKm, nearMe, nearRadiusKm, userLocation?.latitude, userLocation?.longitude, mapAreaOnly, mapAreaOnly ? bounds?.north : undefined, mapAreaOnly ? bounds?.south : undefined, mapAreaOnly ? bounds?.east : undefined, mapAreaOnly ? bounds?.west : undefined, page, favoritesOnly, radiusKm > 0 ? selected?.id : undefined])

  useEffect(() => {
    let active = true
    if (!suggestOpen || query.trim().length < 2) { setSuggestions([]); return () => { active = false } }
    const timer = window.setTimeout(() => { suggestDestinations(token, query.trim()).then(result => { if (active) setSuggestions(result.slice(0, 6)) }).catch(() => { if (active) setSuggestions([]) }) }, 180)
    return () => { active = false; window.clearTimeout(timer) }
  }, [query, token, suggestOpen])

  function requireLogin() { onRequireLogin?.() }
  async function toggleFavorite(item: Destination) {
    if (!token) { requireLogin(); return }
    setBusyId(item.id); setError('')
    try { await setDestinationFavorite(token, item.id, !item.favorite); setItems(current => current.map(row => row.id === item.id ? { ...row, favorite: !row.favorite } : row)); setSelected(current => current?.id === item.id ? { ...current, favorite: !current.favorite } : current) }
    catch (e) { setError(e instanceof Error ? e.message : 'Không lưu được địa điểm yêu thích') }
    finally { setBusyId('') }
  }
  async function addToTrip(item: Destination) {
    if (!token) { requireLogin(); return }
    if (!tripId) { setError('Tạo chuyến đi trước khi lưu địa điểm.'); return }
    const trip = trips.find(candidate => candidate.id === tripId)
    if (!trip) return
    setBusyId(item.id); setError(''); setMessage('')
    try { await addDestinationToTrip(token, tripId, item.id); setMessage(`Đã thêm ${item.name} vào ${trip.name}.`); onSelectTrip(trip) }
    catch (e) { setError(e instanceof Error ? e.message : 'Không thêm được địa điểm') }
    finally { setBusyId('') }
  }
  function chooseSuggestion(item: Destination) { setQuery(item.name); setSelected(item); setMapFocus(item); setSuggestOpen(false); setSuggestions([]); setPage(0); if (narrow) setSheet('detail') }
  function chooseResult(item: Destination) { setSelected(item); setMapFocus(item); setSuggestOpen(false); setSuggestions([]); if (narrow) setSheet('detail') }
  function updateFilter(setter: (value: string) => void, value: string) { setter(value); setPage(0) }
  function updateBounds(value: MapBounds) { setBounds(current => current && Object.keys(value).every(key => Math.abs(current[key as keyof MapBounds] - value[key as keyof MapBounds]) < 0.0002) ? current : value) }
  function toggleNearMe() {
    if (nearMe) { setNearMe(false); if (cityFromNearMe) { setCity(''); setCityFromNearMe(false) } setPage(0); return }
    if (!navigator.geolocation) { setError('Trình duyệt không hỗ trợ định vị. Bạn vẫn có thể duyệt toàn bộ địa điểm hoặc lọc theo thành phố.'); return }
    setLocating(true); setError('')
    navigator.geolocation.getCurrentPosition(position => {
      const latitude = position.coords.latitude, longitude = position.coords.longitude
      setLocating(false)
      if (!isWithinVietnamMapBounds(latitude, longitude)) { setNearMe(false); setUserLocation(null); setError('Vị trí hiện tại nằm ngoài phạm vi Việt Nam. Bạn vẫn có thể duyệt toàn bộ địa điểm hoặc lọc theo thành phố.'); return }
      setUserLocation({ latitude, longitude }); setNearMe(true); setNearRadiusKm(current => current || 25); setPage(0)
      void searchDestinations(token, { latitude, longitude, radiusKm: 250, page: 0, size: 12 }).then(result => {
        const nearest = nearestCity(result.results, latitude, longitude)
        if (!nearest) return
        setCity(nearest); setCityFromNearMe(true); setWard(''); setCityFacets(result.cities)
      }).catch(() => undefined)
    }, () => {
      setLocating(false); setNearMe(false); setUserLocation(null); setError('Không lấy được vị trí. Bạn vẫn có thể duyệt toàn bộ địa điểm hoặc lọc theo thành phố.')
    })
  }

  return <section className={`discovery-page${narrow ? ' is-narrow' : ''}${sheet ? ` sheet-${sheet}` : ''}`}>
    <MapContainer center={[16.5, 106.5]} zoom={5} minZoom={5} maxBounds={VIETNAM_MAP_BOUNDS} maxBoundsViscosity={1} scrollWheelZoom zoomControl={false} className="destination-map"><MapResize/><ZoomControl position="bottomright"/><DestinationMapViewport destinations={items} fitResults={!mapAreaOnly && !nearMe && !mapFocus} onBounds={updateBounds}/><UserLocationFocus location={userLocation} active={nearMe}/><PlaceFocus place={mapFocus}/><TileLayer attribution='&copy; <a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a> contributors' url="https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png"/><DestinationMarkers destinations={items} selected={selected} onSelect={chooseResult}/>{userLocation && <CircleMarker center={[userLocation.latitude, userLocation.longitude]} radius={8} pathOptions={{ color: '#2f5d40', fillColor: '#7aa37a', fillOpacity: 0.95 }}><Popup>Vị trí của bạn</Popup></CircleMarker>}</MapContainer>
    <div className="discovery-overlay">
      {narrow && <div className="discovery-dock"><button type="button" className={sheet === 'filters' ? 'selected' : ''} onClick={() => setSheet(value => value === 'filters' ? null : 'filters')}>Bộ lọc</button><button type="button" className={sheet === 'results' ? 'selected' : ''} onClick={() => setSheet(value => value === 'results' ? null : 'results')}>{total} địa điểm</button>{selected && <button type="button" className={sheet === 'detail' ? 'selected' : ''} onClick={() => setSheet(value => value === 'detail' ? null : 'detail')}>{selected.name}</button>}</div>}
      <div className="discovery-panel">
        <header className="discovery-heading"><div><p className="eyebrow">KHÁM PHÁ VIỆT NAM</p><h2>Khám phá địa điểm</h2></div>{narrow && <button type="button" className="outline discovery-sheet-close" onClick={() => setSheet(null)}>Thu gọn</button>}<div className="discovery-heading-actions"><button className={`outline ${nearMe ? 'selected' : ''}`} disabled={locating} onClick={toggleNearMe}>{locating ? 'Đang lấy vị trí…' : nearMe ? 'Đang lọc gần tôi' : 'Gần tôi'}</button>{token && <button className={`outline ${favoritesOnly ? 'selected' : ''}`} onClick={() => { setFavoritesOnly(value => !value); setPage(0) }}>{favoritesOnly ? '♥ Địa điểm yêu thích' : '♡ Yêu thích'}</button>}<button className={`outline ${mapAreaOnly ? 'selected' : ''}`} onClick={() => { setMapAreaOnly(value => !value); setPage(0) }}>{mapAreaOnly ? 'Đang lọc vùng bản đồ' : 'Tìm trong khung bản đồ'}</button></div></header>
        <div className="discovery-toolbar"><label className="discovery-search">Tìm địa điểm<input value={query} onChange={event => { setQuery(event.target.value); setMapFocus(null); setSuggestOpen(true); setPage(0) }} placeholder="Tên địa điểm, món ăn, thành phố"/><span className="discovery-suggestions">{suggestions.map(item => <button type="button" key={item.id} onClick={() => chooseSuggestion(item)}><strong>{item.name}</strong><small>{item.city} · {item.country}</small></button>)}</span></label>
          <label>Danh mục<select value={category} onChange={event => { const value = event.target.value; updateFilter(setCategory, value); if (value !== 'FOOD') setDish('') }}><option value="">Mọi danh mục</option>{DESTINATION_CATEGORIES.map(item => { const count = categoryFacets.find(facet => facet.value === item.value)?.count; return <option value={item.value} key={item.value}>{count == null ? item.label : `${item.label} · ${count}`}</option> })}{categoryFacets.filter(facet => !DESTINATION_CATEGORIES.some(item => item.value === facet.value)).map(facet => <option value={facet.value} key={facet.value}>{destinationCategoryLabel(facet.value)} · {facet.count}</option>)}</select></label>
          {category === 'FOOD' && <label>Món<select value={dish} onChange={event => updateFilter(setDish, event.target.value)}><option value="">Mọi món</option>{dish && !dishFacets.some(facet => facet.value === dish) && <option value={dish}>{dish}</option>}{dishFacets.map(facet => <option key={facet.value} value={facet.value}>{facet.value} · {facet.count}</option>)}</select></label>}
          <label>Thành phố<select value={city} onChange={event => { setCityFromNearMe(false); setWard(''); updateFilter(setCity, event.target.value) }}><option value="">Mọi thành phố</option>{city && !cityFacets.some(facet => facet.value === city) && <option value={city}>{city}</option>}{cityFacets.map(facet => <option key={facet.value} value={facet.value}>{facet.value} · {facet.count}</option>)}</select></label>
          <label>Phường<select value={ward} disabled={!city} onChange={event => updateFilter(setWard, event.target.value)}><option value="">{city ? 'Mọi phường' : 'Chọn thành phố trước'}</option>{ward && !wardFacets.some(facet => facet.value === ward) && <option value={ward}>{ward}</option>}{wardFacets.map(facet => <option key={facet.value} value={facet.value}>{facet.value} · {facet.count}</option>)}</select></label>
          <label>Chủ đề<select value={tag} onChange={event => updateFilter(setTag, event.target.value)}><option value="">Mọi chủ đề</option>{tagFacets.map(facet => <option key={facet.value} value={facet.value}>{facet.value} · {facet.count}</option>)}</select></label>
          {nearMe && <label>Bán kính gần tôi<select value={nearRadiusKm} onChange={event => { setNearRadiusKm(Number(event.target.value)); setPage(0) }}><option value="25">25 km</option><option value="100">100 km</option><option value="250">250 km</option></select></label>}
          {selected && !nearMe && <label>Bán kính quanh điểm<span className="discovery-radius"><input type="range" min={0} max={500} step={5} value={radiusKm} aria-valuetext={radiusKm === 0 ? 'Tắt lọc bán kính' : `${radiusKm} km`} onChange={event => { setRadiusKm(Number(event.target.value)); setPage(0) }}/><output>{radiusKm === 0 ? 'Tắt' : `${radiusKm} km`}</output></span></label>}
          {token && <label>Thêm vào chuyến<select value={tripId} onChange={event => setTripId(event.target.value)}><option value="">Chọn chuyến đi</option>{trips.map(trip => <option value={trip.id} key={trip.id}>{trip.name}</option>)}</select></label>}
        </div>
        {message && <p className="notice">{message}</p>}{error && <p className="error">{error}</p>}
      </div>
    </div>
    <OverlayOffset onNarrow={setNarrow}/>
    <aside className="destination-results">{narrow && <button type="button" className="outline discovery-sheet-close" onClick={() => setSheet(null)}>Thu gọn</button>}<div className="discovery-result-count">{busy ? 'Đang tìm…' : `${total} địa điểm`}{nearMe ? ` · trong ${nearRadiusKm} km` : ''}</div>{items.map(item => <article className={`destination-card ${selected?.id === item.id ? 'active' : ''}`} key={item.id} onClick={() => chooseResult(item)}><div className="destination-card-copy"><div className="destination-card-title"><h3>{item.name}</h3><button className="favorite-button" disabled={busyId === item.id} aria-label={item.favorite ? 'Bỏ yêu thích' : 'Thêm yêu thích'} onClick={event => { event.stopPropagation(); void toggleFavorite(item) }}>{item.favorite ? '♥' : '♡'}</button></div><p>{item.city} · {destinationCategoryLabel(item.category)}</p></div></article>)}{items.length === 0 && !busy && !error && <div className="destination-empty"><strong>Chưa tìm thấy địa điểm</strong><p>Thử từ khóa khác hoặc bỏ bớt bộ lọc.</p></div>}{total > 12 && <div className="search-pagination"><button className="outline" disabled={page === 0 || busy} onClick={() => setPage(value => Math.max(0, value - 1))}>Trước</button><span>Trang {page + 1} / {Math.ceil(total / 12)}</span><button className="outline" disabled={(page + 1) * 12 >= total || busy} onClick={() => setPage(value => value + 1)}>Tiếp</button></div>}</aside>
    {selected && <aside className="destination-detail"><button className="icon-button destination-detail-close" aria-label="Đóng chi tiết" onClick={() => { if (narrow) setSheet(null); else setSelected(null) }}>×</button><p className="eyebrow">{destinationCategoryLabel(selected.category)}</p><h3>{selected.name}</h3><p>{selected.city} · {selected.country}</p>{selected.address && <p>{selected.address}</p>}<MarkdownView text={selected.description}/>{selected.editorialReview && <MarkdownView text={selected.editorialReview}/>}{selected.category === 'FOOD' && selected.recommendedMenu && <p className="destination-menu"><strong>Món nên thử</strong><span>{selected.recommendedMenu}</span></p>}<DestinationTags key={selected.id} tags={selected.tags}/><div className="destination-card-actions"><button className="favorite-button" disabled={busyId === selected.id} aria-label={selected.favorite ? 'Bỏ yêu thích' : 'Thêm yêu thích'} onClick={() => void toggleFavorite(selected)}>{selected.favorite ? '♥' : '♡'}</button><a className="outline destination-map-link" href={googleMapsUrl(selected)} target="_blank" rel="noopener noreferrer" aria-label={`Mở ${selected.name} trên Google Maps`}>↗ Mở Google Maps</a><button className="primary destination-add" disabled={busyId === selected.id || (!!token && !tripId) || selected.latitude == null || selected.longitude == null} title={selected.latitude == null || selected.longitude == null ? 'Chưa có tọa độ xác thực để thêm vào bản đồ chuyến đi' : undefined} onClick={() => void addToTrip(selected)}>{selected.latitude == null || selected.longitude == null ? 'Chưa có tọa độ' : token ? '＋ Thêm vào chuyến đi' : 'Đăng nhập để thêm'}</button></div><DestinationReviewForm token={token} destination={selected} onRequireLogin={requireLogin} onRewarded={text => setMessage(text)}/></aside>}
  </section>
}

function DestinationReviewForm({ token, destination, onRequireLogin, onRewarded }: { token?: string; destination: Destination; onRequireLogin: () => void; onRewarded: (message: string) => void }) {
  const [content, setContent] = useState('')
  const [files, setFiles] = useState<File[]>([])
  const [review, setReview] = useState<DestinationReview | null>(null)
  const [reviews, setReviews] = useState<PublicDestinationReview[]>([])
  const [reviewTotal, setReviewTotal] = useState(0)
  const [reviewPage, setReviewPage] = useState(0)
  const [busy, setBusy] = useState(false)
  const [error, setError] = useState('')
  useEffect(() => {
    setContent(''); setFiles([]); setReview(null); setReviews([]); setReviewTotal(0); setReviewPage(0); setError('')
    let active = true
    if (token) getMyDestinationReview(token, destination.id).then(result => { if (active) setReview(result) }).catch(() => { if (active) setReview(null) })
    return () => { active = false }
  }, [token, destination.id])
  useEffect(() => {
    let active = true
    listDestinationReviews(destination.id, reviewPage).then(result => { if (active) { setReviews(result.reviews); setReviewTotal(result.total) } }).catch(() => { if (active) { setReviews([]); setReviewTotal(0) } })
    return () => { active = false }
  }, [destination.id, reviewPage])
  async function submit() {
    if (!token) { onRequireLogin(); return }
    if (content.trim().length < 20 || files.length === 0) { setError('Cần review ít nhất 20 ký tự và ít nhất một ảnh.'); return }
    setBusy(true); setError('')
    try {
      const result = await submitDestinationReview(token, destination.id, content.trim(), files)
      setReview(result.review)
      setReviewPage(0)
      const page = await listDestinationReviews(destination.id, 0)
      setReviews(page.reviews); setReviewTotal(page.total)
      onRewarded(result.pearlsAwarded ? `Đã nhận ${result.pearlsAwarded} ngọc trai.` : 'Địa điểm này đã được ghi nhận trước đó.')
    } catch (e) { setError(e instanceof Error ? e.message : 'Không gửi được review') }
    finally { setBusy(false) }
  }
  return <div className="destination-review"><DestinationReviewList reviews={reviews} total={reviewTotal} page={reviewPage} onPage={setReviewPage}/>{review ? <strong>Đã khám phá</strong> : <><strong>Review để nhận ngọc trai</strong><textarea rows={3} maxLength={2000} value={content} onChange={event => setContent(event.target.value)} placeholder="Bạn đã thấy gì ở địa điểm này?"/><label className="destination-review-file"><input key={destination.id} type="file" accept="image/jpeg,image/png,image/webp,image/gif" multiple onChange={event => setFiles([...(event.target.files ?? [])])}/><span>{files.length ? `${files.length} ảnh đã chọn` : 'Chọn ảnh'}</span><small>JPEG, PNG, WebP hoặc GIF</small></label>{files.length > 0 && <ReviewFilePreviews files={files}/>}<button className="primary" disabled={busy || (!!token && (content.trim().length < 20 || files.length === 0))} onClick={() => void submit()}>{token ? (busy ? 'Đang gửi…' : 'Gửi review') : 'Đăng nhập để gửi review'}</button></>}{error && <p className="error">{error}</p>}</div>
}

function DestinationReviewList({ reviews, total, page, onPage }: { reviews: PublicDestinationReview[]; total: number; page: number; onPage: (page: number) => void }) {
  const pages = Math.max(1, Math.ceil(total / 5))
  return <div className="destination-review-list"><strong>{total ? `${total} review` : 'Chưa có review'}</strong>{reviews.map(review => <article key={review.id}><header><b>{review.authorName}</b><time dateTime={review.createdAt}>{new Date(review.createdAt).toLocaleDateString('vi-VN')}</time></header><p>{review.content}</p><ReviewPhotoStrip photos={review.photos}/></article>)}{total > 5 && <div className="search-pagination"><button className="outline" disabled={page === 0} onClick={() => onPage(page - 1)}>Trước</button><span>Trang {page + 1} / {pages}</span><button className="outline" disabled={page + 1 >= pages} onClick={() => onPage(page + 1)}>Tiếp</button></div>}</div>
}

function ReviewPhotoStrip({ photos }: { photos: DestinationReview['photos'] }) {
  const [urls, setUrls] = useState<string[]>([])
  useEffect(() => {
    let active = true
    const loaded: string[] = []
    Promise.all(photos.map(photo => loadReviewPhoto(photo.contentUrl))).then(next => {
      loaded.push(...next)
      if (active) setUrls(next)
      else next.forEach(url => URL.revokeObjectURL(url))
    }).catch(() => { if (active) setUrls([]) })
    return () => { active = false; loaded.forEach(url => URL.revokeObjectURL(url)) }
  }, [photos])
  if (!urls.length) return null
  return <div className="destination-review-photos">{urls.map(url => <img key={url} src={url} alt=""/>)}</div>
}

function ReviewFilePreviews({ files }: { files: File[] }) {
  const [urls, setUrls] = useState<string[]>([])
  useEffect(() => {
    const next = files.map(file => URL.createObjectURL(file))
    setUrls(next)
    return () => next.forEach(url => URL.revokeObjectURL(url))
  }, [files])
  return <div className="destination-review-photos">{urls.map(url => <img key={url} src={url} alt=""/>)}</div>
}

function DestinationTags({ tags }: { tags: string[] }) {
  const [open, setOpen] = useState(false)
  const visible = open ? tags : tags.slice(0, 3)
  return <div className="destination-tags">{visible.map(value => <span key={value}>{value}</span>)}{tags.length > 3 && <button type="button" className="destination-tags-more" aria-expanded={open} onClick={() => setOpen(value => !value)}>{open ? 'Thu gọn' : `+${tags.length - 3}`}</button>}</div>
}

function googleMapsUrl(item: Destination): string {
  const query = item.latitude != null && item.longitude != null
    ? `${item.latitude},${item.longitude}`
    : [item.name, item.address, item.city, 'Việt Nam'].filter(Boolean).join(', ')
  return `https://www.google.com/maps/search/?${new URLSearchParams({ api: '1', query })}`
}

function destinationDishes(item: Destination) {
  if (item.category !== 'FOOD') return []
  const skip = new Set(['sống ảo', 'shop online', 'karaoke', 'khách sạn', 'tán gẫu'])
  return [...new Set([...item.tags, ...(item.recommendedMenu ?? '').split(/[,;]/)].map(value => value.trim().replace(/\s+/g, ' ')).filter(value => value && !skip.has(value.toLowerCase()) && !/^[a-z0-9_]+$/.test(value)))]
}

function makeFacets(values: string[]): DestinationFacet[] {
  const counts = new Map<string, number>()
  for (const value of values) counts.set(value, (counts.get(value) ?? 0) + 1)
  return [...counts].map(([value, count]) => ({ value, count })).sort((a, b) => a.value.localeCompare(b.value))
}

function nearestCity(destinations: Destination[], latitude: number, longitude: number) {
  return destinations.filter(item => item.city && item.latitude != null && item.longitude != null).sort((a, b) => (a.latitude! - latitude) ** 2 + (a.longitude! - longitude) ** 2 - ((b.latitude! - latitude) ** 2 + (b.longitude! - longitude) ** 2))[0]?.city ?? ''
}

function DestinationMarkers({ destinations, selected, onSelect }: { destinations: Destination[]; selected: Destination | null; onSelect: (item: Destination) => void }) {
  const markers = selected?.latitude != null && selected.longitude != null && !destinations.some(item => item.id === selected.id) ? [...destinations, selected] : destinations
  return <>{markers.filter(item => item.latitude != null && item.longitude != null).map(item => <Marker key={item.id} position={[item.latitude!, item.longitude!]} icon={item.id === selected?.id ? selectedDestinationIcon : destinationIcon} zIndexOffset={item.id === selected?.id ? 800 : 0} eventHandlers={{ click: () => onSelect(item) }}/>)}</>
}
function MapResize() {
  const map = useMap()
  useEffect(() => {
    const resize = () => map.invalidateSize()
    resize()
    const observer = new ResizeObserver(resize)
    observer.observe(map.getContainer())
    window.addEventListener('resize', resize)
    return () => { observer.disconnect(); window.removeEventListener('resize', resize) }
  }, [map])
  return null
}
function OverlayOffset({ onNarrow }: { onNarrow: (narrow: boolean) => void }) {
  useEffect(() => {
    const overlay = document.querySelector('.discovery-overlay')
    const page = document.querySelector('.discovery-page') as HTMLElement | null
    if (!overlay || !page) return
    const apply = () => {
      page.style.setProperty('--discovery-overlay-h', `${Math.round(overlay.getBoundingClientRect().height)}px`)
      onNarrow(page.clientWidth <= 860)
    }
    apply()
    const observer = new ResizeObserver(apply)
    observer.observe(overlay)
    observer.observe(page)
    return () => observer.disconnect()
  }, [onNarrow])
  return null
}
function UserLocationFocus({ location, active }: { location: UserLocation | null; active: boolean }) {
  const map = useMap()
  useEffect(() => { if (active && location) map.setView([location.latitude, location.longitude], 12) }, [active, location, map])
  return null
}
function PlaceFocus({ place }: { place: Destination | null }) {
  const map = useMap()
  useEffect(() => { if (place?.latitude != null && place.longitude != null) map.setView([place.latitude, place.longitude], 14) }, [place, map])
  return null
}
function DestinationMapViewport({ destinations, fitResults, onBounds }: { destinations: Destination[]; fitResults: boolean; onBounds: (bounds: MapBounds) => void }) {
  const map = useMap()
  useMapEvents({ moveend: () => { const bounds = map.getBounds(); onBounds({ north: bounds.getNorth(), south: bounds.getSouth(), east: bounds.getEast(), west: bounds.getWest() }) } })
  useEffect(() => { if (!fitResults) return; const located = destinations.filter(item => item.latitude != null && item.longitude != null); if (located.length === 1) map.setView([located[0].latitude!, located[0].longitude!], 12); else if (located.length > 1) map.fitBounds(located.map(item => [item.latitude!, item.longitude!] as [number, number]), { padding: [24, 24], maxZoom: 6 }); else map.setView([16.5, 106.5], 5) }, [destinations, map, fitResults])
  return null
}
