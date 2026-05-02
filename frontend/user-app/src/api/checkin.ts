import { request } from './http'
import type { CheckinStatus, CalendarResponse } from '@/types/api'

export function getCheckinStatus() {
  return request<CheckinStatus>('/api/checkin/v1/status')
}

export function getCheckinCalendar() {
  return request<CalendarResponse>('/api/checkin/v1/calendar')
}
