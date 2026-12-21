import { monthlyTravelDays } from './overview-chart.ts'

const months = monthlyTravelDays(2026, [
  { startDate: '2026-01-30', endDate: '2026-02-02' },
  { startDate: '2025-12-30', endDate: '2026-01-02' },
  { startDate: '2026-03-01', endDate: '2026-03-01' },
])
if (months[0] !== 4 || months[1] !== 2 || months[2] !== 1) throw new Error('month buckets failed')
if (months.slice(3).some(Boolean)) throw new Error('empty months should stay 0')
if (monthlyTravelDays(2026, []).some(Boolean)) throw new Error('empty year failed')
console.log('overview chart check ok')
