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
    </el-tabs>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import * as echarts from 'echarts'
import { adminApi, type AdminErrorItem, type AdminOverview } from '@/api/admin'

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
}

const refresh = () => {
  if (activeTab.value === 'overview') {
    loadOverview()
  } else {
    loadErrors()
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
