<template>
  <div class="admin-console">
    <div class="page-header">
      <div class="header-left">
        <el-icon class="header-icon"><Monitor /></el-icon>
        <h2>运维台</h2>
        <el-tag type="info" size="small">仅管理员可见</el-tag>
      </div>
      <el-button :loading="loading" @click="refresh">
        <el-icon><Refresh /></el-icon>
        刷新
      </el-button>
    </div>

    <el-tabs v-model="activeTab" @tab-change="handleTabChange">
      <el-tab-pane label="概览" name="overview">
        <div v-loading="loading">
          <div class="stat-grid">
            <el-card v-for="card in statCards" :key="card.label" shadow="never" class="stat-card">
              <div class="stat-label">{{ card.label }}</div>
              <div class="stat-value">{{ card.value }}</div>
              <div class="stat-hint">{{ card.hint }}</div>
            </el-card>
          </div>

          <el-card shadow="never" class="chart-card">
            <template #header>
              <div class="card-title">最近 7 天趋势</div>
            </template>
            <div ref="trendRef" class="trend-chart"></div>
          </el-card>

          <el-card shadow="never" class="chart-card">
            <template #header>
              <div class="card-title">最近错误</div>
            </template>
            <el-alert v-if="overviewError" :title="overviewError" type="error" show-icon :closable="false" class="load-alert" />
            <el-table :data="overview?.recentErrors || []" size="small" :empty-text="overviewError ? '加载失败' : '暂无错误'">
              <el-table-column prop="occurredAt" label="时间" width="170">
                <template #default="{ row }">{{ formatTime(row.occurredAt) }}</template>
              </el-table-column>
              <el-table-column prop="method" label="方法" width="80" />
              <el-table-column prop="path" label="路径" min-width="200" show-overflow-tooltip />
              <el-table-column prop="status" label="状态" width="80" />
              <el-table-column prop="message" label="消息" min-width="220" show-overflow-tooltip />
            </el-table>
          </el-card>
        </div>
      </el-tab-pane>

      <el-tab-pane label="错误日志" name="errors">
        <div class="filter-bar">
          <el-input
            v-model="filterPath"
            placeholder="按路径筛选，如 /api/teacher"
            clearable
            style="width: 240px"
            @keyup.enter="searchErrors"
          />
          <el-date-picker
            v-model="dateRange"
            type="daterange"
            value-format="YYYY-MM-DD"
            start-placeholder="开始日期"
            end-placeholder="结束日期"
            style="width: 260px"
          />
          <el-button type="primary" @click="searchErrors">查询</el-button>
          <el-button @click="resetErrors">重置</el-button>
        </div>

        <el-alert v-if="errorsError" :title="errorsError" type="error" show-icon :closable="false" class="load-alert" />

        <el-table
          :data="errors"
          v-loading="errorLoading"
          size="small"
          :empty-text="errorsError ? '加载失败' : '暂无错误日志'"
          @expand-change="handleExpandChange"
        >
          <el-table-column type="expand">
            <template #default="{ row }">
              <div class="stack-block">
                <div v-if="stackLoading[row.id]" class="stack-loading">堆栈加载中…</div>
                <pre v-else>{{ stacks[row.id] }}</pre>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="occurredAt" label="时间" width="170">
            <template #default="{ row }">{{ formatTime(row.occurredAt) }}</template>
          </el-table-column>
          <el-table-column prop="method" label="方法" width="80" />
          <el-table-column prop="path" label="路径" min-width="220" show-overflow-tooltip />
          <el-table-column prop="status" label="状态" width="80" />
          <el-table-column prop="exceptionClass" label="异常" min-width="200" show-overflow-tooltip />
          <el-table-column prop="message" label="消息" min-width="220" show-overflow-tooltip />
          <el-table-column prop="userId" label="用户 ID" width="90" />
        </el-table>

        <div class="pager">
          <el-pagination
            v-model:current-page="pageNum"
            v-model:page-size="pageSize"
            :total="total"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            @current-change="loadErrors"
            @size-change="searchErrors"
          />
        </div>
      </el-tab-pane>
      <el-tab-pane label="用户" name="users">
        <div class="filter-bar">
          <el-input v-model="userKeyword" placeholder="用户名 / 姓名" clearable style="width: 220px" @keyup.enter="searchUsers" />
          <el-select v-model="userRole" placeholder="角色" clearable style="width: 130px">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="管理员" value="ADMIN" />
          </el-select>
          <el-select v-model="userStatus" placeholder="状态" clearable style="width: 120px">
            <el-option label="启用" :value="1" />
            <el-option label="禁用" :value="0" />
          </el-select>
          <el-button type="primary" @click="searchUsers">查询</el-button>
          <el-button @click="resetUsers">重置</el-button>
          <el-button type="success" @click="openCreateDialog">新建账号</el-button>
        </div>

        <el-alert v-if="usersError" :title="usersError" type="error" show-icon :closable="false" class="load-alert" />

        <el-table :data="users" v-loading="userLoading" size="small" :empty-text="usersError ? '加载失败' : '暂无用户'">
          <el-table-column prop="id" label="ID" width="70" />
          <el-table-column prop="username" label="用户名" width="140" />
          <el-table-column prop="realName" label="姓名" width="110" />
          <el-table-column label="角色" width="100">
            <template #default="{ row }">
              <el-tag :type="roleTagType(row.role)" size="small">{{ roleLabel(row.role) }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column label="状态" width="90">
            <template #default="{ row }">
              <el-tag :type="row.status === 1 ? 'success' : 'danger'" size="small">{{ row.status === 1 ? '启用' : '禁用' }}</el-tag>
            </template>
          </el-table-column>
          <el-table-column prop="department" label="院系" min-width="120" show-overflow-tooltip />
          <el-table-column prop="className" label="班级" min-width="110" show-overflow-tooltip />
          <el-table-column prop="createdAt" label="创建时间" width="170">
            <template #default="{ row }">{{ formatTime(row.createdAt) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="260" fixed="right">
            <template #default="{ row }">
              <el-dropdown :disabled="row.id === currentUserId" @command="(command) => handleRoleCommand(asUser(row), command)">
                <el-button size="small" link type="primary" :disabled="row.id === currentUserId">改角色</el-button>
                <template #dropdown>
                  <el-dropdown-menu>
                    <el-dropdown-item command="STUDENT" :disabled="row.role === 'STUDENT'">学生</el-dropdown-item>
                    <el-dropdown-item command="TEACHER" :disabled="row.role === 'TEACHER'">教师</el-dropdown-item>
                    <el-dropdown-item command="ADMIN" :disabled="row.role === 'ADMIN'">管理员</el-dropdown-item>
                  </el-dropdown-menu>
                </template>
              </el-dropdown>
              <el-button
                size="small"
                link
                :type="row.status === 1 ? 'danger' : 'success'"
                :disabled="row.id === currentUserId"
                @click="toggleStatus(asUser(row))"
              >
                {{ row.status === 1 ? '禁用' : '启用' }}
              </el-button>
              <el-button size="small" link type="warning" @click="resetUserPassword(asUser(row))">重置密码</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pager">
          <el-pagination
            v-model:current-page="userPageNum"
            v-model:page-size="userPageSize"
            :total="userTotal"
            :page-sizes="[10, 20, 50]"
            layout="total, sizes, prev, pager, next"
            @current-change="loadUsers"
            @size-change="searchUsers"
          />
        </div>
      </el-tab-pane>
      <el-tab-pane label="小智" name="xiaozhi">
        <div class="filter-bar">
          <el-button type="primary" @click="createXiaozhi">新建会话</el-button>
          <el-button @click="loadXiaozhiSessions">刷新</el-button>
        </div>
        <el-row :gutter="12">
          <el-col :span="7">
            <el-table :data="xiaozhiSessions" size="small" highlight-current-row
                      :empty-text="'暂无会话'" @row-click="selectXiaozhi">
              <el-table-column prop="id" label="ID" width="60" />
              <el-table-column prop="title" label="标题" show-overflow-tooltip />
              <el-table-column prop="status" label="状态" width="90" />
            </el-table>
          </el-col>
          <el-col :span="17">
            <div v-if="activeXiaozhi" class="xiaozhi-detail">
              <div class="filter-bar">
                <el-tag>{{ activeXiaozhi.status }}</el-tag>
                <el-button size="small" @click="loadXiaozhiEvents">刷新事件</el-button>
                <el-button size="small" @click="fillTrialRun">试运行</el-button>
                <el-button size="small" type="danger" @click="cancelXiaozhi">取消</el-button>
              </div>
              <div class="event-log">
                <pre v-for="item in xiaozhiEvents" :key="item.seq">#{{ item.seq }} {{ item.type }} {{ item.payloadJson }}</pre>
                <el-empty v-if="!xiaozhiEvents.length" description="暂无事件" :image-size="60" />
              </div>
              <div class="filter-bar">
                <el-input v-model="xiaozhiMessage" placeholder="给小智发指令，例如：抓这条新闻生成草稿 https://..." @keyup.enter="sendXiaozhi" />
                <el-button type="primary" :loading="xiaozhiSending" @click="sendXiaozhi">发送</el-button>
              </div>
              <el-table :data="xiaozhiDrafts" size="small" empty-text="暂无草稿" style="margin-top: 12px">
                <el-table-column prop="id" label="ID" width="70" />
                <el-table-column prop="title" label="草稿标题" show-overflow-tooltip />
                <el-table-column prop="confidence" label="置信度" width="90" />
              </el-table>
            </div>
            <el-empty v-else description="选择或新建一个会话" />
          </el-col>
        </el-row>
      </el-tab-pane>
    </el-tabs>

    <el-dialog v-model="createDialogVisible" title="新建账号" width="520px">
      <el-form :model="createForm" label-width="90px">
        <el-form-item label="用户名"><el-input v-model="createForm.username" placeholder="3-50 位" /></el-form-item>
        <el-form-item label="密码"><el-input v-model="createForm.password" type="password" show-password placeholder="6-20 位" /></el-form-item>
        <el-form-item label="姓名"><el-input v-model="createForm.realName" /></el-form-item>
        <el-form-item label="角色">
          <el-select v-model="createForm.role" style="width: 100%">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
            <el-option label="管理员" value="ADMIN" />
          </el-select>
        </el-form-item>
        <el-form-item label="邮箱"><el-input v-model="createForm.email" /></el-form-item>
        <el-form-item label="院系"><el-input v-model="createForm.department" /></el-form-item>
        <el-form-item label="班级"><el-input v-model="createForm.className" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="createDialogVisible = false">取消</el-button>
        <el-button type="primary" :loading="creating" @click="submitCreate">创建</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import { ElMessage, ElMessageBox } from 'element-plus'
import { adminApi, type AdminErrorItem, type AdminOverview, type AdminUser, type CreateUserPayload, type XiaozhiSession, type XiaozhiEvent } from '@/api/admin'

const activeTab = ref<'overview' | 'errors'>('overview')
const loading = ref(false)
const overview = ref<AdminOverview | null>(null)
const overviewError = ref('')
const trendRef = ref<HTMLDivElement>()
let chart: echarts.ECharts | null = null

const errorLoading = ref(false)
const errorsError = ref('')
const errors = ref<AdminErrorItem[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(10)
const filterPath = ref('')
const dateRange = ref<[string, string] | null>(null)
const stacks = reactive<Record<number, string>>({})
const stackLoading = reactive<Record<number, boolean>>({})

const statCards = computed(() => {
  const data = overview.value
  if (!data) {
    return []
  }
  return [
    { label: '用户总数', value: data.userStats.total, hint: `启用 ${data.userStats.enabledCount} · 禁用 ${data.userStats.disabledCount}` },
    { label: '今日新增用户', value: data.userStats.newToday, hint: `学生 ${data.userStats.studentCount} · 教师 ${data.userStats.teacherCount} · 管理员 ${data.userStats.adminCount}` },
    { label: '作业总数', value: data.homeworkStats.total, hint: `已发布 ${data.homeworkStats.published}` },
    { label: '待批改提交', value: data.homeworkStats.pendingGrading, hint: '需要教师处理' },
    { label: '待审视频', value: data.videoStats.pending, hint: `已通过 ${data.videoStats.approved}` },
    { label: '新闻总数', value: data.newsStats.total, hint: `今日入库 ${data.newsStats.today}` }
  ]
})


const users = ref<AdminUser[]>([])
const userTotal = ref(0)
const userPageNum = ref(1)
const userPageSize = ref(10)
const userKeyword = ref('')
const userRole = ref('')
const userStatus = ref<number | undefined>(undefined)
const userLoading = ref(false)
const usersError = ref('')
const createDialogVisible = ref(false)
const creating = ref(false)
const createForm = reactive<CreateUserPayload>({
  username: '', password: '', realName: '', role: 'STUDENT', email: '', department: '', className: ''
})

const currentUserId = computed<number | null>(() => {
  try {
    const raw = localStorage.getItem('smartedu_user')
    if (!raw) {
      return null
    }
    const parsed = JSON.parse(raw)
    const info = parsed.userInfo || parsed.value?.userInfo
    return info?.id ?? null
  } catch {
    return null
  }
})

const asUser = (row: unknown) => row as AdminUser

const roleLabel = (role: string) => ({ STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员' }[role] || role)
const roleTagType = (role: string) => (role === 'ADMIN' ? 'danger' : role === 'TEACHER' ? 'warning' : 'info')

const loadUsers = async () => {
  userLoading.value = true
  try {
    const res = await adminApi.getUsers({
      pageNum: userPageNum.value,
      pageSize: userPageSize.value,
      keyword: userKeyword.value || undefined,
      role: userRole.value || undefined,
      status: userStatus.value
    })
    if (res.code === 200) {
      users.value = res.data.list
      userTotal.value = res.data.total
      usersError.value = ''
    }
  } catch {
    usersError.value = '用户列表加载失败'
  } finally {
    userLoading.value = false
  }
}

const searchUsers = () => {
  userPageNum.value = 1
  loadUsers()
}

const resetUsers = () => {
  userKeyword.value = ''
  userRole.value = ''
  userStatus.value = undefined
  searchUsers()
}

const openCreateDialog = () => {
  Object.assign(createForm, { username: '', password: '', realName: '', role: 'STUDENT', email: '', department: '', className: '' })
  createDialogVisible.value = true
}

const submitCreate = async () => {
  if (!createForm.username || !createForm.password || !createForm.realName) {
    ElMessage.warning('请填写用户名、密码和姓名')
    return
  }
  creating.value = true
  try {
    const res = await adminApi.createUser(createForm)
    if (res.code === 200) {
      ElMessage.success('账号已创建')
      createDialogVisible.value = false
      loadUsers()
    }
  } catch {
    // 拦截器已提示
  } finally {
    creating.value = false
  }
}

const handleRoleCommand = async (row: AdminUser, command: unknown) => {
  const role = String(command)
  if (role === row.role) {
    return
  }
  try {
    await ElMessageBox.confirm(`将 ${row.username} 的角色改为「${roleLabel(role)}」？`, '修改角色', { type: 'warning' })
    await adminApi.changeRole(row.id, role)
    ElMessage.success('角色已更新')
    loadUsers()
  } catch {
    // 取消或接口失败
  }
}

const toggleStatus = async (row: AdminUser) => {
  const next = row.status === 1 ? 0 : 1
  try {
    await ElMessageBox.confirm(
      `确定${next === 1 ? '启用' : '禁用'}账号 ${row.username}？`,
      next === 1 ? '启用账号' : '禁用账号',
      { type: 'warning' }
    )
    await adminApi.changeStatus(row.id, next)
    ElMessage.success(next === 1 ? '已启用' : '已禁用')
    loadUsers()
  } catch {
    // 取消或接口失败
  }
}

const resetUserPassword = async (row: AdminUser) => {
  try {
    const { value } = await ElMessageBox.prompt(`为 ${row.username} 设置新密码（6-20 位）`, '重置密码', {
      inputType: 'password',
      inputPattern: /^.{6,20}$/,
      inputErrorMessage: '密码长度必须在 6-20 之间'
    })
    await adminApi.resetPassword(row.id, value)
    ElMessage.success('密码已重置')
  } catch {
    // 取消或接口失败
  }
}


const xiaozhiSessions = ref<XiaozhiSession[]>([])
const activeXiaozhi = ref<XiaozhiSession | null>(null)
const xiaozhiEvents = ref<XiaozhiEvent[]>([])
const xiaozhiMessage = ref('')
const xiaozhiSending = ref(false)


const xiaozhiDrafts = ref<Array<{ id: number; title: string; sourceUrl: string; confidence: number; createdAt: string }>>([])

const loadXiaozhiDrafts = async () => {
  try {
    const res = await adminApi.getXiaozhiDrafts()
    if (res.code === 200) xiaozhiDrafts.value = res.data
  } catch { /* 拦截器已提示 */ }
}

const fillTrialRun = () => {
  xiaozhiMessage.value = '抓取这条新闻并生成一条草稿：https://www.ithome.com/1/038/541.htm?xiaozhi=1'
}

const loadXiaozhiSessions = async () => {
  try {
    const res = await adminApi.getXiaozhiSessions()
    if (res.code === 200) xiaozhiSessions.value = res.data
    loadXiaozhiDrafts()
  } catch { /* 拦截器已提示 */ }
}

const createXiaozhi = async () => {
  try {
    const res = await adminApi.createXiaozhiSession('新闻任务')
    if (res.code === 200) {
      await loadXiaozhiSessions()
      const created = xiaozhiSessions.value.find(item => item.id === res.data.sessionId)
      if (created) selectXiaozhi(created)
    }
  } catch { /* 拦截器已提示 */ }
}

const selectXiaozhi = (row: XiaozhiSession) => {
  activeXiaozhi.value = row
  xiaozhiEvents.value = []
  loadXiaozhiEvents()
}

const loadXiaozhiEvents = async () => {
  if (!activeXiaozhi.value) return
  try {
    const res = await adminApi.getXiaozhiEvents(activeXiaozhi.value.id)
    if (res.code === 200) xiaozhiEvents.value = res.data
    loadXiaozhiDrafts()
  } catch { /* 拦截器已提示 */ }
}

const sendXiaozhi = async () => {
  if (!activeXiaozhi.value || !xiaozhiMessage.value.trim()) return
  xiaozhiSending.value = true
  try {
    await adminApi.sendXiaozhiMessage(activeXiaozhi.value.id, xiaozhiMessage.value.trim())
    xiaozhiMessage.value = ''
    loadXiaozhiEvents()
  } catch { /* 拦截器已提示 */ } finally {
    xiaozhiSending.value = false
  }
}

const cancelXiaozhi = async () => {
  if (!activeXiaozhi.value) return
  try {
    await adminApi.cancelXiaozhiSession(activeXiaozhi.value.id)
    loadXiaozhiSessions()
    loadXiaozhiEvents()
  } catch { /* 拦截器已提示 */ }
}

const formatTime = (value?: string) => (value ? value.replace('T', ' ').slice(0, 19) : '-')

const loadOverview = async () => {
  loading.value = true
  try {
    const res = await adminApi.getOverview()
    if (res.code === 200) {
      overview.value = res.data
      overviewError.value = ''
      await nextTick()
      renderChart()
    }
  } catch {
    overviewError.value = '概览加载失败，请稍后重试'
  } finally {
    loading.value = false
  }
}

const renderChart = () => {
  if (!trendRef.value || !overview.value) {
    return
  }
  chart?.dispose()
  chart = echarts.init(trendRef.value)
  const trend = overview.value.trend || []
  chart.setOption({
    tooltip: { trigger: 'axis' },
    legend: { data: ['新增用户', '作业提交'] },
    grid: { left: 40, right: 20, top: 40, bottom: 30 },
    xAxis: { type: 'category', data: trend.map(item => item.date) },
    yAxis: { type: 'value', minInterval: 1 },
    series: [
      { name: '新增用户', type: 'line', smooth: true, data: trend.map(item => item.newUsers) },
      { name: '作业提交', type: 'line', smooth: true, data: trend.map(item => item.submissions) }
    ]
  })
}

const loadErrors = async () => {
  errorLoading.value = true
  Object.keys(stacks).forEach(key => delete stacks[Number(key)])
  try {
    const res = await adminApi.getErrors({
      pageNum: pageNum.value,
      pageSize: pageSize.value,
      path: filterPath.value || undefined,
      from: dateRange.value?.[0],
      to: dateRange.value?.[1]
    })
    if (res.code === 200) {
      errors.value = res.data.list
      total.value = res.data.total
      errorsError.value = ''
    }
  } catch {
    errorsError.value = '错误日志加载失败，可能是 app_error_logs 表尚未创建'
  } finally {
    errorLoading.value = false
  }
}

const searchErrors = () => {
  pageNum.value = 1
  loadErrors()
}

const resetErrors = () => {
  filterPath.value = ''
  dateRange.value = null
  searchErrors()
}

const handleExpandChange = async (row: AdminErrorItem, expanded: AdminErrorItem[] | boolean) => {
  const isExpanded = Array.isArray(expanded) ? expanded.some(item => item.id === row.id) : expanded
  if (!isExpanded || stacks[row.id]) {
    return
  }
  stackLoading[row.id] = true
  try {
    const res = await adminApi.getErrorDetail(row.id)
    stacks[row.id] = res.data.stackTrace || '（无堆栈信息）'
  } catch {
    stacks[row.id] = '（堆栈加载失败）'
  } finally {
    stackLoading[row.id] = false
  }
}

const handleTabChange = (name: string | number) => {
  if (name === 'errors' && errors.value.length === 0) {
    loadErrors()
  }
  if (name === 'overview') {
    nextTick(() => chart?.resize())
  }
  if (name === 'users' && users.value.length === 0) {
    loadUsers()
  }
  if (name === 'xiaozhi' && xiaozhiSessions.value.length === 0) {
    loadXiaozhiSessions()
  }
}

const refresh = () => {
  if (activeTab.value === 'overview') {
    loadOverview()
  } else if (activeTab.value === 'errors') {
    loadErrors()
  } else {
    loadUsers()
  }
}

const handleResize = () => chart?.resize()

onMounted(() => {
  loadOverview()
  window.addEventListener('resize', handleResize)
})

onBeforeUnmount(() => {
  window.removeEventListener('resize', handleResize)
  chart?.dispose()
  chart = null
})
</script>

<style scoped>
.admin-console {
  padding: 20px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.header-left {
  display: flex;
  align-items: center;
  gap: 10px;
}

.header-icon {
  font-size: 22px;
  color: #409eff;
}

.page-header h2 {
  margin: 0;
  font-size: 20px;
}

.stat-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(170px, 1fr));
  gap: 12px;
  margin-bottom: 16px;
}

.stat-card :deep(.el-card__body) {
  padding: 16px;
}

.stat-label {
  color: #909399;
  font-size: 13px;
}

.stat-value {
  font-size: 28px;
  font-weight: 600;
  margin: 6px 0 2px;
}

.stat-hint {
  color: #a8abb2;
  font-size: 12px;
}

.chart-card {
  margin-bottom: 16px;
}

.card-title {
  font-weight: 600;
}

.trend-chart {
  width: 100%;
  height: 300px;
}

.event-log {
  max-height: 420px;
  overflow: auto;
  background: #f6f8fa;
  border-radius: 4px;
  padding: 8px 12px;
  margin-bottom: 12px;
}

.event-log pre {
  margin: 0 0 6px;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}

.load-alert {
  margin-bottom: 12px;
}

.filter-bar {
  display: flex;
  gap: 10px;
  margin-bottom: 12px;
  flex-wrap: wrap;
}

.pager {
  display: flex;
  justify-content: flex-end;
  margin-top: 12px;
}

.stack-block {
  padding: 8px 16px 12px;
}

.stack-block pre {
  margin: 0;
  padding: 12px;
  background: #f6f8fa;
  border-radius: 4px;
  max-height: 320px;
  overflow: auto;
  font-size: 12px;
  white-space: pre-wrap;
  word-break: break-all;
}

.stack-loading {
  color: #909399;
  font-size: 13px;
}
</style>
