// Les résultats ML sont coûteux : on les garde 60 s et on les oublie dès qu'une donnée change.
const mlCache = new Map()

export function cachedApi(path, params) {
  const key = `${path}?${new URLSearchParams(params)}`
  const hit = mlCache.get(key)
  if (hit && Date.now() - hit.time < 60000) return hit.promise
  const promise = api(path, { params })
  mlCache.set(key, { time: Date.now(), promise })
  promise.catch(() => mlCache.delete(key))
  return promise
}

export const clearCache = () => mlCache.clear()

export const session = {
  get: () => JSON.parse(localStorage.getItem('session') || 'null'),
  set: (s) => { clearCache(); localStorage.setItem('session', JSON.stringify(s)) },
  clear: () => { clearCache(); localStorage.removeItem('session') },
}

export async function api(path, { method = 'GET', body, params } = {}) {
  const query = new URLSearchParams(Object.entries(params || {}).filter(([, v]) => v !== '' && v != null))
  const headers = {}
  const token = session.get()?.token
  if (token) headers.Authorization = `Bearer ${token}`
  if (body && !(body instanceof FormData)) {
    headers['Content-Type'] = 'application/json'
    body = JSON.stringify(body)
  }
  const res = await fetch(`/api${path}${query.size ? `?${query}` : ''}`, { method, headers, body })
  if (res.status === 401 && token) {
    session.clear()
    window.location.reload()
  }
  if (method !== 'GET' && res.ok) clearCache()
  if (res.status === 204) return null
  const data = await res.json().catch(() => null)
  if (!res.ok) throw new Error(data?.message || `Erreur ${res.status}`)
  return data
}

export const fmt = (v, digits = 0) =>
  v == null ? '—' : Number(v).toLocaleString('fr-FR', { maximumFractionDigits: digits })
