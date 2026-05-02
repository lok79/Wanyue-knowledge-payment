import { request } from './http'
import type {
  AiAvatarGeneratePayload,
  AiAvatarGenerateResponse,
  AiAvatarPolicy,
  AiAvatarPromptPreview,
  Profile,
  TeacherAccessCheck,
  TeacherAuthApplyPayload,
  TeacherAuthAuditPayload,
  TeacherAuthPendingPage,
  TeacherAuthStatus,
} from '@/types/api'

export type UpdateProfilePayload = Pick<Profile, 'nickname' | 'avatar' | 'gender' | 'province' | 'city' | 'district' | 'addressDetail' | 'profileTags' | 'customTags'> & {
  birthDate?: string | null
  onboardingCompleted?: boolean
}

export function getProfile() {
  return request<Profile>('/api/user/v1/profile')
}

export function updateProfile(payload: UpdateProfilePayload) {
  return request<Profile>('/api/user/v1/profile', {
    method: 'PUT',
    data: payload,
  })
}

export function getTeacherAuthStatus() {
  return request<TeacherAuthStatus>('/api/user/v1/teacher-auth/status')
}

export function applyTeacherAuth(payload: TeacherAuthApplyPayload) {
  return request<TeacherAuthStatus>('/api/user/v1/teacher-auth/apply', {
    method: 'POST',
    data: payload,
  })
}

export function getTeacherAuthPending(page = 1, pageSize = 10) {
  return request<TeacherAuthPendingPage>(`/api/admin/v1/teacher-auth/pending?page=${page}&pageSize=${pageSize}`)
}

export function auditTeacherAuth(id: number, payload: TeacherAuthAuditPayload) {
  return request<TeacherAuthStatus>(`/api/admin/v1/teacher-auth/${id}/audit`, {
    method: 'POST',
    data: payload,
  })
}

export function getTeacherAccessCheck() {
  return request<TeacherAccessCheck>('/api/teacher/v1/access-check')
}

export function getAiAvatarPolicy() {
  return request<AiAvatarPolicy>('/api/user/v1/ai-avatar/policy')
}

export function generateAiAvatar(payload: AiAvatarGeneratePayload = {}) {
  return request<AiAvatarGenerateResponse>('/api/user/v1/ai-avatar/generate', {
    method: 'POST',
    data: payload,
  })
}

export function previewAiAvatarPrompt(payload: AiAvatarGeneratePayload = {}) {
  return request<AiAvatarPromptPreview>('/api/user/v1/ai-avatar/preview', {
    method: 'POST',
    data: payload,
  })
}
