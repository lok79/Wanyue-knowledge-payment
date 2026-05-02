import type { Profile } from '@/types/api'

export const ONBOARDING_PAGE_PATH = '/pages/onboarding/profile'

export function needsProfileOnboarding(profile: Profile | null | undefined) {
  return Boolean(profile && !profile.onboardingCompleted)
}

export function buildOnboardingUrl(redirectUrl?: string) {
  const fallback = normalizeOnboardingRedirect(redirectUrl)
  if (!fallback) {
    return ONBOARDING_PAGE_PATH
  }
  return `${ONBOARDING_PAGE_PATH}?redirect=${encodeURIComponent(fallback)}`
}

export function normalizeOnboardingRedirect(value?: string | null) {
  const target = (value || '').trim()
  if (!target || !target.startsWith('/pages/')) {
    return ''
  }
  if (target.startsWith(ONBOARDING_PAGE_PATH)) {
    return ''
  }
  return target
}

