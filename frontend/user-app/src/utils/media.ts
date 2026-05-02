import { joinApiUrl, resolveApiBaseUrl } from '@/utils/url'

export type MediaFallback = 'image' | 'avatar' | 'none'

const API_BASE = resolveApiBaseUrl()
const IMAGE_PLACEHOLDER = '/static/placeholders/course-cover.svg'
const AVATAR_PLACEHOLDER = '/static/placeholders/avatar.svg'

function pickFallback(fallback: MediaFallback) {
  if (fallback === 'avatar') {
    return AVATAR_PLACEHOLDER
  }
  if (fallback === 'none') {
    return ''
  }
  return IMAGE_PLACEHOLDER
}

function isAbsoluteUrl(value: string) {
  return /^(?:https?:)?\/\//i.test(value)
}

function isLocalFileUrl(value: string) {
  return /^(?:data:|blob:|file:)/i.test(value)
}

export function resolveImageUrl(src?: string | null, fallback: MediaFallback = 'image') {
  const value = (src || '').trim()
  const fallbackUrl = pickFallback(fallback)

  if (!value) {
    return fallbackUrl
  }

  if (isLocalFileUrl(value)) {
    return value
  }

  if (value.startsWith('/static/')) {
    return value
  }

  if (value.startsWith('static/')) {
    return `/${value}`
  }

  if (value.startsWith('//')) {
    return `https:${value}`
  }

  if (isAbsoluteUrl(value)) {
    return value
  }

  if (value.startsWith('/')) {
    return API_BASE ? joinApiUrl(API_BASE, value) : value
  }

  if (API_BASE) {
    return joinApiUrl(API_BASE, value)
  }

  return value
}
