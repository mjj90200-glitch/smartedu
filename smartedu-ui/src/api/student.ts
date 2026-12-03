import { get, post } from '@/utils/request'

// ==================== Dashboard 相关接口 ====================

// 获取学生学习看板
export function getLearningDashboard(userId: number, days?: number) {
  return get('/student/learning/dashboard', { userId, days })
}

export function saveLearningDashboardNote(
  userId: number,
  data: {
    date: string
    completedSummary: string
    pendingSummary: string
    aiToolSummary: string
    reflection: string
  }
) {
  return post('/student/learning/dashboard/note', data, { params: { userId } })
}

export function getLearningDashboardNote(userId: number, date: string) {
  return get('/student/learning/dashboard/note', { userId, date })
}

// ==================== 学情分析相关接口 ====================

// 获取学生学情分析数据
export function getStudentAnalysis(courseId: number) {
  return get('/student/learning/analysis', { courseId })
}

// 获取当前学生可查看课程
export function getStudentAnalysisCourses() {
  return get('/student/learning/courses')
}

// 获取老师提醒列表
export function getReminders(courseId?: number) {
  return get('/student/learning/reminders', courseId ? { courseId } : undefined)
}

// 标记提醒为已读
export function markReminderAsRead(reminderId: number) {
  return post(`/student/learning/reminders/${reminderId}/read`)
}

// 标记所有提醒为已读
export function markAllRemindersAsRead(courseId?: number) {
  return post('/student/learning/reminders/read-all', null, { params: courseId ? { courseId } : undefined })
}
