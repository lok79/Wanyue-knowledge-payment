import { request } from './http'
import type {
  CertificateItem,
  CertificateListResponse,
  CourseProgressResponse,
  LearningPlanOverview,
  LearningPlanSettingsPayload,
  LearnCourseLessonsResponse,
  LearnLessonAiAssetResponse,
  LearnLessonDetail,
  LearnLessonPlayAuthResponse,
  LearnProgressReportPayload,
  LearnProgressReportResponse,
  MyCourseListResponse,
} from '@/types/api'

export function getMyCourses() {
  return request<MyCourseListResponse>('/api/learn/v1/my-courses')
}

export function getLearnCourseLessons(courseId: number) {
  return request<LearnCourseLessonsResponse>(`/api/learn/v1/course/${courseId}/lessons`)
}

export function getLearnLessonDetail(lessonId: number) {
  return request<LearnLessonDetail>(`/api/learn/v1/lesson/${lessonId}`)
}

export function getLearnLessonPlayAuth(lessonId: number) {
  return request<LearnLessonPlayAuthResponse>(`/api/learn/v1/lesson/${lessonId}/play-auth`)
}

export function getLearnLessonAiAsset(lessonId: number) {
  return request<LearnLessonAiAssetResponse>(`/api/learn/v1/lesson/${lessonId}/ai-asset`)
}

export function reportLearningProgress(payload: LearnProgressReportPayload) {
  return request<LearnProgressReportResponse>('/api/learn/v1/progress/report', {
    method: 'POST',
    data: payload,
  })
}

export function getLearnCourseProgress(courseId: number) {
  return request<CourseProgressResponse>(`/api/learn/v1/progress/${courseId}`)
}

export function getCertificates() {
  return request<CertificateListResponse>('/api/learn/v1/certificates')
}

export function getCertificate(id: number) {
  return request<CertificateItem>(`/api/learn/v1/certificate/${id}`)
}

export function getLearningPlan() {
  return request<LearningPlanOverview>('/api/learn/v1/plan')
}

export function updateLearningPlanSettings(payload: LearningPlanSettingsPayload) {
  return request<LearningPlanOverview>('/api/learn/v1/plan/settings', {
    method: 'PUT',
    data: payload,
  })
}

export function getLearningQueueStatus(courseId: number) {
  return request<{ active: boolean }>(`/api/learn/v1/plan/queue/${courseId}/status`)
}

export function addLearningQueueCourse(courseId: number) {
  return request<{ active: boolean }>(`/api/learn/v1/plan/queue/${courseId}`, {
    method: 'POST',
  })
}

export function removeLearningQueueCourse(courseId: number) {
  return request<{ active: boolean }>(`/api/learn/v1/plan/queue/${courseId}`, {
    method: 'DELETE',
  })
}

export function pinLearningQueueCourse(courseId: number) {
  return request<{ success: boolean }>(`/api/learn/v1/plan/queue/${courseId}/pin`, {
    method: 'POST',
  })
}
