import { BADGE_GLYPH, avatarGlyph } from './rewards'

export function UserAvatar({ name, avatar, badge, frame }: { name: string; avatar?: string | null; badge?: string | null; frame?: string | null }) {
  return <span className={`avatar${frame ? ` frame-${frame}` : ''}`}>{avatarGlyph(avatar ?? 'letter', name)}{badge && BADGE_GLYPH[badge] ? <i className="avatar-badge">{BADGE_GLYPH[badge]}</i> : null}</span>
}
