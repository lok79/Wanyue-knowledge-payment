import { request } from './http'
import type { TeacherDiscoveryResponse, TeacherShowcaseResponse } from '@/types/api'

export function getTeacherShowcase(teacherId: number) {
  return request<TeacherShowcaseResponse>(`/api/teacher/v1/showcase/${teacherId}`)
}

export function getTeacherDiscovery() {
  return request<TeacherDiscoveryResponse>('/api/teacher/v1/discovery')
}
