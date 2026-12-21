import { useEffect, useState } from 'react'
import { RewardsMe, User, equipRewards, getRewards, purchaseReward } from './api'
import { UserAvatar } from './UserAvatar'

export function RewardsPanel({ token, profile, onUser }: { token: string; profile: User; onUser: (user: User) => void }) {
  const [data, setData] = useState<RewardsMe | null>(null)
  const [error, setError] = useState('')
  const [busy, setBusy] = useState('')
  async function refresh() {
    try { setData(await getRewards(token)); setError('') }
    catch (e) { setError(e instanceof Error ? e.message : 'Không tải được thành tựu') }
  }
  useEffect(() => { void refresh() }, [token])
  async function buy(itemId: string) {
    setBusy(itemId); setError('')
    try { apply(await purchaseReward(token, itemId)) }
    catch (e) { setError(e instanceof Error ? e.message : 'Không mua được vật phẩm') }
    finally { setBusy('') }
  }
  async function equip(next: Partial<Pick<RewardsMe, 'equippedAvatar' | 'equippedTheme' | 'equippedBadge' | 'equippedFrame'>>) {
    if (!data) return
    setBusy('equip'); setError('')
    try {
      apply(await equipRewards(token, {
        avatar: next.equippedAvatar ?? data.equippedAvatar,
        theme: next.equippedTheme ?? data.equippedTheme,
        badge: next.equippedBadge === undefined ? data.equippedBadge : next.equippedBadge,
        frame: next.equippedFrame === undefined ? data.equippedFrame : next.equippedFrame,
      }))
    } catch (e) { setError(e instanceof Error ? e.message : 'Không trang bị được') }
    finally { setBusy('') }
  }
  function apply(next: RewardsMe) {
    setData(next)
    onUser({ ...profile, equippedAvatar: next.equippedAvatar, equippedTheme: next.equippedTheme, equippedBadge: next.equippedBadge, equippedFrame: next.equippedFrame })
  }
  if (!data) return <section className="rewards-panel"><p className={error ? 'error' : 'muted'}>{error || 'Đang tải thành tựu…'}</p></section>
  const shop = data.items.filter(item => item.cost > 0)
  const wardrobe = data.items.filter(item => item.owned)
  return <section className="rewards-panel">
    <div className="section-heading"><div><p className="eyebrow">THÀNH TỰU</p><h2>Ngọc trai và phần thưởng</h2></div><strong className="pearl-balance">{data.pearlBalance} ngọc trai</strong></div>
    {error && <p className="error">{error}</p>}
    <div className="reward-progress">
      {[3, 10, 25].map(need => <article key={need}><span>MỐC {need}</span><strong>{Math.min(data.completedCount, need)}/{need}</strong><small>{data.completedCount >= need ? 'Đã mở avatar' : 'Hoàn thành địa điểm bằng review có ảnh'}</small></article>)}
    </div>
    <h3>Đã khám phá</h3>
    {data.checkins.length === 0 ? <p className="muted">Gửi review kèm ảnh ở trang Khám phá để nhận ngọc trai.</p> : <ul className="reward-checkins">{data.checkins.map(item => <li key={item.destinationId}><strong>{item.name}</strong><span>{item.city}</span></li>)}</ul>}
    <h3>Đang dùng</h3>
    <div className="reward-equip-preview"><UserAvatar name={profile.displayName} avatar={data.equippedAvatar} badge={data.equippedBadge} frame={data.equippedFrame}/><span>{profile.displayName}</span></div>
    <div className="reward-grid">{wardrobe.map(item => <article key={item.id} className={item.equipped ? 'owned equipped' : 'owned'}><strong>{item.name}</strong><small>{label(item.kind)}</small><button className="outline" disabled={!!busy || item.equipped} onClick={() => void equip(slot(item.kind, item.id))}>{item.equipped ? 'Đang dùng' : 'Dùng'}</button>{(item.kind === 'BADGE' || item.kind === 'FRAME') && item.equipped && <button className="text-button" disabled={!!busy} onClick={() => void equip(slot(item.kind, null))}>Gỡ</button>}</article>)}</div>
    <h3>Cửa hàng</h3>
    <div className="reward-grid">{shop.map(item => <article key={item.id} className={item.owned ? 'owned' : ''}><strong>{item.name}</strong><small>{label(item.kind)} · {item.owned ? 'Đã sở hữu' : `${item.cost} ngọc`}</small>{item.owned ? <button className="outline" disabled={!!busy || item.equipped} onClick={() => void equip(slot(item.kind, item.id))}>{item.equipped ? 'Đang dùng' : 'Dùng'}</button> : <button className="primary" disabled={!!busy || data.pearlBalance < item.cost} onClick={() => void buy(item.id)}>{busy === item.id ? 'Đang mua…' : 'Mua'}</button>}</article>)}</div>
  </section>
}

function label(kind: string) { return kind === 'AVATAR' ? 'Avatar' : kind === 'THEME' ? 'Theme' : kind === 'BADGE' ? 'Huy hiệu' : 'Khung' }
function slot(kind: string, id: string | null) {
  if (kind === 'AVATAR') return { equippedAvatar: id ?? 'letter' }
  if (kind === 'THEME') return { equippedTheme: id ?? 'default' }
  if (kind === 'BADGE') return { equippedBadge: id }
  return { equippedFrame: id }
}
