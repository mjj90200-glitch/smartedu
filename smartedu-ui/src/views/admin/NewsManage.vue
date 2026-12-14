<template>
  <div class="news-studio page-container">
    <el-card class="toolbar-card">
      <div class="toolbar">
        <div class="toolbar-left">
          <div class="page-title">新闻管理</div>
          <div class="page-subtitle">小智负责抓取、写稿、配图与排版；你负责判断哪一条值得被看见。</div>
        </div>
        <div class="toolbar-right">
          <el-button type="primary" :loading="fetching || fetchActive" :disabled="fetchActive" @click="handleFetch">智能抓取</el-button>
          <el-button :disabled="composerBusy" @click="openComposer">
            <el-icon v-if="composerBusy" class="gear-icon"><Setting /></el-icon>
            {{ composerBusy ? '小智处理中' : '新增新闻' }}
          </el-button>
        </div>
      </div>
    </el-card>

    <el-card v-if="fetchActive" class="fetch-card" shadow="never">
      <div class="fetch-row">
        <span class="fetch-title">小智正在抓取</span>
        <span class="fetch-status">{{ fetchStatus }}</span>
      </div>
      <el-progress :percentage="fetchPercent" :show-text="false" :stroke-width="6" />
      <div v-if="fetchItems.length" class="fetch-items">
        <div v-for="item in fetchItems" :key="item.url" class="fetch-item">
          <span class="fetch-item-title">{{ item.title || item.url }}</span>
          <el-tag size="small" :type="fetchItemType(item.status)">{{ fetchItemLabel(item.status) }}</el-tag>
          <span v-if="item.error" class="fetch-item-error">{{ item.error }}</span>
        </div>
      </div>
      <div class="fetch-meta">
        <span>已处理 {{ fetchDone }}/{{ fetchTotal }} 条 · 发布 {{ fetchPublished }} · 失败 {{ fetchFailed }}</span>
        <el-button link type="danger" size="small" @click="cancelFetch">取消抓取</el-button>
      </div>
    </el-card>

    <div class="summary-row">
      <el-card v-for="item in statCards" :key="item.label" class="summary-card" shadow="never">
        <div class="summary-label">{{ item.label }}</div>
        <div class="summary-value">{{ item.value }}</div>
      </el-card>
    </div>

    <el-card class="table-card news-table">
      <div class="toolbar filter-toolbar">
        <el-input v-model="keyword" placeholder="搜索标题" clearable style="width: 220px" @keyup.enter="loadList" />
        <el-select v-model="statusFilter" placeholder="全部状态" clearable style="width: 140px" @change="loadList">
          <el-option label="已发布" :value="1" />
          <el-option label="待确认" :value="3" />
          <el-option label="失败" :value="0" />
        </el-select>
        <el-button @click="loadList">刷新</el-button>
        <el-button @click="openRecommend">推荐位管理</el-button>
        <el-button @click="openPreferences">抓取偏好</el-button>
        <span class="hint">智能抓取单次最多 10 条，推荐位 6 条</span>
      </div>
      <div v-if="selectedIds.length" class="batch-bar">
        <span>已选 {{ selectedIds.length }} 条</span>
        <el-button size="small" type="success" @click="batchAction('publish')">批量发布</el-button>
        <el-button size="small" type="warning" @click="batchAction('archive')">批量下架</el-button>
        <el-button size="small" type="danger" @click="batchAction('delete')">批量删除</el-button>
        <el-button size="small" text @click="clearSelection">取消选择</el-button>
      </div>
      <div class="table-fill">
        <el-table :data="list" v-loading="loading" row-key="id" height="100%" empty-text="还没有小智产出的新闻"
                  @selection-change="handleSelectionChange">
          <el-table-column type="selection" width="44" />
          <el-table-column label="封面" width="100">
            <template #default="{ row }">
              <div class="cover-thumb">
                <img v-if="row.imageUrl" :src="row.imageUrl" :alt="row.title" @error="onImageError($event)" />
                <span v-else class="cover-fallback">{{ row.template || 'NEWS' }}</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="标题" min-width="240">
            <template #default="{ row }">
              <div class="title-cell">
                <strong>{{ row.title }}</strong>
                <div class="meta">
                  <span class="template-tag">{{ templateLabel(row.template) }}</span>
                  <el-tag size="small" :type="statusType(row.status)">{{ statusLabel(row.status) }}</el-tag>
                  <span v-if="row.failReason" class="fail-reason">{{ row.failReason }}</span>
                </div>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="推荐" width="110">
            <template #default="{ row }">
              <div class="recommend-cell">
                <el-switch :model-value="row.isRecommended === 1" :disabled="row.status !== 1"
                           @change="(v) => toggleRecommend(asNews(row), Boolean(v))" />
                <template v-if="row.isRecommended === 1">
                  <el-button link size="small" @click="moveRecommend(asNews(row), -1)">↑</el-button>
                  <el-button link size="small" @click="moveRecommend(asNews(row), 1)">↓</el-button>
                </template>
              </div>
            </template>
          </el-table-column>
          <el-table-column label="来源" width="100" show-overflow-tooltip>
            <template #default="{ row }">{{ row.sourceName || '—' }}</template>
          </el-table-column>
          <el-table-column label="置信度" width="80">
            <template #default="{ row }">{{ row.confidence ? Math.round(row.confidence * 100) + '%' : '—' }}</template>
          </el-table-column>
          <el-table-column label="时间" width="145">
            <template #default="{ row }">{{ formatTime(row.publishTime) }}</template>
          </el-table-column>
          <el-table-column label="操作" width="250" fixed="right">
            <template #default="{ row }">
              <el-button link type="primary" size="small" @click="openPreview(asNews(row))">预览</el-button>
              <el-button link size="small" @click="openEdit(asNews(row))">编辑</el-button>
              <el-button v-if="row.status === 3" link type="success" size="small" @click="publish(asNews(row))">发布</el-button>
              <el-button v-if="row.status === 0" link type="primary" size="small" @click="retry(asNews(row))">重试</el-button>
              <el-button link type="warning" size="small" @click="archive(asNews(row))">下架</el-button>
              <el-button link type="danger" size="small" @click="remove(asNews(row))">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
      <div class="pager">
        <el-pagination v-model:current-page="pageNum" v-model:page-size="pageSize" :total="total"
                       layout="total, prev, pager, next" @current-change="loadList" />
      </div>
    </el-card>

<el-card v-if="composerOpen" class="composer-card" shadow="never">
      <div class="composer-head">
        <span class="composer-title">告诉小智，你想抓什么样的新闻</span>
        <el-button text size="small" :disabled="composerBusy" @click="closeComposer">收起</el-button>
      </div>
      <div class="composer-row">
        <el-input
          ref="composerInput"
          v-model="composerText"
          type="textarea"
          :rows="2"
          resize="none"
          :disabled="composerBusy"
          placeholder="例如：帮我找几条 AI 教育新闻，要适合学生阅读"
          @keyup.enter.exact.prevent="sendComposer"
        />
        <el-button type="primary" :disabled="composerBusy || !composerText.trim()" @click="sendComposer">
          <el-icon v-if="composerBusy" class="gear-icon"><Setting /></el-icon>
          {{ composerBusy ? '处理中' : '发送' }}
        </el-button>
      </div>
      <div v-if="composerBusy" class="composer-status">
        <el-icon class="gear-icon"><Setting /></el-icon>
        <span>小智正在找新闻… 已等待 {{ composerElapsed }} 秒</span>
        <span class="composer-hint">可以切换页面，任务会继续</span>
      </div>
      <div v-else-if="composerResult" class="composer-result">
        <span>{{ composerResult }}</span>
        <el-button link type="primary" @click="viewPending">查看待确认</el-button>
      </div>
    </el-card>

    <el-drawer v-model="previewOpen" title="新闻预览" size="70%">
      <div class="preview-shell">
        <div class="preview-head">
          <h3>{{ previewTitle }}</h3>
          <p>{{ previewSummary }}</p>
        </div>
        <div class="preview-toolbar">
          <el-radio-group v-model="previewWidth" size="small">
            <el-radio-button value="desktop">桌面</el-radio-button>
            <el-radio-button value="mobile">手机</el-radio-button>
          </el-radio-group>
        </div>
        <div :class="['preview-device', previewWidth]">
          <div v-if="previewHtml" class="news-article-host" v-html="previewHtml"></div>
        </div>
      </div>
    </el-drawer>

    <el-dialog v-model="recommendOpen" title="推荐位管理（最多 6 条）" width="820px">
      <el-table :data="recommendList" empty-text="推荐位还是空的" height="420">
        <el-table-column type="index" label="#" width="46" />
        <el-table-column prop="title" label="标题" min-width="280" show-overflow-tooltip />
        <el-table-column prop="sourceName" label="来源" width="150" show-overflow-tooltip />
        <el-table-column label="操作" width="220">
          <template #default="{ row }">
            <el-button link size="small" @click="moveRecommendRow(asNews(row), -1)">上移</el-button>
            <el-button link size="small" @click="moveRecommendRow(asNews(row), 1)">下移</el-button>
            <el-button link size="small" type="primary" @click="openPreview(asNews(row))">预览</el-button>
            <el-button link size="small" type="danger" @click="toggleRecommend(asNews(row), false)">移出</el-button>
          </template>
        </el-table-column>
      </el-table>
    </el-dialog>

    <el-dialog v-model="preferenceOpen" title="抓取偏好" width="760px">
      <el-alert v-if="autoFetch.enabled" type="success" :closable="false" show-icon
                :title="`每天 12:00 自动抓取已开启${autoFetch.lastRun ? '，上次运行：' + autoFetch.lastRun : ''}`"
                style="margin-bottom: 14px" />
      <div class="preference-form">
        <el-input v-model="preferenceForm.topic" placeholder="主题，例如：AI 教育 / 芯片 / 新能源" style="flex: 1" />
        <el-input-number v-model="preferenceForm.weight" :min="0" :max="1" :step="0.1" :precision="2" />
        <el-button type="primary" @click="savePreference">保存</el-button>
      </div>
      <el-input v-model="preferenceForm.note" placeholder="备注（可选），例如：明天多抓 AI" style="margin-bottom: 12px" />
      <el-table :data="preferences" height="260" empty-text="还没有抓取偏好">
        <el-table-column prop="topic" label="主题" min-width="180" show-overflow-tooltip />
        <el-table-column prop="weight" label="权重" width="90" />
        <el-table-column prop="note" label="备注" min-width="200" show-overflow-tooltip />
        <el-table-column label="操作" width="80">
          <template #default="{ row }">
            <el-button link type="danger" size="small" @click="deletePreference(row.id)">删除</el-button>
          </template>
        </el-table-column>
      </el-table>
      <div class="preference-hint">智能抓取和每天 12:00 自动抓取都会参考这些主题。</div>
      <template #footer>
        <el-button @click="runAutoFetchNow">立即执行一次</el-button>
        <el-button @click="preferenceOpen = false">关闭</el-button>
      </template>
    </el-dialog>

    <el-dialog v-model="editOpen" title="编辑新闻" width="1120px" top="4vh">
      <div class="edit-meta">
        <el-form label-width="64px" class="edit-fields">
          <el-form-item label="标题"><el-input v-model="editForm.title" /></el-form-item>
          <el-form-item label="摘要"><el-input v-model="editForm.summary" type="textarea" :rows="2" /></el-form-item>
        </el-form>
        <div class="edit-controls">
          <el-select v-model="editTemplate" style="width: 120px">
            <el-option label="特写 feature" value="feature" />
            <el-option label="快讯 brief" value="brief" />
            <el-option label="视觉 visual" value="visual" />
          </el-select>
          <el-radio-group v-model="editTab" size="small" @change="switchEditTab">
            <el-radio-button value="visual">可视化</el-radio-button>
            <el-radio-button value="source">HTML 源码</el-radio-button>
          </el-radio-group>
        </div>
      </div>

      <div class="edit-workspace">
        <div class="edit-left">
          <template v-if="editTab === 'visual'">
            <div v-for="(block, index) in editBlocks" :key="block.id" class="block-card">
              <div class="block-head">
                <span>{{ { heading: '小标题', paragraph: '段落', quote: '引用', image: '图片' }[block.type] }}</span>
                <div>
                  <el-button link size="small" @click="moveBlock(index, -1)">↑</el-button>
                  <el-button link size="small" @click="moveBlock(index, 1)">↓</el-button>
                  <el-button link size="small" type="danger" @click="removeBlock(index)">删除</el-button>
                </div>
              </div>
              <el-input v-if="block.type === 'heading'" v-model="block.text" placeholder="小标题" />
              <el-input v-else-if="block.type === 'image'" v-model="block.src" placeholder="图片地址，例如 /api/uploads/news/xxx.jpg" />
              <el-input v-if="block.type === 'image'" v-model="block.caption" placeholder="图注" style="margin-top: 8px" />
              <el-input v-else-if="block.type === 'paragraph' || block.type === 'quote'"
                        v-model="block.text" type="textarea" :rows="3" :placeholder="block.type === 'quote' ? '引用内容' : '段落内容'" />
            </div>
            <el-dropdown @command="addBlock">
              <el-button plain>+ 添加内容块</el-button>
              <template #dropdown>
                <el-dropdown-menu>
                  <el-dropdown-item command="heading">小标题</el-dropdown-item>
                  <el-dropdown-item command="paragraph">段落</el-dropdown-item>
                  <el-dropdown-item command="quote">引用</el-dropdown-item>
                  <el-dropdown-item command="image">图片</el-dropdown-item>
                </el-dropdown-menu>
              </template>
            </el-dropdown>
          </template>
          <el-input v-else v-model="editForm.html" type="textarea" :rows="22" />
        </div>
        <div class="edit-right">
          <div class="preview-label">实时预览</div>
          <div class="edit-preview" v-html="editPreviewHtml"></div>
        </div>
      </div>

      <template #footer>
        <el-button @click="editOpen = false">取消</el-button>
        <el-button @click="previewEdit">全屏预览</el-button>
        <el-button type="primary" @click="saveEdit">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onBeforeUnmount, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { newsStudioApi, type FetchItem, type StudioNews } from '@/api/newsStudio'

const list = ref<StudioNews[]>([])
const total = ref(0)
const pageNum = ref(1)
const pageSize = ref(5)
const keyword = ref('')
const statusFilter = ref<number | undefined>(undefined)
const loading = ref(false)
const stats = reactive({ published: 0, pending: 0, failed: 0, recommended: 0 })
const statCards = computed(() => [
  { label: '已发布', value: stats.published },
  { label: '待确认', value: stats.pending },
  { label: '推荐位', value: `${stats.recommended}/6` },
  { label: '失败', value: stats.failed }
])

const fetching = ref(false)
const fetchActive = ref(false)
const fetchDone = ref(0)
const fetchTotal = ref(0)
const fetchPercent = ref(0)
const fetchStatus = ref('')
const fetchJobId = ref<string | null>(null)
const fetchItems = ref<FetchItem[]>([])
let fetchTimer: number | null = null
const FETCH_JOB_KEY = 'smartedu_news_fetch_job'
const fetchPublished = computed(() => fetchItems.value.filter(item => item.status === 'published').length)
const fetchFailed = computed(() => fetchItems.value.filter(item => item.status === 'failed').length)
const composerOpen = ref(false)
const composerText = ref('')
const composerBusy = ref(false)
const composerResult = ref('')
const composerSessionId = ref<number | null>(null)
const composerInput = ref<{ focus: () => void } | null>(null)
const composerStartedAt = ref(0)
const composerElapsed = ref(0)
let composerTimer: number | null = null
let composerClock: number | null = null
let composerFailures = 0
const COMPOSER_TASK_KEY = 'smartedu_news_composer_task'

const selectedIds = ref<number[]>([])
const recommendOpen = ref(false)
const recommendList = ref<StudioNews[]>([])
const preferenceOpen = ref(false)
const preferences = ref<Array<{ id: number; topic: string; weight: number; note?: string }>>([])
const preferenceForm = reactive({ topic: '', weight: 0.5, note: '' })
const autoFetch = reactive<{ enabled: boolean; cron: string; lastRun?: string }>({ enabled: false, cron: '' })
const previewOpen = ref(false)
const previewHtml = ref('')
const previewTitle = ref('')
const previewSummary = ref('')
const previewWidth = ref<'desktop' | 'mobile'>('desktop')
const editOpen = ref(false)
const editTab = ref<'visual' | 'source'>('visual')
const editTemplate = ref('brief')
const editBlocks = ref<Array<{
  id: number
  type: 'heading' | 'paragraph' | 'quote' | 'image'
  text: string
  src: string
  caption: string
}>>([])
let blockSeq = 0
const editForm = reactive({ id: 0, title: '', summary: '', html: '' })

const asNews = (row: unknown) => row as StudioNews

const templateLabel = (value: string) => ({ feature: '特写', brief: '快讯', visual: '视觉' }[value] || '新闻')
const statusLabel = (value: number) => ({ 0: '失败', 1: '已发布', 3: '待确认' }[value] || '未知')
const statusType = (value: number) => (value === 1 ? 'success' : value === 3 ? 'warning' : 'danger')
const formatTime = (value?: string) => (value ? value.replace('T', ' ').slice(0, 16) : '—')
const onImageError = (event: Event) => ((event.target as HTMLImageElement).style.display = 'none')

const loadStats = async () => {
  try {
    const res = await newsStudioApi.stats()
    if (res.code === 200) Object.assign(stats, res.data)
  } catch { /* 拦截器提示 */ }
}

const loadList = async () => {
  loading.value = true
  try {
    const res = await newsStudioApi.list({ pageNum: pageNum.value, pageSize: pageSize.value,
      status: statusFilter.value, keyword: keyword.value || undefined })
    if (res.code === 200) {
      list.value = res.data.list
      total.value = res.data.total
      selectedIds.value = []
    }
  } finally {
    loading.value = false
  }
}

const handleSelectionChange = (rows: StudioNews[]) => {
  selectedIds.value = rows.map(row => row.id)
}

const clearSelection = () => {
  selectedIds.value = []
}

const batchAction = async (action: 'publish' | 'archive' | 'delete') => {
  if (!selectedIds.value.length) return
  const label = { publish: '发布', archive: '下架', delete: '删除' }[action]
  try {
    await ElMessageBox.confirm(`确定批量${label} ${selectedIds.value.length} 条新闻？`, `批量${label}`, { type: 'warning' })
  } catch { return }
  const res = await newsStudioApi.batch(action, selectedIds.value)
  if (res.code === 200) {
    ElMessage.success(`成功 ${res.data.success} 条，跳过 ${res.data.skipped} 条`)
    loadList()
    loadStats()
    if (recommendOpen.value) loadRecommend()
  }
}

const cancelFetch = async () => {
  try {
    await ElMessageBox.confirm('确定取消这次抓取？已发布的不会回滚。', '取消抓取', { type: 'warning' })
  } catch { return }
  if (fetchJobId.value) {
    await newsStudioApi.cancelFetchJob(fetchJobId.value).catch(() => undefined)
  }
  finishFetch(false)
  ElMessage('已取消抓取')
}

const handleFetch = async () => {
  if (fetchActive.value) return
  fetching.value = true
  try {
    const res = await newsStudioApi.fetch()
    if (res.code === 200) {
      attachFetchJob(res.data.jobId)
    }
  } finally {
    fetching.value = false
  }
}

const startFetchPolling = (id: string) => {
  stopFetchPolling()
  fetchTimer = window.setInterval(async () => {
    try {
      const res = await newsStudioApi.fetchJob(id)
      if (res.code !== 200) {
        finishFetch(false)
        return
      }
      const job = res.data
      fetchItems.value = job.items
      fetchTotal.value = job.items.length
      fetchDone.value = job.done
      fetchPercent.value = job.items.length ? Math.round((job.done / job.items.length) * 100) : 0
      const running = job.items.find(item => item.status === 'running')
      fetchStatus.value = job.status === 'done'
        ? '抓取完成'
        : running ? `正在处理：${running.title}` : '正在抓取…'
      if (job.status === 'done' || job.status === 'cancelled') {
        finishFetch(job.status === 'done')
      }
    } catch { /* 继续轮询 */ }
  }, 2000)
}

const finishFetch = (notify = true) => {
  stopFetchPolling()
  localStorage.removeItem(FETCH_JOB_KEY)
  fetchJobId.value = null
  fetchActive.value = false
  fetchPercent.value = 100
  loadList()
  loadStats()
  if (!notify) return
  if (fetchPublished.value > 0) {
    ElMessage.success(`抓取完成：发布 ${fetchPublished.value} 条，失败 ${fetchFailed.value} 条`)
  } else {
    ElMessage.warning(`抓取结束，没有发布成功${fetchFailed.value ? `，失败 ${fetchFailed.value} 条` : ''}`)
  }
}

const stopFetchPolling = () => {
  if (fetchTimer) window.clearInterval(fetchTimer)
  fetchTimer = null
}

const restoreFetchJob = () => {
  const id = localStorage.getItem(FETCH_JOB_KEY)
  if (!id) return
  fetchJobId.value = id
  fetchActive.value = true
  fetchStatus.value = '正在恢复抓取任务…'
  startFetchPolling(id)
}

const fetchItemLabel = (status: string) => ({
  queued: '排队中', running: '抓取中', published: '已发布', failed: '失败', cancelled: '已取消'
}[status] || status)

const fetchItemType = (status: string): 'success' | 'warning' | 'danger' | 'info' => ({
  queued: 'info', running: 'warning', published: 'success', failed: 'danger', cancelled: 'info'
}[status] as 'success' | 'warning' | 'danger' | 'info' || 'info')

const attachComposerTask = (sessionIdValue: number) => {
  composerOpen.value = true
  composerBusy.value = true
  composerResult.value = ''
  composerSessionId.value = sessionIdValue
  composerStartedAt.value = Date.now()
  composerElapsed.value = 0
  composerFailures = 0
  saveComposerTask()
  startComposerClock()
  startComposerPolling()
}

const retry = async (row: StudioNews) => {
  const res = await newsStudioApi.retry(row.id)
  if (res.code === 200) {
    attachComposerTask(res.data.sessionId)
    ElMessage.success('已开始重试')
  }
}

const openComposer = () => {
  composerOpen.value = true
  composerResult.value = ''
  composerText.value = ''
  nextTick(() => composerInput.value?.focus())
}

const closeComposer = () => {
  if (composerBusy.value) return
  composerOpen.value = false
}

const sendComposer = async () => {
  const text = composerText.value.trim()
  if (!text || composerBusy.value) return
  composerBusy.value = true
  composerResult.value = ''
  composerText.value = ''
  composerFailures = 0
  try {
    const res = await newsStudioApi.chat(text)
    if (res.code === 200) {
      attachComposerTask(res.data.sessionId)
    } else {
      composerBusy.value = false
    }
  } catch {
    composerBusy.value = false
  }
}

const startComposerPolling = () => {
  stopComposerPolling()
  composerTimer = window.setInterval(async () => {
    if (!composerSessionId.value) return
    if (Date.now() - composerStartedAt.value > 30 * 60 * 1000) {
      finishComposer('任务等待超时，请刷新后重试。')
      return
    }
    try {
      const res = await newsStudioApi.events(composerSessionId.value)
      if (res.code !== 200) return
      composerFailures = 0
      if (!res.data.some(e => e.type === 'turn/end')) return
      const texts = res.data
        .filter(e => e.type === 'assistant/message')
        .map(e => extractText(e.payloadJson))
        .filter(Boolean)
      finishComposer(texts.length ? texts[texts.length - 1] : '已完成，新闻已保存为待确认。')
    } catch {
      composerFailures += 1
      if (composerFailures >= 20) {
        finishComposer('任务已中断，请重新发起。')
      }
    }
  }, 3000)
}

const stopComposerPolling = () => {
  if (composerTimer) window.clearInterval(composerTimer)
  composerTimer = null
}

const finishComposer = (message: string) => {
  stopComposerPolling()
  stopComposerClock()
  if (composerSessionId.value) {
    newsStudioApi.cancelSession(composerSessionId.value).catch(() => undefined)
  }
  composerBusy.value = false
  composerResult.value = message
  clearComposerTask()
  loadList()
  loadStats()
}

const startComposerClock = () => {
  stopComposerClock()
  const tick = () => {
    if (!composerStartedAt.value) return
    composerElapsed.value = Math.max(0, Math.floor((Date.now() - composerStartedAt.value) / 1000))
  }
  tick()
  composerClock = window.setInterval(tick, 1000)
}

const stopComposerClock = () => {
  if (composerClock) window.clearInterval(composerClock)
  composerClock = null
}

const saveComposerTask = () => {
  if (!composerSessionId.value) return
  localStorage.setItem(COMPOSER_TASK_KEY, JSON.stringify({
    sessionId: composerSessionId.value,
    startedAt: composerStartedAt.value
  }))
}

const clearComposerTask = () => {
  localStorage.removeItem(COMPOSER_TASK_KEY)
  composerStartedAt.value = 0
  composerElapsed.value = 0
  stopComposerClock()
}

const restoreComposerTask = () => {
  const raw = localStorage.getItem(COMPOSER_TASK_KEY)
  if (!raw) return
  try {
    const task = JSON.parse(raw)
    if (!task.sessionId || !task.startedAt || Date.now() - task.startedAt > 24 * 60 * 60 * 1000) {
      clearComposerTask()
      return
    }
    composerOpen.value = true
    composerBusy.value = true
    composerResult.value = ''
    composerSessionId.value = task.sessionId
    composerStartedAt.value = task.startedAt
    composerFailures = 0
    startComposerClock()
    startComposerPolling()
  } catch {
    clearComposerTask()
  }
}

const extractText = (payload: string) => {
  try {
    const data = JSON.parse(payload)
    const content = data?.message?.content
    if (!Array.isArray(content)) return ''
    return content.filter((c: any) => c.type === 'text').map((c: any) => c.text).join(' ').trim()
  } catch { return '' }
}

const viewPending = () => {
  statusFilter.value = 3
  pageNum.value = 1
  loadList()
}

const openPreview = async (row: StudioNews) => {
  const res = await newsStudioApi.preview(row.id)
  if (res.code === 200) {
    previewHtml.value = res.data.html
    previewTitle.value = res.data.title
    previewSummary.value = res.data.summary
    previewOpen.value = true
  }
}

const escapeHtml = (value: string) => value
  .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
  .replace(/"/g, '&quot;').replace(/'/g, '&#39;')

const parseBlocks = (html: string) => {
  const doc = new DOMParser().parseFromString(html || '', 'text/html')
  const root = doc.querySelector('.news-article') || doc.body
  const blocks: typeof editBlocks.value = []
  root.childNodes.forEach(node => {
    if (!(node instanceof HTMLElement)) return
    const tag = node.tagName.toLowerCase()
    if (tag === 'h2' || tag === 'h3') {
      blocks.push({ id: ++blockSeq, type: 'heading', text: node.textContent || '', src: '', caption: '' })
    } else if (tag === 'p') {
      if ((node.textContent || '').trim()) blocks.push({ id: ++blockSeq, type: 'paragraph', text: node.textContent || '', src: '', caption: '' })
    } else if (tag === 'blockquote') {
      blocks.push({ id: ++blockSeq, type: 'quote', text: node.textContent || '', src: '', caption: '' })
    } else if (tag === 'figure') {
      blocks.push({ id: ++blockSeq, type: 'image', text: '',
        src: node.querySelector('img')?.getAttribute('src') || '',
        caption: node.querySelector('figcaption')?.textContent || '' })
    }
  })
  return blocks
}

const serializeBlocks = () => {
  const inner = editBlocks.value.map(block => {
    switch (block.type) {
      case 'heading': return `<h2>${escapeHtml(block.text)}</h2>`
      case 'quote': return `<blockquote>${escapeHtml(block.text)}</blockquote>`
      case 'image': return block.src.trim() ? `<figure><img src="${escapeHtml(block.src)}" alt="${escapeHtml(block.caption)}"><figcaption>${escapeHtml(block.caption)}</figcaption></figure>` : ''
      default: return `<p>${escapeHtml(block.text)}</p>`
    }
  }).join('\n')
  return `<article class="news-article ${editTemplate.value}">\n${inner}\n</article>`
}

const editPreviewHtml = computed(() => editTab.value === 'visual' ? serializeBlocks() : editForm.html)

const switchEditTab = () => {
  if (editTab.value === 'source') {
    editForm.html = serializeBlocks()
  } else {
    editBlocks.value = parseBlocks(editForm.html)
  }
}

const addBlock = (type: 'heading' | 'paragraph' | 'quote' | 'image') => {
  editBlocks.value.push({ id: ++blockSeq, type, text: '', src: '', caption: '' })
}

const removeBlock = (index: number) => {
  editBlocks.value.splice(index, 1)
}

const moveBlock = (index: number, delta: number) => {
  const target = index + delta
  if (target < 0 || target >= editBlocks.value.length) return
  const [block] = editBlocks.value.splice(index, 1)
  editBlocks.value.splice(target, 0, block)
}

const openEdit = async (row: StudioNews) => {
  const res = await newsStudioApi.preview(row.id)
  if (res.code === 200) {
    editForm.id = row.id
    editForm.title = res.data.title
    editForm.summary = res.data.summary
    editForm.html = res.data.html
    editTemplate.value = res.data.template || 'brief'
    editBlocks.value = parseBlocks(res.data.html)
    editTab.value = 'visual'
    editOpen.value = true
  }
}

const previewEdit = () => {
  previewTitle.value = editForm.title
  previewSummary.value = editForm.summary
  previewHtml.value = editPreviewHtml.value
  previewOpen.value = true
}

const saveEdit = async () => {
  try {
    const html = editTab.value === 'visual' ? serializeBlocks() : editForm.html
    await newsStudioApi.edit(editForm.id, { title: editForm.title, summary: editForm.summary, html, template: editTemplate.value })
    ElMessage.success('已保存')
    editOpen.value = false
    loadList()
  } catch { /* 拦截器提示 */ }
}

const toggleRecommend = async (row: StudioNews, value: boolean) => {
  try {
    await newsStudioApi.recommend(row.id, value)
    ElMessage.success(value ? '已加入推荐位' : '已移出推荐位')
    loadList()
    loadStats()
    if (recommendOpen.value) loadRecommend()
  } catch { /* 拦截器提示 */ }
}

const moveRecommend = async (row: StudioNews, delta: number) => {
  await newsStudioApi.moveRecommend(row.id, delta)
  loadList()
  if (recommendOpen.value) loadRecommend()
}

const loadRecommend = async () => {
  const res = await newsStudioApi.recommended()
  if (res.code === 200) recommendList.value = res.data
}

const openRecommend = () => {
  recommendOpen.value = true
  loadRecommend()
}

const loadPreferences = async () => {
  const res = await newsStudioApi.preferences()
  if (res.code === 200) preferences.value = res.data
}

const loadAutoFetch = async () => {
  const res = await newsStudioApi.autoFetchStatus()
  if (res.code === 200) Object.assign(autoFetch, res.data)
}

const openPreferences = () => {
  preferenceOpen.value = true
  preferenceForm.topic = ''
  preferenceForm.weight = 0.5
  preferenceForm.note = ''
  loadPreferences()
  loadAutoFetch()
}

const savePreference = async () => {
  if (!preferenceForm.topic.trim()) return
  const res = await newsStudioApi.savePreference({
    topic: preferenceForm.topic.trim(),
    weight: preferenceForm.weight,
    note: preferenceForm.note.trim() || undefined
  })
  if (res.code === 200) {
    ElMessage.success('偏好已保存')
    preferenceForm.topic = ''
    preferenceForm.note = ''
    loadPreferences()
  }
}

const deletePreference = async (id: number) => {
  try {
    await ElMessageBox.confirm('删除这条抓取偏好？', '删除偏好', { type: 'warning' })
  } catch { return }
  await newsStudioApi.deletePreference(id)
  loadPreferences()
}

const runAutoFetchNow = async () => {
  try {
    await ElMessageBox.confirm('立即执行一次自动抓取（最多 10 条），继续？', '立即执行', { type: 'warning' })
  } catch { return }
  const res = await newsStudioApi.runAutoFetch(10)
  if (res.code === 200) {
    preferenceOpen.value = false
    attachFetchJob(res.data.jobId)
    ElMessage.success('已开始抓取')
  }
}

const attachFetchJob = (id: string) => {
  fetchJobId.value = id
  fetchActive.value = true
  fetchItems.value = []
  fetchDone.value = 0
  fetchTotal.value = 0
  fetchPercent.value = 3
  fetchStatus.value = '正在从 IT之家 挑选新闻…'
  localStorage.setItem(FETCH_JOB_KEY, id)
  startFetchPolling(id)
}

const moveRecommendRow = async (row: StudioNews, delta: number) => {
  await newsStudioApi.moveRecommend(row.id, delta)
  loadRecommend()
  loadList()
}

const publish = async (row: StudioNews) => {
  try {
    await ElMessageBox.confirm('发布后会立即出现在公开端，确定？', '发布新闻', { type: 'warning' })
  } catch { return }
  await newsStudioApi.publish(row.id)
  ElMessage.success('已发布')
  loadList()
  loadStats()
}

const archive = async (row: StudioNews) => {
  try {
    await ElMessageBox.confirm('下架后不再出现在公开端，确定？', '下架', { type: 'warning' })
    await newsStudioApi.archive(row.id)
    ElMessage.success('已下架')
    loadList()
  } catch { /* 取消 */ }
}

const remove = async (row: StudioNews) => {
  try {
    await ElMessageBox.confirm('删除后不可恢复，确定？', '删除', { type: 'warning' })
    await newsStudioApi.remove(row.id)
    ElMessage.success('已删除')
    loadList()
  } catch { /* 取消 */ }
}

onMounted(() => {
  loadList()
  loadStats()
  restoreComposerTask()
  restoreFetchJob()
})
 onBeforeUnmount(() => { stopComposerPolling(); stopComposerClock(); stopFetchPolling() })
</script>

<style scoped>
.news-studio {
  --accent: #a33a2b;
  background: var(--page-bg);
}
.news-studio { padding: 18px 24px; }
.news-studio :deep(.toolbar-card > .el-card__body) { padding: 14px 18px; }
.toolbar { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.toolbar-left { display: flex; flex-direction: column; gap: 4px; }
.toolbar-right { display: flex; gap: 10px; flex-wrap: wrap; }
.page-title { font-size: 18px; font-weight: 700; color: var(--text-strong); }
.page-subtitle { font-size: 13px; color: var(--text-muted); }
.filter-toolbar { justify-content: flex-start; flex-shrink: 0; padding-bottom: 8px; }
.hint { margin-left: auto; color: var(--text-muted); font-size: 12px; }
.fetch-card { flex-shrink: 0; }
.fetch-row { display: flex; align-items: baseline; justify-content: space-between; margin-bottom: 8px; }
.fetch-title { font-size: 14px; font-weight: 600; color: var(--text-strong); }
.fetch-status { font-size: 13px; color: var(--text-muted); }
.fetch-meta { margin-top: 8px; display: flex; align-items: center; justify-content: space-between; font-size: 12px; color: var(--text-muted); }
.fetch-items { max-height: 150px; overflow: auto; margin-top: 10px; border-top: 1px solid var(--line); }
.fetch-item { display: flex; align-items: center; gap: 8px; padding: 6px 0; border-bottom: 1px solid var(--line-soft); font-size: 13px; }
.fetch-item-title { flex: 1; min-width: 0; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--text-body); }
.fetch-item-error { max-width: 240px; overflow: hidden; text-overflow: ellipsis; white-space: nowrap; color: var(--danger-color); font-size: 12px; }
.summary-row { display: grid; grid-template-columns: repeat(4, minmax(0, 1fr)); gap: 12px; flex-shrink: 0; }
.summary-card { min-height: 0; }
.summary-card :deep(.el-card__body) {
  padding: 10px 14px;
  display: flex;
  align-items: baseline;
  justify-content: space-between;
  gap: 10px;
}
.summary-label { font-size: 12px; color: var(--text-muted); }
.summary-value { font-size: 22px; line-height: 1.2; font-weight: 700; color: #111827; }
.preference-form { display: flex; gap: 10px; margin-bottom: 10px; }
.preference-hint { margin-top: 10px; font-size: 12px; color: var(--text-muted); }
.batch-bar { display: flex; align-items: center; gap: 10px; padding: 8px 12px; margin-bottom: 10px; background: #f0f9eb; border: 1px solid #e1f3d8; border-radius: 6px; font-size: 13px; color: #3f6212; }
.news-table { flex: 1; min-height: 0; }
.news-table :deep(.el-card__body) { padding: 10px 12px 8px; }
.news-table .table-fill { flex: 1; min-height: 0; }
.news-table .pager { display: flex; justify-content: flex-end; padding-top: 12px; }
.cover-thumb { width: 104px; height: 68px; background: #ece7dc; display: flex; align-items: center; justify-content: center; overflow: hidden; border-radius: 4px; }
.cover-thumb img { width: 100%; height: 100%; object-fit: cover; }
.cover-fallback { color: var(--text-muted); font-size: 11px; letter-spacing: 0.1em; }
.title-cell strong { font-size: 14px; color: var(--text-strong); }
.meta { display: flex; gap: 8px; align-items: center; margin-top: 6px; }
.template-tag { color: var(--accent); font-size: 12px; border: 1px solid currentColor; padding: 0 6px; border-radius: 2px; }
.fail-reason { color: #b23a2b; font-size: 12px; }
.recommend-cell { display: flex; align-items: center; gap: 4px; }
.composer-card {
  flex-shrink: 0;
  border-top: 3px solid var(--primary-color);
  box-shadow: 0 -6px 20px rgba(30, 41, 59, .06);
}
.composer-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 10px; }
.composer-title { font-size: 14px; font-weight: 600; color: var(--text-strong); }
.composer-row { display: flex; gap: 10px; align-items: flex-end; }
.composer-row .el-textarea { flex: 1; }
.composer-status { display: flex; align-items: center; gap: 6px; margin-top: 10px; font-size: 13px; color: var(--text-muted); }
.composer-hint { margin-left: auto; color: #9ca3af; font-size: 12px; }
.gear-icon { margin-right: 2px; animation: composer-spin 1.6s linear infinite; }
@keyframes composer-spin { to { transform: rotate(360deg); } }
.composer-result { display: flex; align-items: center; justify-content: space-between; gap: 12px; margin-top: 10px; padding: 10px 12px; background: #f0f9eb; border-radius: 6px; color: #3f6212; font-size: 14px; }
.preview-shell { background: #f5f7fa; padding: 18px; min-height: 100%; }
.edit-meta { display: flex; gap: 16px; align-items: flex-start; margin-bottom: 14px; }
.edit-fields { flex: 1; }
.edit-controls { display: flex; gap: 10px; align-items: center; padding-top: 4px; }
.edit-workspace { display: grid; grid-template-columns: minmax(0, 1fr) minmax(0, 1fr); gap: 16px; }
.edit-left { max-height: 62vh; overflow: auto; padding-right: 6px; }
.edit-right { background: #f5f7fa; border: 1px solid var(--line); border-radius: 6px; padding: 12px; max-height: 62vh; overflow: auto; }
.preview-label { font-size: 13px; color: var(--text-muted); margin-bottom: 8px; }
.edit-preview { background: #fff; border-radius: 4px; }
.block-card { border: 1px solid var(--line); border-radius: 6px; padding: 10px; margin-bottom: 10px; background: #fff; }
.block-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 8px; font-size: 13px; color: var(--text-muted); }
.preview-head { max-width: 860px; margin: 0 auto 14px; padding: 16px 20px; background: #fff; border-radius: 8px; }
.preview-head h3 { margin: 0 0 8px; font-size: 20px; color: var(--text-strong); }
.preview-head p { margin: 0; color: var(--text-muted); font-size: 14px; line-height: 1.6; }
.preview-toolbar { display: flex; justify-content: center; margin-bottom: 14px; }
.preview-device { margin: 0 auto; background: #ffffff; box-shadow: 0 8px 24px rgba(0,0,0,.08); }
.preview-device.desktop { width: 100%; max-width: 860px; }
.preview-device.mobile { width: 390px; }
</style>
