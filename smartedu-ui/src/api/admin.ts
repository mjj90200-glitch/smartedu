import { get } from '@/utils/request'

export interface AdminTrendPoint {
  date: string
  newUsers: number
  submissions: number
}

export interface AdminErrorItem {
  id: number
  occurredAt: string
  method?: string
  path?: string
  status?: number
  exceptionClass?: string
  message?: string
  userId?: number
  stackTrace?: string
}

export interface AdminOverview {
  userStats: {
    total: number
    enabledCount: number
    disabledCount: number
    studentCount: number
    teacherCount: number
    adminCount: number
    newToday: number
  }
  homeworkStats: {
    total: number
    published: number
    pendingGrading: number
  }
  videoStats: {
    pending: number
    approved: number
  }
  newsStats: {
    total: number
    today: number
  }
  trend: AdminTrendPoint[]
  recentErrors: AdminErrorItem[]
}

export interface PageResult<T> {
  list: T[]
  total: number
  pageNum: number
  pageSize: number
}

export interface ErrorQuery {
  pageNum: number
  pageSize: number
  path?: string
  from?: string
  to?: string
}

export const adminApi = {
  getOverview: () => get<AdminOverview>('/admin/overview'),
  getErrors: (params: ErrorQuery) => get<PageResult<AdminErrorItem>>('/admin/errors', params),
  getErrorDetail: (id: number) => get<AdminErrorItem>(`/admin/errors/${id}`)
}
