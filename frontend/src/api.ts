const API = import.meta.env.VITE_API_URL ?? 'http://localhost:8080/api/v1'
export type User = { id: string; email: string; displayName: string; country: string | null; bio: string | null }
export type AuthResult = { token: string; tokenType: string; user: User }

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
