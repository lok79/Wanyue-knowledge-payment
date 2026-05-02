import { request } from './http'
import { withQueryString } from '@/utils/url'
import type { NoteItem, NoteListResponse } from '@/types/api'

export function createNote(data: {
  lessonId: number
  courseId: number
  timestampSec: number
  content: string
  isPublic: boolean
}) {
  return request<NoteItem>('/api/note/v1/create', {
    method: 'POST',
    data,
  })
}

export function updateNote(noteId: number, data: {
  content?: string
  isPublic?: boolean
}) {
  return request<NoteItem>(`/api/note/v1/${noteId}`, {
    method: 'PUT',
    data,
  })
}

export function deleteNote(noteId: number) {
  return request<void>(`/api/note/v1/${noteId}`, {
    method: 'DELETE',
  })
}

export function getMyNotesByLesson(lessonId: number) {
  return request<NoteListResponse>(withQueryString('/api/note/v1/my-lesson', { lessonId }))
}

export function getMyNotesByCourse(courseId: number, page = 1, pageSize = 20) {
  return request<NoteListResponse>(withQueryString('/api/note/v1/my-course', { courseId, page, pageSize }))
}

export function getPublicNotesByLesson(lessonId: number, page = 1, pageSize = 10) {
  return request<NoteListResponse>(withQueryString('/api/note/v1/public-lesson', { lessonId, page, pageSize }))
}
