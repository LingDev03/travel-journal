const API = import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api/v1'
export type User = { id: string; email: string; displayName: string; country: string | null; bio: string | null }
export type AuthResult = { token: string; tokenType: string; user: User }
export type Trip = { id: string; ownerId: string; name: string; description: string | null; destination: string; startDate: string; endDate: string; tripType: 'PERSONAL' | 'GROUP'; visibility: 'PRIVATE' | 'SHARED'; status: string; budget: number | null; currency: string }
export type TripMember = { id: string; userId: string; email: string; displayName: string; role: 'OWNER' | 'ADMIN' | 'MEMBER'; status: string }
export type Invitation = { tripId: string; email: string; role: string; token: string; acceptUrl: string; expiresAt: string }
export type Location = { id: string; name: string; address: string | null; latitude: number; longitude: number; category: string }
export type Activity = { id: string; dayId: string; locationId: string | null; title: string; description: string | null; startTime: string | null; endTime: string | null; category: string; estimatedCost: number | null; notes: string | null; sortOrder: number; location: Location | null; timeConflict: boolean }
export type ItineraryDay = { id: string; date: string; title: string | null; description: string | null; sortOrder: number; activities: Activity[] }

async function request<T>(path: string, options: RequestInit = {}, token?: string): Promise<T> {
  const response = await fetch(`${API}${path}`, { ...options, headers: { 'Content-Type': 'application/json', ...(token ? { Authorization: `Bearer ${token}` } : {}), ...options.headers } })
  const body = await response.json().catch(() => ({}))
  if (!response.ok) throw new Error(body.message ?? 'Không thể kết nối máy chủ')
  return body as T
}

export const register = (data: { email: string; password: string; displayName: string }) => request<AuthResult>('/auth/register', { method: 'POST', body: JSON.stringify(data) })
export const login = (data: { email: string; password: string }) => request<AuthResult>('/auth/login', { method: 'POST', body: JSON.stringify(data) })
export const getProfile = (token: string) => request<User>('/users/me', {}, token)
export const updateProfile = (token: string, data: Pick<User, 'displayName' | 'country' | 'bio'>) => request<User>('/users/me', { method: 'PATCH', body: JSON.stringify(data) }, token)
export const listTrips = (token: string) => request<Trip[]>('/trips', {}, token)
export const createTrip = (token: string, data: { name: string; destination: string; description?: string; startDate: string; endDate: string; tripType: Trip['tripType']; visibility: Trip['visibility']; budget?: number | null; currency: string }) => request<Trip>('/trips', { method: 'POST', body: JSON.stringify(data) }, token)
export const getMembers = (token: string, tripId: string) => request<TripMember[]>(`/trips/${tripId}/members`, {}, token)
export const inviteMember = (token: string, tripId: string, email: string, role: 'ADMIN' | 'MEMBER' = 'MEMBER') => request<Invitation>(`/trips/${tripId}/invitations`, { method: 'POST', body: JSON.stringify({ email, role }) }, token)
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
