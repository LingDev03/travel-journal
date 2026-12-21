const API = import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api/v1'
export type User = { id: string; email: string; displayName: string; country: string | null; bio: string | null; phone: string | null; equippedAvatar?: string; equippedTheme?: string; equippedBadge?: string | null; equippedFrame?: string | null }
export type AuthResult = { token: string; tokenType: string; user: User }
export type Trip = { id: string; ownerId: string; name: string; description: string | null; destination: string; startDate: string; endDate: string; tripType: 'PERSONAL' | 'GROUP'; visibility: 'PRIVATE' | 'SHARED'; status: string; budget: number | null; currency: string }
export type TripMember = { id: string; userId: string; email: string; displayName: string; phone: string | null; placeholder: boolean; equippedAvatar?: string; equippedBadge?: string | null; equippedFrame?: string | null; role: 'OWNER' | 'ADMIN' | 'MEMBER'; status: string }
export type DestinationReview = { id: string; destinationId: string; content: string; photos: { id: string; fileName: string; mimeType: string; fileSize: number; contentUrl: string }[] }
export type PublicDestinationReview = DestinationReview & { authorName: string; createdAt: string }
export type PublicDestinationReviewPage = { total: number; page: number; size: number; reviews: PublicDestinationReview[] }
export type RewardResult = { pearlsAwarded: number; pearlBalance: number; newlyUnlocked: string[]; review: DestinationReview }
export type RewardItem = { id: string; kind: 'AVATAR' | 'THEME' | 'BADGE' | 'FRAME'; name: string; cost: number; unlockCheckins: number | null; assetKey: string; owned: boolean; equipped: boolean }
export type RewardsMe = { pearlBalance: number; completedCount: number; checkins: { destinationId: string; name: string; city: string; createdAt: string }[]; items: RewardItem[]; equippedAvatar: string; equippedTheme: string; equippedBadge: string | null; equippedFrame: string | null }
export type Invitation = { tripId: string; email: string; role: string; token: string; acceptUrl: string; expiresAt: string }
export type Location = { id: string; name: string; address: string | null; latitude: number; longitude: number; category: string }
export type Activity = { id: string; dayId: string; locationId: string | null; title: string; description: string | null; startTime: string | null; endTime: string | null; category: string; estimatedCost: number | null; notes: string | null; sortOrder: number; location: Location | null; timeConflict: boolean }
export type ItineraryDay = { id: string; date: string; title: string | null; description: string | null; sortOrder: number; activities: Activity[] }
export type ExpenseShare = { userId: string; displayName: string; owedAmount: number; percentage: number | null }
export type Expense = { id: string; title: string; amount: number; currency: string; category: string; paidBy: string; paidByName: string; expenseDate: string; description: string | null; splitType: 'EQUAL' | 'CUSTOM' | 'PERCENTAGE'; createdBy: string; shares: ExpenseShare[] }
export type ExpenseSummary = { currency: string; totalExpenses: number; totalBudget: number | null; remainingBudget: number | null; expenseCount: number; byCategory: Record<string, number>; byMember: { userId: string; displayName: string; amount: number }[] }
export type Settlement = { fromUserId: string; fromName: string; toUserId: string; toName: string; amount: number; currency: string }
export type JournalPhoto = { id: string; uploadedBy: string; fileName: string; mimeType: string; fileSize: number; contentUrl: string }
export type JournalEntry = { id: string; tripId: string; authorId: string; title: string; content: string; entryDate: string; visibility: 'TRIP' | 'PRIVATE'; photos: JournalPhoto[] }
export type SearchPage = { results: { id: string; tripId: string; type: string; title: string; text: string | null; destination: string | null; category: string | null; date: string | null }[]; total: number; page: number; size: number }
export type TripDashboardData = { trip: { id: string; name: string; destination: string; startDate: string; endDate: string; status: string; currency: string; budget: number | null }; members: { id: string; displayName: string; role: string }[]; itinerary: { date: string; activities: { id: string; title: string; startTime: string | null; endTime: string | null; category: string; locationName: string | null; latitude: number | null; longitude: number | null }[] }[]; expenseSummary: { totalExpense: number; totalBudget: number | null; remainingBudget: number | null; currency: string }; recentJournalEntries: { id: string; title: string; entryDate: string; authorName: string; photoCount: number }[] }
export type PersonalOverviewData = { year: number; totalTrips: number; completedTrips: number; upcomingTrips: number; destinationCount: number; travelDays: number; spent: { currency: string; amount: number }[]; trips: { id: string; name: string; destination: string; startDate: string; endDate: string; status: string; completed: boolean; destinationCount: number; spent: number; currency: string }[] }
export type TripActivityItem = { id: string; action: string; entityType: string; entityId: string | null; metadata: Record<string, unknown>; actorId: string; actorName: string; createdAt: string }
export type Destination = { id: string; name: string; description: string; editorialReview: string | null; recommendedMenu: string | null; address: string; city: string; ward: string | null; country: string; category: string; latitude: number | null; longitude: number | null; tags: string[]; imageUrl: string | null; source: string; favorite: boolean }
export type DestinationFacet = { value: string; count: number }
export type DestinationSearchPage = { results: Destination[]; total: number; page: number; size: number; categories: DestinationFacet[]; cities: DestinationFacet[]; countries: DestinationFacet[]; tags: DestinationFacet[]; wards: DestinationFacet[]; dishes: DestinationFacet[] }

async function request<T>(path: string, options: RequestInit = {}, token?: string): Promise<T> {
  const response = await fetch(`${API}${path}`, { ...options, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...options.headers } })
  const body = await response.json().catch(() => ({}))
  if (!response.ok) throw new Error(body.message ?? 'Không thể kết nối máy chủ')
  return body as T
}

export const register = (data: { email: string; password: string; displayName: string }) => request<AuthResult>('/auth/register', { method: 'POST', body: JSON.stringify(data) })
export const login = (data: { email: string; password: string }) => request<AuthResult>('/auth/login', { method: 'POST', body: JSON.stringify(data) })
export const getProfile = (token: string) => request<User>('/users/me', {}, token)
export const updateProfile = (token: string, data: Pick<User, 'displayName' | 'country' | 'bio' | 'phone'>) => request<User>('/users/me', { method: 'PATCH', body: JSON.stringify(data) }, token)
export const listTrips = (token: string) => request<Trip[]>('/trips', {}, token)
export const createTrip = (token: string, data: { name: string; destination: string; description?: string; startDate: string; endDate: string; tripType: Trip['tripType']; visibility: Trip['visibility']; budget?: number | null; currency: string }) => request<Trip>('/trips', { method: 'POST', body: JSON.stringify(data) }, token)
export const duplicateTrip = (token: string, tripId: string) => request<Trip>(`/trips/${tripId}/duplicate`, { method: 'POST' }, token)
export const getMembers = (token: string, tripId: string) => request<TripMember[]>(`/trips/${tripId}/members`, {}, token)
export const inviteMember = (token: string, tripId: string, email: string, role: 'ADMIN' | 'MEMBER' = 'MEMBER') => request<Invitation>(`/trips/${tripId}/invitations`, { method: 'POST', body: JSON.stringify({ email, role }) }, token)
export const addGuestMember = (token: string, tripId: string, data: { displayName: string; phone: string }) => request<TripMember>(`/trips/${tripId}/members`, { method: 'POST', body: JSON.stringify(data) }, token)
export const acceptInvitation = (token: string, inviteToken: string) => request<Trip>(`/invitations/${encodeURIComponent(inviteToken)}/accept`, { method: 'POST' }, token)
export const updateTrip = (token: string, tripId: string, trip: Trip) => request<Trip>(`/trips/${tripId}`, { method: 'PUT', body: JSON.stringify({ name: trip.name, destination: trip.destination, description: trip.description, startDate: trip.startDate, endDate: trip.endDate, tripType: trip.tripType, visibility: trip.visibility, budget: trip.budget, currency: trip.currency }) }, token)
export const deleteTrip = (token: string, tripId: string) => request<void>(`/trips/${tripId}`, { method: 'DELETE' }, token)
export const removeMember = (token: string, tripId: string, userId: string) => request<void>(`/trips/${tripId}/members/${userId}`, { method: 'DELETE' }, token)
export const getItinerary = (token: string, tripId: string) => request<ItineraryDay[]>(`/trips/${tripId}/itinerary`, {}, token)
export const addItineraryDay = (token: string, tripId: string, data: { date: string; title?: string; description?: string }) => request<ItineraryDay>(`/trips/${tripId}/itinerary/days`, { method: 'POST', body: JSON.stringify(data) }, token)
export const deleteItineraryDay = (token: string, dayId: string) => request<void>(`/itinerary/days/${dayId}`, { method: 'DELETE' }, token)
export const getLocations = (token: string, tripId: string, query = '') => request<Location[]>(`/trips/${tripId}/locations${query ? `?q=${encodeURIComponent(query)}` : ''}`, {}, token)
export const addLocation = (token: string, tripId: string, data: Omit<Location, 'id'>) => request<Location>(`/trips/${tripId}/locations`, { method: 'POST', body: JSON.stringify(data) }, token)
export const addActivity = (token: string, dayId: string, data: Partial<Activity> & Pick<Activity, 'title'>) => request<Activity>(`/itinerary/days/${dayId}/activities`, { method: 'POST', body: JSON.stringify(data) }, token)
export const updateActivity = (token: string, activityId: string, data: Partial<Activity> & Pick<Activity, 'title'>) => request<Activity>(`/activities/${activityId}`, { method: 'PUT', body: JSON.stringify(data) }, token)
export const deleteActivity = (token: string, activityId: string) => request<void>(`/activities/${activityId}`, { method: 'DELETE' }, token)
export const listExpenses = (token: string, tripId: string) => request<Expense[]>(`/trips/${tripId}/expenses`, {}, token)
export const getExpenseSummary = (token: string, tripId: string) => request<ExpenseSummary>(`/trips/${tripId}/expenses/summary`, {}, token)
export const getSettlement = (token: string, tripId: string) => request<Settlement[]>(`/trips/${tripId}/expenses/settlement`, {}, token)
export const createExpense = (token: string, tripId: string, data: { title: string; amount: number; currency: string; category: string; paidBy: string; expenseDate: string; description?: string; splitType: Expense['splitType']; shares: { userId: string; amount?: number; percentage?: number }[] }) => request<Expense>(`/trips/${tripId}/expenses`, { method: 'POST', body: JSON.stringify(data) }, token)
export const updateExpense = (token: string, expenseId: string, data: { title: string; amount: number; currency: string; category: string; paidBy: string; expenseDate: string; description?: string; splitType: Expense['splitType']; shares: { userId: string; amount?: number; percentage?: number }[] }) => request<Expense>(`/expenses/${expenseId}`, { method: 'PUT', body: JSON.stringify(data) }, token)
export const deleteExpense = (token: string, expenseId: string) => request<void>(`/expenses/${expenseId}`, { method: 'DELETE' }, token)
export const listJournal = (token: string, tripId: string) => request<JournalEntry[]>(`/trips/${tripId}/journal`, {}, token)
export const createJournal = (token: string, tripId: string, data: { title: string; content: string; entryDate: string; visibility: JournalEntry['visibility'] }) => request<JournalEntry>(`/trips/${tripId}/journal`, { method: 'POST', body: JSON.stringify(data) }, token)
export const updateJournal = (token: string, entryId: string, data: { title: string; content: string; entryDate: string; visibility: JournalEntry['visibility'] }) => request<JournalEntry>(`/journal/${entryId}`, { method: 'PUT', body: JSON.stringify(data) }, token)
export const deleteJournal = (token: string, entryId: string) => request<void>(`/journal/${entryId}`, { method: 'DELETE' }, token)
export const uploadPhoto = async (token: string, tripId: string, file: File) => {
  const form = new FormData(); form.append('file', file)
  const response = await fetch(`${API}/trips/${tripId}/media`, { method: 'POST', headers: { Authorization: `Bearer ${token}` }, body: form })
  const body = await response.json().catch(() => ({})); if (!response.ok) throw new Error(body.message ?? 'Không thể tải ảnh lên'); return body as JournalPhoto
}
export const attachPhoto = (token: string, entryId: string, photoId: string) => request<void>(`/journal/${entryId}/media/${photoId}`, { method: 'POST' }, token)
export const deletePhoto = (token: string, photoId: string) => request<void>(`/media/${photoId}`, { method: 'DELETE' }, token)
export async function loadPhoto(token: string, photo: JournalPhoto) {
  const response = await fetch(`${API}${photo.contentUrl.replace('/api/v1','')}`, { headers: { Authorization: `Bearer ${token}` } })
  if (!response.ok) throw new Error('Không tải được ảnh')
  return URL.createObjectURL(await response.blob())
}
export const searchContent = (token: string, q: string, tripId?: string, page = 0, type = '', sort = 'relevance') => request<SearchPage>(`/search?${new URLSearchParams({ q, ...(tripId ? { tripId } : {}), ...(type ? { types: type } : {}), page: String(page), size: '10', sort })}`, {}, token)
export async function getTripDashboard(token: string, tripId: string) {
  const root = API.replace(/\/api\/v1\/?$/, '')
  const response = await fetch(`${root}/graphql`, { method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ query: 'query TripDashboard($tripId: ID!) { tripDashboard(tripId: $tripId) { trip { id name destination startDate endDate status currency budget } members { id displayName role } itinerary { date activities { id title startTime endTime category locationName latitude longitude } } expenseSummary { totalExpense totalBudget remainingBudget currency } recentJournalEntries { id title entryDate authorName photoCount } } }', variables: { tripId } }) })
  const body = await response.json().catch(() => ({})); if (!response.ok || body.errors?.length) throw new Error(body.errors?.[0]?.message ?? body.message ?? 'Không tải được dashboard GraphQL'); return body.data.tripDashboard as TripDashboardData
}
export async function getPersonalOverview(token: string, year: number) {
  const root = API.replace(/\/api\/v1\/?$/, '')
  const response = await fetch(`${root}/graphql`, { method: 'POST', headers: { 'Content-Type': 'application/json', Authorization: `Bearer ${token}` }, body: JSON.stringify({ query: 'query PersonalOverview($year: Int!) { personalOverview(year: $year, limit: 100) { year totalTrips completedTrips upcomingTrips destinationCount travelDays spent { currency amount } trips { id name destination startDate endDate status completed destinationCount spent currency } } }', variables: { year } }) })
  const body = await response.json().catch(() => ({})); if (!response.ok || body.errors?.length) throw new Error(body.errors?.[0]?.message ?? body.message ?? 'Không tải được tổng quan GraphQL'); return body.data.personalOverview as PersonalOverviewData
}
export const getTripActivityFeed = (token: string, tripId: string, limit = 30) => request<TripActivityItem[]>(`/trips/${tripId}/activity-feed?limit=${limit}`, {}, token)
export const discoverDestinations = (token: string, filters: { q?: string; city?: string; country?: string; category?: string } = {}) => request<Destination[]>(`/destinations?${new URLSearchParams(Object.entries(filters).filter(([, value]) => value).map(([key, value]) => [key, value!]))}`, {}, token)
export const getFavoriteDestinations = (token: string) => request<Destination[]>('/destinations/favorites', {}, token)
export const setDestinationFavorite = (token: string, destinationId: string, favorite: boolean) => request<void>(`/destinations/${destinationId}/favorite`, { method: favorite ? 'POST' : 'DELETE' }, token)
export const addDestinationToTrip = (token: string, tripId: string, destinationId: string) => request<{ id: string; tripId: string; destinationId: string; name: string }>(`/trips/${tripId}/destinations/${destinationId}`, { method: 'POST' }, token)
export const searchDestinations = (token: string | undefined, filters: { q?: string; city?: string; ward?: string; country?: string; category?: string; tag?: string; dish?: string; latitude?: number; longitude?: number; radiusKm?: number; north?: number; south?: number; east?: number; west?: number; page?: number; size?: number } = {}) => {
  const params = new URLSearchParams(Object.entries(filters).filter(([, value]) => value !== undefined && value !== '').map(([key, value]) => [key, String(value)]))
  return request<DestinationSearchPage>(`/discovery/destinations/search?${params}`, {}, token)
}
export const suggestDestinations = (token: string | undefined, q: string) => request<Destination[]>(`/discovery/destinations/suggest?${new URLSearchParams({ q })}`, {}, token)
export async function getMyDestinationReview(token: string, destinationId: string) {
  const response = await fetch(`${API}/destinations/${destinationId}/reviews/me`, { headers: { Authorization: `Bearer ${token}` } })
  if (response.status === 404) return null
  const body = await response.json().catch(() => ({}))
  if (!response.ok) throw new Error(body.message ?? 'Không tải được review')
  return body as DestinationReview
}
export const listDestinationReviews = (destinationId: string, page = 0, size = 5) => request<PublicDestinationReviewPage>(`/discovery/destinations/${destinationId}/reviews?${new URLSearchParams({ page: String(page), size: String(size) })}`)
export async function submitDestinationReview(token: string, destinationId: string, content: string, files: File[]) {
  const form = new FormData(); form.append('content', content); files.forEach(file => form.append('file', file))
  const response = await fetch(`${API}/destinations/${destinationId}/reviews`, { method: 'POST', headers: { Authorization: `Bearer ${token}` }, body: form })
  const body = await response.json().catch(() => ({}))
  if (!response.ok) throw new Error(body.message ?? 'Không gửi được review')
  return body as RewardResult
}
export async function loadReviewPhoto(contentUrl: string, token?: string) {
  const response = await fetch(`${API}${contentUrl.replace('/api/v1', '')}`, { headers: token ? { Authorization: `Bearer ${token}` } : {} })
  if (!response.ok) throw new Error('Không tải được ảnh review')
  return URL.createObjectURL(await response.blob())
}
export const getRewards = (token: string) => request<RewardsMe>('/rewards/me', {}, token)
export const purchaseReward = (token: string, itemId: string) => request<RewardsMe>(`/rewards/shop/${itemId}/purchase`, { method: 'POST' }, token)
export const equipRewards = (token: string, data: { avatar: string; theme: string; badge: string | null; frame: string | null }) => request<RewardsMe>('/rewards/equip', { method: 'PATCH', body: JSON.stringify(data) }, token)
