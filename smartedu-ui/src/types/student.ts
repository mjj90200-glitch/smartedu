// 学生端相关类型定义

export interface LearningDashboardData {
  startDate: string
  endDate: string
  selectedDate: string
  summary: LearningDashboardSummary
  heatmapDays: LearningHeatmapDay[]
  selectedDay: LearningDayDetail
  selectedNote: LearningDailyNote
}

export interface LearningDashboardSummary {
  activeDays: number
  completedTaskCount: number
  gradedEventCount: number
  aiUsageCount: number
  unreadReminderCount: number
}

export interface LearningHeatmapDay {
  date: string
  activityLevel: number
  completedTaskCount: number
  aiUsageCount: number
  reminderCount: number
  gradedEventCount: number
  totalEventCount: number
  timelineEvents: LearningTimelineEvent[]
}

export interface LearningDayDetail {
  date: string
  completedTaskCount: number
  aiUsageCount: number
  reminderCount: number
  gradedEventCount: number
  totalEventCount: number
  timelineEvents: LearningTimelineEvent[]
}

export interface LearningTimelineEvent {
  id: string
  time: string
  type: 'task' | 'ai_usage' | 'reminder'
  status: 'completed' | 'graded' | 'read' | 'unread' | string
  title: string
  courseName?: string
  subtitle?: string
  detail?: string
  aiModel?: string
  actionSummary?: string
  resultSummary?: string
  scoreLabel?: string
}

export interface LearningDailyNote {
  id?: number
  date?: string
  completedSummary: string
  pendingSummary: string
  aiToolSummary: string
  reflection: string
  hasContent: boolean
}
