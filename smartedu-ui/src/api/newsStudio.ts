import { del, get, post, put } from '@/utils/request'

export interface StudioNews {
  id: number
  title: string
  summary: string
  template: string
  status: number
  isRecommended: number
  recommendOrder: number
  imageUrl: string
  sourceUrl: string
  sourceName?: string
  confidence?: number
  failReason?: string
  publishTime?: string
}

export interface StudioStats {
  published: number
  pending: number
  failed: number
  recommended: number
}

export interface FetchItem {
  url: string
  title: string
  status: 'queued' | 'running' | 'published' | 'failed' | 'cancelled'
  newsId?: number
  error?: string
}

export interface FetchJob {
  id: string
  status: 'running' | 'done' | 'cancelled'
  items: FetchItem[]
  done: number
}

export interface NewsPreference {
  id: number
  topic: string
  weight: number
  note?: string
  updatedAt?: string
}

export interface AutoFetchStatus {
  enabled: boolean
  cron: string
  lastRun?: string
  lastJobId?: string
}

export interface StudioPreview {
  id: number
  title: string
  summary: string
  template: string
  html: string
  coverUrl: string
}

export const newsStudioApi = {
  list: (params: { pageNum: number; pageSize: number; status?: number; keyword?: string }) =>
    get<{ list: StudioNews[]; total: number }>('/admin/news/list', params),
  stats: () => get<StudioStats>('/admin/news/stats'),
  preview: (id: number) => get<StudioPreview>(`/admin/news/${id}/preview`),
  edit: (id: number, data: { title: string; summary: string; html?: string; template?: string }) =>
    put<void>(`/admin/news/${id}`, data),
  recommend: (id: number, recommended: boolean, order?: number) =>
    put<void>(`/admin/news/${id}/recommend`, { recommended, order }),
  publish: (id: number) => post<void>(`/admin/news/${id}/publish`),
  moveRecommend: (id: number, delta: number) =>
    post<void>(`/admin/news/${id}/recommend/move`, { delta }),
  archive: (id: number) => post<void>(`/admin/news/${id}/archive`),
  remove: (id: number) => del<void>(`/admin/news/${id}`),
  batch: (action: 'publish' | 'archive' | 'delete', ids: number[]) =>
    post<{ success: number; skipped: number }>('/admin/news/batch', { action, ids }),
  recommended: () => get<StudioNews[]>('/admin/news/recommended'),
  retry: (id: number) => post<{ sessionId: number }>(`/admin/news/${id}/retry`),
  fetch: (topic?: string, limit?: number) =>
    post<{ jobId: string }>('/admin/news/ai/fetch', { topic, limit }),
  fetchJob: (id: string) => get<FetchJob>(`/admin/news/fetch-jobs/${id}`),
  preferences: () => get<NewsPreference[]>('/admin/news/preferences'),
  savePreference: (data: { topic: string; weight?: number; note?: string }) =>
    post<NewsPreference>('/admin/news/preferences', data),
  deletePreference: (id: number) => del<void>(`/admin/news/preferences/${id}`),
  autoFetchStatus: () => get<AutoFetchStatus>('/admin/news/auto-fetch'),
  runAutoFetch: (limit = 10) => post<{ jobId: string }>('/admin/news/auto-fetch/run', { limit }),
  cancelFetchJob: (id: string) => post<void>(`/admin/news/fetch-jobs/${id}/cancel`),
  chat: (text: string) => post<{ sessionId: number }>('/admin/news/ai/chat', { text }),
  cancelSession: (sessionId: number) => post<void>(`/admin/xiaozhi/sessions/${sessionId}/cancel`),
  events: (sessionId: number, after = 0) =>
    get<Array<{ seq: number; type: string; payloadJson: string }>>(
      `/admin/xiaozhi/sessions/${sessionId}/events`, { after })
}
