import { request } from './http'
import type {
  LiveChatMessagePageResponse,
  LiveChatMessage,
  LiveChatNotice,
  LiveChatSendPayload,
  LiveMockChatItem,
  LiveMockReplay,
  LiveReservationResponse,
  LiveRoom,
  LiveSquarePageResponse,
} from '@/types/api'

export function getLiveSquare(page = 1, pageSize = 20) {
  return request<LiveSquarePageResponse>(`/api/live/v1/square?page=${page}&pageSize=${pageSize}`)
}

export function getLiveRoom(roomId: number) {
  return request<LiveRoom>(`/api/live/v1/room/${roomId}`)
}

export function getLiveCourseEntryRoom(courseId: number) {
  return request<LiveRoom | null>(`/api/live/v1/course/${courseId}/entry-room`)
}

export function getLiveMockChat(roomId: number) {
  return request<LiveMockChatItem[]>(`/api/live/v1/room/${roomId}/mock-chat`)
}

export function getLiveMockReplay(roomId: number) {
  return request<LiveMockReplay>(`/api/live/v1/room/${roomId}/mock-replay`)
}

export function reserveLiveRoom(roomId: number) {
  return request<LiveReservationResponse>(`/api/live/v1/room/${roomId}/reserve`, {
    method: 'POST',
  })
}

export function getLiveChatMessages(roomId: number, beforeId = 0, limit = 50) {
  return request<LiveChatMessagePageResponse>(`/api/live/v1/room/${roomId}/chat/messages?beforeId=${beforeId}&limit=${limit}`)
}

export function sendLiveChatMessage(roomId: number, payload: LiveChatSendPayload) {
  return request<LiveChatMessage>(`/api/live/v1/room/${roomId}/chat/messages`, {
    method: 'POST',
    data: payload,
  })
}

export function getLiveChatNotice(roomId: number) {
  return request<LiveChatNotice>(`/api/live/v1/room/${roomId}/chat/notice`)
}
