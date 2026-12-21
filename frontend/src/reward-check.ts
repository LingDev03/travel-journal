import { avatarGlyph, milestoneUnlocked } from './rewards.ts'

if (milestoneUnlocked(2, 3)) throw new Error('locked milestone opened too early')
if (!milestoneUnlocked(3, 3)) throw new Error('milestone at 3 should unlock')
if (!milestoneUnlocked(0, null)) throw new Error('starter items stay available')
if (avatarGlyph('compass', 'Chart') !== '🧭') throw new Error('compass avatar failed')
if (avatarGlyph('pearl-avatar', 'Chart') !== '⚪') throw new Error('pearl avatar failed')
if (avatarGlyph('letter', 'Chart') !== 'C') throw new Error('letter avatar failed')
console.log('reward check ok')
