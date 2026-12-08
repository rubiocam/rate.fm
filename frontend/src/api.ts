// Types mirror the backend's JSON responses (see backend/rate_fm .../AlbumDtos.java, AuthDtos.java)

export type User = {
  id: number
  username: string
  displayName: string
  email: string | null
  providers: string[]
}

export type AuthResponse = { token: string; user: User }

export type AlbumSearchResult = {
  releaseGroupMbid: string
  title: string
  artistCredit: string
  primaryType: string | null
  releaseDate: string | null
  coverUrl: string
}

export type Track = {
  id: number
  discNumber: number
  position: number
  title: string
  lengthMs: number | null
  averageScore: number | null
  ratingCount: number
  myScore: number | null
}

export type AlbumDetail = {
  id: number
  releaseGroupMbid: string
  title: string
  artistCredit: string
  primaryType: string | null
  releaseDate: string | null
  coverUrl: string
  tracks: Track[]
  averageScore: number | null
  myScore: number | null
  myRatedCount: number
}

export type MyAlbumSummary = {
  releaseGroupMbid: string
  title: string
  artistCredit: string
  myAverage: number
  ratedTracks: number
  totalTracks: number
  lastRatedAt: string
}

const TOKEN_KEY = 'ratefm.token'

export const tokenStore = {
  get: () => localStorage.getItem(TOKEN_KEY),
  set: (token: string) => localStorage.setItem(TOKEN_KEY, token),
  clear: () => localStorage.removeItem(TOKEN_KEY),
}

export class ApiError extends Error {
  status: number
  constructor(status: number, message: string) {
    super(message)
    this.status = status
  }
}

async function request<T>(method: string, path: string, body?: unknown): Promise<T> {
  const headers: Record<string, string> = {}
  const token = tokenStore.get()
  if (token) headers.Authorization = `Bearer ${token}`
  if (body !== undefined) headers['Content-Type'] = 'application/json'

  const res = await fetch(`/api${path}`, {
    method,
    headers,
    body: body === undefined ? undefined : JSON.stringify(body),
  })

  if (res.status === 401 && token) {
    // Token expired or invalid: forget it so the user can log in again
    tokenStore.clear()
    window.dispatchEvent(new Event('ratefm:logged-out'))
  }
  if (!res.ok) {
    let message = `${res.status} ${res.statusText}`
    try {
      const problem = await res.json()
      message = problem.detail ?? problem.title ?? message
    } catch {
      // response had no JSON body
    }
    throw new ApiError(res.status, message)
  }
  if (res.status === 204) return undefined as T
  return res.json() as Promise<T>
}

export const api = {
  register: (email: string, password: string, username: string) =>
    request<AuthResponse>('POST', '/auth/register', { email, password, username }),
  login: (email: string, password: string) =>
    request<AuthResponse>('POST', '/auth/login', { email, password }),
  me: () => request<User>('GET', '/auth/me'),

  search: (q: string, artist: string) => {
    const params = new URLSearchParams({ q })
    if (artist) params.set('artist', artist)
    return request<AlbumSearchResult[]>('GET', `/albums/search?${params}`)
  },
  album: (releaseGroupMbid: string) => request<AlbumDetail>('GET', `/albums/${releaseGroupMbid}`),

  rate: (trackId: number, score: number) =>
    request<{ trackId: number; score: number }>('PUT', `/tracks/${trackId}/rating`, { score }),
  unrate: (trackId: number) => request<void>('DELETE', `/tracks/${trackId}/rating`),
  myAlbums: () => request<MyAlbumSummary[]>('GET', '/me/albums'),
}

/** Backend scores are 1..10; show them out of 10 with one decimal. */
export function formatScore(score: number | null | undefined): string {
  return score == null ? '–' : `${Number.isInteger(score) ? score : score.toFixed(1)}/10`
}

export function formatLength(ms: number | null): string {
  if (ms == null) return ''
  const total = Math.round(ms / 1000)
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, '0')}`
}
