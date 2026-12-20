import { FormEvent, useEffect, useState } from 'react'
import { Link, Navigate, Route, Routes, useNavigate, useSearchParams } from 'react-router-dom'
import { acceptInvitation, createTrip, deleteTrip, getMembers, getProfile, inviteMember, listTrips, login, register, removeMember, Trip, TripMember, updateProfile, User } from './api'

type Session = { token: string; user: User }
const readSession = (): Session | null => { const raw = localStorage.getItem('travel-session'); return raw ? JSON.parse(raw) as Session : null }

function App() {
  const [routeParams] = useSearchParams()
  const [session, setSession] = useState<Session | null>(readSession)
  const save = (next: Session) => { localStorage.setItem('travel-session', JSON.stringify(next)); setSession(next) }
  const logout = () => { localStorage.removeItem('travel-session'); setSession(null) }
  const home = session ? <Home session={session} onLogout={logout} onUser={user => save({ ...session, user })}/> : <Navigate to="/login"/>
  return <Routes><Route path="/login" element={session ? <Navigate to="/"/> : <AuthPage onAuth={save}/>}/><Route path="/" element={home}/><Route path="/invitations/accept" element={session ? home : <Navigate to={`/login?token=${encodeURIComponent(routeParams.get('token') ?? '')}`}/>}/><Route path="*" element={<Navigate to="/"/>}/></Routes>
}

function AuthPage({ onAuth }: { onAuth: (session: Session) => void }) {
  const [searchParams] = useSearchParams()
  const [mode, setMode] = useState<'login' | 'register'>('login')
  const [email, setEmail] = useState(''); const [password, setPassword] = useState(''); const [displayName, setDisplayName] = useState('')
  const [error, setError] = useState(''); const [busy, setBusy] = useState(false); const navigate = useNavigate()
  async function submit(event: FormEvent) {
    event.preventDefault(); setError(''); setBusy(true)
    try {
      const result = mode === 'login' ? await login({ email, password }) : await register({ email, password, displayName })
      onAuth({ token: result.token, user: result.user }); navigate(searchParams.get('token') ? `/?token=${encodeURIComponent(searchParams.get('token')!)}` : '/')
    } catch (e) { setError(e instanceof Error ? e.message : 'Đã có lỗi xảy ra') } finally { setBusy(false) }
  }
  return <main className="auth-layout"><section className="welcome"><div className="brand"><span className="brand-mark">✳</span> travel journal</div><div className="welcome-copy"><p className="eyebrow">YOUR TRIPS, ALL IN ONE PLACE</p><h1>Đi xa hơn.<br/>Nhớ lâu hơn.</h1><p>Lên kế hoạch cho chuyến đi, cùng nhau khám phá và giữ lại những khoảnh khắc đáng nhớ.</p></div><span className="welcome-foot">PLAN · TRAVEL · REMEMBER</span></section><section className="auth-panel"><div className="auth-card"><p className="eyebrow">BẮT ĐẦU HÀNH TRÌNH</p><h2>{mode === 'login' ? 'Chào mừng trở lại' : 'Tạo tài khoản'}</h2><p className="muted">{mode === 'login' ? 'Đăng nhập để tiếp tục với những chuyến đi của bạn.' : 'Tạo không gian riêng để lên kế hoạch và lưu kỷ niệm.'}</p><form onSubmit={submit}>{mode === 'register' && <label>Tên hiển thị<input required maxLength={100} value={displayName} onChange={e => setDisplayName(e.target.value)} placeholder="Tên của bạn"/></label>}<label>Email<input required type="email" value={email} onChange={e => setEmail(e.target.value)} placeholder="you@example.com"/></label><label>Mật khẩu<input required type="password" minLength={mode === 'register' ? 10 : 1} value={password} onChange={e => setPassword(e.target.value)} placeholder={mode === 'register' ? 'Ít nhất 10 ký tự' : 'Nhập mật khẩu'}/></label>{error && <p className="error">{error}</p>}<button className="primary" disabled={busy}>{busy ? 'Đang xử lý…' : mode === 'login' ? 'Đăng nhập' : 'Tạo tài khoản'} <span>→</span></button></form><p className="switch-copy">{mode === 'login' ? 'Chưa có tài khoản?' : 'Đã có tài khoản?'} <button className="text-button" onClick={() => { setMode(mode === 'login' ? 'register' : 'login'); setError('') }}>{mode === 'login' ? 'Đăng ký' : 'Đăng nhập'}</button></p></div></section></main>
}

function Home({ session, onLogout, onUser }: { session: Session; onLogout: () => void; onUser: (user: User) => void }) {
  const [profile, setProfile] = useState(session.user); const [trips, setTrips] = useState<Trip[]>([]); const [selected, setSelected] = useState<Trip | null>(null)
  const [members, setMembers] = useState<TripMember[]>([]); const [editingProfile, setEditingProfile] = useState(false); const [showCreate, setShowCreate] = useState(false); const [inviteEmail, setInviteEmail] = useState(''); const [invitationUrl, setInvitationUrl] = useState('')
  const [message, setMessage] = useState(''); const [busy, setBusy] = useState(false); const [searchParams, setSearchParams] = useSearchParams()
  async function refreshTrips(selectId?: string) {
    const result = await listTrips(session.token); setTrips(result)
    const next = result.find(t => t.id === selectId) ?? (selectId ? null : selected ? result.find(t => t.id === selected.id) ?? null : null)
    setSelected(next)
    if (next) setMembers(await getMembers(session.token, next.id)); else setMembers([])
  }
  useEffect(() => {
    Promise.all([getProfile(session.token), listTrips(session.token)]).then(async ([user, result]) => {
      setProfile(user); onUser(user); setTrips(result)
      const next = result.find(t => t.id === searchParams.get('trip')) ?? result[0] ?? null
      setSelected(next); if (next) setMembers(await getMembers(session.token, next.id))
    }).catch(() => { setMessage('Phiên đăng nhập hết hạn. Vui lòng đăng nhập lại.'); onLogout() })
  }, [])
  useEffect(() => {
    const token = searchParams.get('token')
    if (!token) return
    acceptInvitation(session.token, token).then(async trip => { setSearchParams({ trip: trip.id }); await refreshTrips(trip.id); setMessage(`Bạn đã tham gia chuyến đi “${trip.name}”.`) }).catch(e => setMessage(e instanceof Error ? e.message : 'Không thể chấp nhận lời mời'))
  }, [searchParams])
  async function submitCreate(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const form = new FormData(event.currentTarget); setBusy(true); setMessage('')
    try {
      const trip = await createTrip(session.token, { name: String(form.get('name')), destination: String(form.get('destination')), description: String(form.get('description') || ''), startDate: String(form.get('startDate')), endDate: String(form.get('endDate')), tripType: String(form.get('tripType')) as Trip['tripType'], visibility: 'PRIVATE', budget: form.get('budget') ? Number(form.get('budget')) : null, currency: String(form.get('currency') || 'VND') })
      await refreshTrips(trip.id); setShowCreate(false); setMessage('Đã tạo chuyến đi.')
    } catch (e) { setMessage(e instanceof Error ? e.message : 'Không thể tạo chuyến đi') } finally { setBusy(false) }
  }
  async function sendInvite(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); if (!selected) return; setBusy(true)
    try { const invite = await inviteMember(session.token, selected.id, inviteEmail); setInvitationUrl(`${location.origin}${invite.acceptUrl}`); setInviteEmail(''); setMessage('Lời mời đã tạo. Gửi liên kết này cho thành viên.') }
    catch (e) { setMessage(e instanceof Error ? e.message : 'Không thể mời thành viên') } finally { setBusy(false) }
  }
  async function remove(userId: string) {
    if (!selected || !confirm('Xóa thành viên này khỏi chuyến đi?')) return
    try { await removeMember(session.token, selected.id, userId); setMembers(await getMembers(session.token, selected.id)); setMessage('Đã xóa thành viên.') } catch (e) { setMessage(e instanceof Error ? e.message : 'Không thể xóa thành viên') }
  }
  async function removeTrip() {
    if (!selected || !confirm(`Xóa chuyến đi “${selected.name}”?`)) return
    try { await deleteTrip(session.token, selected.id); setSelected(null); await refreshTrips(); setMessage('Đã xóa chuyến đi.') } catch (e) { setMessage(e instanceof Error ? e.message : 'Không thể xóa chuyến đi') }
  }
  async function saveProfile(event: FormEvent<HTMLFormElement>) {
    event.preventDefault(); const data = new FormData(event.currentTarget)
    try { const user = await updateProfile(session.token, { displayName: String(data.get('displayName')), country: String(data.get('country') || '') || null, bio: String(data.get('bio') || '') || null }); setProfile(user); onUser(user); setEditingProfile(false); setMessage('Hồ sơ đã được cập nhật.') } catch (e) { setMessage(e instanceof Error ? e.message : 'Không thể lưu hồ sơ') }
  }
  const isManager = members.find(m => m.userId === profile.id)?.role !== 'MEMBER'
  return <div className="app-shell"><header className="topbar"><Link className="brand" to="/"><span className="brand-mark">✳</span> travel journal</Link><div className="top-actions"><span className="avatar">{profile.displayName.slice(0, 1).toUpperCase()}</span><span className="user-name">{profile.displayName}</span><button className="text-button" onClick={onLogout}>Đăng xuất</button></div></header><div className="dashboard"><aside className="sidebar"><p className="eyebrow">WORKSPACE</p><button className={`nav-item ${!selected ? 'active' : ''}`} onClick={() => { setSelected(null); setSearchParams({}) }}>◷　Tổng quan</button><p className="eyebrow trip-nav-label">CHUYẾN ĐI</p>{trips.map(trip => <button key={trip.id} className={`nav-item trip-nav ${selected?.id === trip.id ? 'active' : ''}`} onClick={() => { setSelected(trip); setSearchParams({ trip: trip.id }); getMembers(session.token, trip.id).then(setMembers) }}>⌖　{trip.name}</button>)}<button className="nav-item" onClick={() => setShowCreate(true)}>＋　Tạo chuyến đi</button><button className="nav-item" onClick={() => { setSelected(null); setSearchParams({ profile: 'true' }) }}>⚙　Hồ sơ</button></aside><main className="content"><div className="page-heading"><div><p className="eyebrow">{selected ? `${selected.tripType === 'GROUP' ? 'GROUP TRIP' : 'PERSONAL TRIP'} · ${selected.status}` : 'KHÔNG GIAN CỦA BẠN'}</p><h1>{selected ? selected.name : `Xin chào, ${profile.displayName.split(' ')[0]}`} <span>✳</span></h1><p className="muted">{selected ? `${selected.destination} · ${selected.startDate} — ${selected.endDate}` : 'Mọi hành trình đẹp đều bắt đầu từ một kế hoạch.'}</p></div><button className="primary create-button" onClick={() => setShowCreate(true)}>＋　Tạo chuyến đi</button></div>{message && <p className="notice">{message}</p>}{invitationUrl && <div className="invite-link"><span>{invitationUrl}</span><button className="outline" onClick={() => navigator.clipboard.writeText(invitationUrl)}>Sao chép liên kết</button><button className="icon-button" aria-label="Đóng" onClick={() => setInvitationUrl('')}>×</button></div>}
    {showCreate && <section className="form-card"><div className="section-heading"><div><p className="eyebrow">NEW ADVENTURE</p><h2>Tạo chuyến đi</h2></div><button className="icon-button" onClick={() => setShowCreate(false)}>×</button></div><form className="trip-form" onSubmit={submitCreate}><label>Tên chuyến đi<input name="name" required maxLength={120} placeholder="Ví dụ: Đà Lạt cuối tuần"/></label><label>Điểm đến<input name="destination" required maxLength={200} placeholder="Thành phố hoặc quốc gia"/></label><label>Ngày bắt đầu<input name="startDate" required type="date"/></label><label>Ngày kết thúc<input name="endDate" required type="date"/></label><label>Loại chuyến đi<select name="tripType"><option value="PERSONAL">Cá nhân</option><option value="GROUP">Theo nhóm</option></select></label><label>Ngân sách<input name="budget" type="number" min="0" step="0.01" placeholder="Không bắt buộc"/></label><label>Tiền tệ<input name="currency" defaultValue="VND" maxLength={3} required/></label><label className="wide">Mô tả<textarea name="description" rows={2}/></label><button className="primary" disabled={busy}>{busy ? 'Đang tạo…' : 'Tạo chuyến đi'}</button></form></section>}
    {selected ? <><section className="trip-overview"><div className="trip-overview-copy"><p className="eyebrow">TRIP OVERVIEW</p><h2>{selected.destination}</h2><p>{selected.description || 'Chưa có mô tả cho chuyến đi này.'}</p><span className="phase-tag">{selected.tripType === 'GROUP' ? 'Chuyến đi nhóm' : 'Chuyến đi cá nhân'} · {selected.currency}{selected.budget ? ` · Ngân sách ${Number(selected.budget).toLocaleString()}` : ''}</span></div><div className="trip-dates"><span>KHỞI HÀNH</span><strong>{selected.startDate}</strong><span>KẾT THÚC</span><strong>{selected.endDate}</strong></div></section><section className="profile-section"><div className="section-heading"><div><p className="eyebrow">TRAVEL CREW</p><h2>Thành viên <span className="count-pill">{members.length}</span></h2></div>{isManager && selected.tripType === 'GROUP' && <form className="inline-invite" onSubmit={sendInvite}><input aria-label="Email thành viên" required type="email" value={inviteEmail} onChange={e => setInviteEmail(e.target.value)} placeholder="Email thành viên"/><button className="primary" disabled={busy}>Mời thành viên</button></form>}</div><div className="member-list">{members.map(member => <div className="member-row" key={member.id}><span className="avatar">{member.displayName.slice(0, 1).toUpperCase()}</span><div className="member-info"><strong>{member.displayName}</strong><span>{member.email}</span></div><span className="role-badge">{member.role}</span>{isManager && member.role !== 'OWNER' && <button className="text-button remove-button" onClick={() => remove(member.userId)}>Xóa</button>}</div>)}</div></section>{isManager && <button className="danger-text" onClick={removeTrip}>Xóa chuyến đi</button>}</> : searchParams.has('profile') ? <section className="profile-section"><div className="section-heading"><div><p className="eyebrow">YOUR ACCOUNT</p><h2>Hồ sơ cá nhân</h2></div><button className="outline" onClick={() => setEditingProfile(!editingProfile)}>{editingProfile ? 'Hủy' : 'Chỉnh sửa hồ sơ'}</button></div>{editingProfile ? <form className="profile-form" onSubmit={saveProfile}><label>Tên hiển thị<input name="displayName" required maxLength={100} defaultValue={profile.displayName}/></label><label>Quốc gia<input name="country" maxLength={100} defaultValue={profile.country ?? ''}/></label><label className="wide">Giới thiệu<textarea name="bio" maxLength={500} rows={3} defaultValue={profile.bio ?? ''}/></label><button className="primary">Lưu thay đổi</button></form> : <div className="profile-details"><div><span>Email</span><strong>{profile.email}</strong></div><div><span>Quốc gia</span><strong>{profile.country || 'Chưa cập nhật'}</strong></div><div className="wide"><span>Giới thiệu</span><strong>{profile.bio || 'Thêm vài dòng giới thiệu về bạn.'}</strong></div></div>}</section> : <><section className="welcome-card"><div className="card-copy"><p className="eyebrow">YOUR NEXT ADVENTURE</p><h2>{trips.length ? 'Mỗi chuyến đi, một câu chuyện.' : 'Sẵn sàng cho chuyến đi tiếp theo?'}</h2><p>{trips.length ? `Bạn đang có ${trips.length} chuyến đi. Chọn một chuyến để xem thành viên và thông tin.` : 'Tạo chuyến đi đầu tiên để bắt đầu gom lịch trình, chi phí và kỷ niệm vào cùng một nơi.'}</p><span className="phase-tag">Phase 2 · Chuyến đi & cộng tác</span></div><div className="sun-art"><div className="sun"></div><div className="hill hill-back"></div><div className="hill hill-front"></div><div className="path"></div></div></section><section className="trip-grid">{trips.map(trip => <button className="trip-card" key={trip.id} onClick={() => { setSelected(trip); setSearchParams({ trip: trip.id }); getMembers(session.token, trip.id).then(setMembers) }}><span className="trip-type-label">{trip.tripType === 'GROUP' ? 'GROUP TRIP' : 'PERSONAL TRIP'}</span><strong>{trip.name}</strong><span>{trip.destination}</span><small>{trip.startDate} — {trip.endDate}</small><span className="trip-card-arrow">↗</span></button>)}</section></>}</main></div></div>
}

export default App
