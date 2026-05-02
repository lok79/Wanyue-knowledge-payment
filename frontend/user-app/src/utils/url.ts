type QueryPrimitive = string | number | boolean | null | undefined
type QueryValue = QueryPrimitive | QueryPrimitive[]

const DEFAULT_MP_API_BASE_URL = 'http://127.0.0.1:8080'

function normalizeBaseUrl(value: string) {
  return value.trim().replace(/\/+$/, '')
}

function appendQueryPair(search: string[], key: string, value: string | number | boolean) {
  search.push(`${encodeURIComponent(key)}=${encodeURIComponent(String(value))}`)
}

export function buildQueryString(params: Record<string, QueryValue>) {
  const search: string[] = []
  Object.entries(params).forEach(([key, value]) => {
    if (Array.isArray(value)) {
      value.forEach((item) => {
        if (item === undefined || item === null || item === '') {
          return
        }
        appendQueryPair(search, key, item)
      })
      return
    }
    if (value === undefined || value === null || value === '') {
      return
    }
    appendQueryPair(search, key, value)
  })
  return search.join('&')
}

export function withQueryString(path: string, params: Record<string, QueryValue>) {
  const search = buildQueryString(params)
  if (!search) {
    return path
  }
  return `${path}${path.includes('?') ? '&' : '?'}${search}`
}

export function resolveApiBaseUrl() {
  const configured = import.meta.env.VITE_API_BASE_URL
  if (typeof configured === 'string' && configured.trim()) {
    return normalizeBaseUrl(configured)
  }

  // #ifdef H5
  return ''
  // #endif

  return DEFAULT_MP_API_BASE_URL
}

export function joinApiUrl(baseUrl: string, path: string) {
  if (!baseUrl) {
    return path
  }
  return `${normalizeBaseUrl(baseUrl)}${path.startsWith('/') ? path : `/${path}`}`
}

export function isLocalApiBaseUrl(baseUrl: string) {
  return /^https?:\/\/(?:localhost|127(?:\.\d{1,3}){3})(?::\d+)?$/i.test(normalizeBaseUrl(baseUrl))
}
