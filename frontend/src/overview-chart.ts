export function monthlyTravelDays(year: number, trips: { startDate: string; endDate: string }[]) {
  const days = Array.from({ length: 12 }, () => 0)
  const from = `${year}-01-01`
  const to = `${year}-12-31`
  for (const trip of trips) {
    const start = trip.startDate < from ? from : trip.startDate
    const end = trip.endDate > to ? to : trip.endDate
    if (start > end) continue
    const cursor = new Date(`${start}T00:00:00Z`)
    const last = new Date(`${end}T00:00:00Z`)
    while (cursor <= last) {
      days[cursor.getUTCMonth()]++
      cursor.setUTCDate(cursor.getUTCDate() + 1)
    }
  }
  return days
}
