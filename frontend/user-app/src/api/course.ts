import { request } from './http'
import { withQueryString } from '@/utils/url'
import type {
  CourseDetail,
  CourseHomeResponse,
  CourseLessonCatalogResponse,
  CourseListResponse,
} from '@/types/api'

interface CourseListParams {
  categoryId?: number
  contentType?: 'ALL' | 'TEXT' | 'VIDEO' | 'AUDIO'
  keyword?: string
  sort?: 'new' | 'hot' | 'priceAsc' | 'priceDesc' | 'free'
  page?: number
  pageSize?: number
}

export function getCourseHome() {
  return request<CourseHomeResponse>('/api/course/v1/home')
}

export function getCourseList(params: CourseListParams = {}) {
  return request<CourseListResponse>(withQueryString('/api/course/v1/list', {
    categoryId: params.categoryId,
    contentType: params.contentType && params.contentType !== 'ALL' ? params.contentType : undefined,
    keyword: params.keyword,
    sort: params.sort,
    page: params.page || 1,
    pageSize: params.pageSize || 10,
  }))
}

export function getCourseDetail(courseId: number) {
  return request<CourseDetail>(`/api/course/v1/${courseId}`)
}

export function getTeacherCourseList(teacherId: number, excludeCourseId?: number, page = 1, pageSize = 4) {
  return request<CourseListResponse>(withQueryString(`/api/course/v1/teacher/${teacherId}/courses`, {
    excludeCourseId,
    page,
    pageSize,
  }))
}

export function getCourseLessons(courseId: number) {
  return request<CourseLessonCatalogResponse>(`/api/course/v1/${courseId}/lessons`)
}

export function getCourseTrialLessons(courseId: number) {
  return request<CourseLessonCatalogResponse>(`/api/course/v1/${courseId}/trial-lessons`)
}
