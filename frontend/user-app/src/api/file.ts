import { request } from './http'
import type { OssPolicyRequest, OssPolicyResponse } from '@/types/api'

export function createOssPolicy(payload: OssPolicyRequest) {
  return request<OssPolicyResponse>('/api/file/v1/oss/policy', {
    method: 'POST',
    data: payload,
  })
}
