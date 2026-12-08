import { get, post, put } from '@/utils/request'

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

export interface AdminUser {
  id: number
  username: string
  realName?: string
  email?: string
  phone?: string
  role: string
  grade?: string
  major?: string
  className?: string
  department?: string
  title?: string
  status: number
  lastLoginTime?: string
  createdAt?: string
}

export interface UserQuery {
  pageNum: number
  pageSize: number
  keyword?: string
  role?: string
  status?: number
}

export interface CreateUserPayload {
  username: string
  password: string
  realName: string
  role: string
  email?: string
  phone?: string
  grade?: string
  major?: string
  className?: string
  department?: string
  title?: string
}

export interface XiaozhiSession {
  id: number
  title: string
  mode: string
  status: string
  createdAt?: string
  startedAt?: string
  endedAt?: string
  errorMessage?: string
}

export interface XiaozhiEvent {
  id: number
  seq: number
  type: string
  payloadJson: string
  createdAt?: string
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
  getErrorDetail: (id: number) => get<AdminErrorItem>(`/admin/errors/${id}`),
  getUsers: (params: UserQuery) => get<PageResult<AdminUser>>('/admin/users', params),
  createUser: (data: CreateUserPayload) => post<number>('/admin/users', data),
  changeRole: (id: number, role: string) => put<void>(`/admin/users/${id}/role`, { role }),
  changeStatus: (id: number, status: number) => put<void>(`/admin/users/${id}/status`, { status }),
  resetPassword: (id: number, newPassword: string) => put<void>(`/admin/users/${id}/password`, { newPassword }),
  createXiaozhiSession: (title?: string) => post<{ sessionId: number }>('/admin/xiaozhi/sessions', { title }),
  getXiaozhiSessions: () => get<XiaozhiSession[]>('/admin/xiaozhi/sessions'),
  getXiaozhiEvents: (id: number, after = 0) => get<XiaozhiEvent[]>(`/admin/xiaozhi/sessions/${id}/events`, { after }),
  getXiaozhiDrafts: () => get<Array<{ id: number; title: string; sourceUrl: string; confidence: number; createdAt: string }>>('/admin/xiaozhi/drafts'),
  sendXiaozhiMessage: (id: number, text: string) => post<void>(`/admin/xiaozhi/sessions/${id}/messages`, { text }),
  cancelXiaozhiSession: (id: number) => post<void>(`/admin/xiaozhi/sessions/${id}/cancel`)
}
