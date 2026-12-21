export const AVATAR_GLYPH: Record<string, string> = { compass: '🧭', boat: '⛵', lantern: '🏮', pearl: '⚪', 'pearl-avatar': '⚪', lotus: '🪷' }
export const BADGE_GLYPH: Record<string, string> = { explorer: '★', foodie: '🍜' }
export const THEME_CLASS: Record<string, string> = { default: '', sunset: 'theme-sunset', night: 'theme-night' }

export function milestoneUnlocked(completed: number, unlockCheckins: number | null) {
  return unlockCheckins == null || completed >= unlockCheckins
}

export function avatarGlyph(avatar: string | undefined, displayName: string) {
  return avatar && AVATAR_GLYPH[avatar] ? AVATAR_GLYPH[avatar] : displayName.slice(0, 1).toUpperCase()
}
