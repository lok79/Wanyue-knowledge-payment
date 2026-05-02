import { request } from './http'
import { withQueryString } from '@/utils/url'
import type {
  FavoriteListResponse,
  FeedbackCreatePayload,
  FeedbackCreateResponse,
  MessageListResponse,
  MyReviewStatus,
  NewsDetailResponse,
  NewsListResponse,
  ReportCreatePayload,
  ReportCreateResponse,
  ReportItem,
  ReportListResponse,
  ReviewCreateRequest,
  ReviewItem,
  ReviewListResponse,
  ToggleResponse,
} from '@/types/api'

export function toggleFavorite(courseId: number) {
  return request<ToggleResponse>('/api/favorite/v1/toggle', {
    method: 'POST',
    data: { courseId },
  })
}

export function getFavoriteList(params: { page?: number; pageSize?: number } = {}) {
  return request<FavoriteListResponse>(withQueryString('/api/favorite/v1/list', {
    page: params.page || 1,
    pageSize: params.pageSize || 10,
  }))
}

export function getFavoriteStatus(courseId: number) {
  return request<ToggleResponse>(withQueryString('/api/favorite/v1/status', {
    courseId,
  }))
}

export function toggleFollow(targetUserId: number) {
  return request<ToggleResponse>('/api/follow/v1/toggle', {
    method: 'POST',
    data: { targetUserId },
  })
}

export function getFollowStatus(targetUserId: number) {
  return request<ToggleResponse>(withQueryString('/api/follow/v1/status', {
    targetUserId,
  }))
}

export function getMessageList(params: { page?: number; pageSize?: number } = {}) {
  return request<MessageListResponse>(withQueryString('/api/message/v1/list', {
    page: params.page || 1,
    pageSize: params.pageSize || 20,
  }))
}

export function markMessagesRead(messageIds: number[]) {
  return request<{ success: boolean }>('/api/message/v1/read', {
    method: 'POST',
    data: { messageIds, all: false },
  })
}

export function markAllMessagesRead() {
  return request<{ success: boolean }>('/api/message/v1/read', {
    method: 'POST',
    data: { messageIds: [], all: true },
  })
}

export function getNewsList(params: { keyword?: string; page?: number; pageSize?: number } = {}) {
  return request<NewsListResponse>(withQueryString('/api/news/v1/list', {
    keyword: params.keyword,
    page: params.page || 1,
    pageSize: params.pageSize || 10,
  }), {
    auth: false,
  })
}

export function getNewsDetail(id: number) {
  return request<NewsDetailResponse>(`/api/news/v1/${id}`, {
    auth: false,
  })
}

export function createFeedback(payload: FeedbackCreatePayload) {
  return request<FeedbackCreateResponse>('/api/feedback/v1/create', {
    method: 'POST',
    data: payload,
  })
}

export function createReport(payload: ReportCreatePayload) {
  return request<ReportCreateResponse>('/api/report/v1/create', {
    method: 'POST',
    data: payload,
  })
}

export function getMyReports(params: { page?: number; pageSize?: number } = {}) {
  return request<ReportListResponse>(withQueryString('/api/report/v1/mine', {
    page: params.page || 1,
    pageSize: params.pageSize || 20,
  }))
}

export function getMyReportDetail(id: number) {
  return request<ReportItem>(`/api/report/v1/${id}`)
}

export function createReview(data: ReviewCreateRequest) {
  return request<ReviewItem>('/api/review/v1/create', {
    method: 'POST',
    data,
  })
}

export function getMyReviewStatus(courseId: number) {
  return request<MyReviewStatus>(withQueryString('/api/review/v1/my-status', { courseId }))
}

export function getReviewList(courseId: number, page = 1, pageSize = 10) {
  return request<ReviewListResponse>(withQueryString('/api/review/v1/list', {
    courseId,
    page,
    pageSize,
  }), { auth: false })
}
