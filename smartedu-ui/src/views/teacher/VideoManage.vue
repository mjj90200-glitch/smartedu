<template>
  <div class="teacher-video page-container">
    <el-card class="toolbar-card">
      <div class="toolbar">
        <div class="toolbar-left">
          <div class="page-title">视频管理</div>
          <div class="page-subtitle">按课程上传章节视频，学生端站内播放并记录进度</div>
        </div>
        <div class="toolbar-right">
          <el-select v-model="courseId" placeholder="选择课程" style="width: 220px" @change="loadVideos">
            <el-option v-for="course in courses" :key="course.id" :label="course.courseName" :value="course.id" />
          </el-select>
          <el-button type="primary" :disabled="!courseId" @click="openUpload">上传视频</el-button>
        </div>
      </div>
    </el-card>

    <el-card class="table-card">
      <div class="table-fill">
        <el-table :data="videos" height="100%" v-loading="loading" empty-text="这门课还没有视频">
          <el-table-column label="封面" width="140">
            <template #default="{ row }">
              <div class="cover-box">
                <img v-if="row.coverUrl" :src="mediaUrl(row.coverUrl)" :alt="row.title" />
                <span v-else>无封面</span>
              </div>
            </template>
          </el-table-column>
          <el-table-column prop="title" label="标题" min-width="260" show-overflow-tooltip />
          <el-table-column label="时长" width="100">
            <template #default="{ row }">{{ formatDuration(row.durationSeconds) }}</template>
          </el-table-column>
          <el-table-column label="已观看" width="90">
            <template #default="{ row }">{{ stats[row.id]?.viewers ?? 0 }}</template>
          </el-table-column>
          <el-table-column label="已完成" width="90">
            <template #default="{ row }">{{ stats[row.id]?.completed ?? 0 }}</template>
          </el-table-column>
          <el-table-column prop="description" label="简介" min-width="220" show-overflow-tooltip />
          <el-table-column label="上传时间" width="150">
            <template #default="{ row }">{{ row.createdAt }}</template>
          </el-table-column>
          <el-table-column label="操作" width="100">
            <template #default="{ row }">
              <el-button link type="danger" size="small" @click="remove(row)">删除</el-button>
            </template>
          </el-table-column>
        </el-table>
      </div>
    </el-card>

    <el-dialog v-model="uploadOpen" title="上传课程视频" width="640px">
      <el-form label-width="80px">
        <el-form-item label="标题">
          <el-input v-model="form.title" maxlength="200" placeholder="例如：第 1 讲 数据结构绪论" />
        </el-form-item>
        <el-form-item label="简介">
          <el-input v-model="form.description" type="textarea" :rows="2" maxlength="500" />
        </el-form-item>
        <el-form-item label="排序">
          <el-input-number v-model="form.sortOrder" :min="0" :max="999" />
        </el-form-item>
        <el-form-item label="封面">
          <el-upload :auto-upload="false" :limit="1" accept="image/*" :on-change="onCoverChange">
            <el-button>选择封面（必填）</el-button>
          </el-upload>
          <span v-if="form.coverFile" class="file-name">{{ form.coverFile.name }}</span>
        </el-form-item>
        <el-form-item label="视频">
          <el-upload :auto-upload="false" :limit="1" accept=".mp4,video/mp4" :on-change="onVideoChange">
            <el-button>选择 MP4（必填）</el-button>
          </el-upload>
          <span v-if="form.videoFile" class="file-name">{{ form.videoFile.name }}（{{ formatSize(form.videoFile.size) }}）</span>
        </el-form-item>
      </el-form>
      <div class="upload-hint">第一版只支持 MP4（H.264 + AAC），单文件建议不超过 500MB；视频和封面都会保存到站内。</div>
      <template #footer>
        <el-button @click="uploadOpen = false">取消</el-button>
        <el-button type="primary" :loading="uploading" :disabled="!canUpload" @click="submitUpload">上传</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import type { UploadFile } from 'element-plus'
import { courseApi } from '@/api/teacher'
import { getCourseVideos, uploadCourseVideo, deleteCourseVideo, getCourseVideoStats } from '@/api/video'

const courses = ref<Array<{ id: number; courseName: string }>>([])
const courseId = ref<number | undefined>(undefined)
const videos = ref<any[]>([])
const stats = ref<Record<number, { viewers: number; completed: number }>>({})
const loading = ref(false)
const uploadOpen = ref(false)
const uploading = ref(false)
const form = reactive({ title: '', description: '', sortOrder: 0, coverFile: null as File | null, videoFile: null as File | null })

const canUpload = computed(() => Boolean(courseId.value && form.title.trim() && form.coverFile && form.videoFile))

const mediaUrl = (url: string) => {
  if (!url) return ''
  if (url.startsWith('http') || url.startsWith('/api/')) return url
  return '/api' + url
}
const formatDuration = (seconds?: number) => {
  if (!seconds) return '—'
  const m = Math.floor(seconds / 60)
  const s = Math.floor(seconds % 60)
  return `${m}:${String(s).padStart(2, '0')}`
}
const formatSize = (bytes: number) => `${(bytes / 1024 / 1024).toFixed(1)}MB`

const loadCourses = async () => {
  const res = await courseApi.getTeacherCourses()
  if (res.code === 200) {
    courses.value = res.data || []
    if (!courseId.value && courses.value.length) {
      courseId.value = courses.value[0].id
    }
  }
}

const loadVideos = async () => {
  if (!courseId.value) {
    videos.value = []
    return
  }
  loading.value = true
  try {
    const [res, statRes] = await Promise.all([
      getCourseVideos(courseId.value),
      getCourseVideoStats(courseId.value)
    ])
    if (res.code === 200) videos.value = res.data || []
    if (statRes.code === 200) {
      const map: Record<number, { viewers: number; completed: number }> = {}
      ;(statRes.data || []).forEach((row: any) => {
        map[row.videoId] = { viewers: row.viewers, completed: row.completed }
      })
      stats.value = map
    } else {
      stats.value = {}
    }
  } finally {
    loading.value = false
  }
}

const openUpload = () => {
  form.title = ''
  form.description = ''
  form.sortOrder = 0
  form.coverFile = null
  form.videoFile = null
  uploadOpen.value = true
}
const onCoverChange = (file: UploadFile) => { form.coverFile = file.raw || null }
const onVideoChange = (file: UploadFile) => { form.videoFile = file.raw || null }

const readDuration = (file: File) => new Promise<number>((resolve) => {
  const url = URL.createObjectURL(file)
  const video = document.createElement('video')
  video.preload = 'metadata'
  video.onloadedmetadata = () => {
    URL.revokeObjectURL(url)
    resolve(Number.isFinite(video.duration) ? Math.round(video.duration) : 0)
  }
  video.onerror = () => { URL.revokeObjectURL(url); resolve(0) }
  video.src = url
})

const submitUpload = async () => {
  if (!canUpload.value || !courseId.value) return
  uploading.value = true
  try {
    const duration = form.videoFile ? await readDuration(form.videoFile) : 0
    const data = new FormData()
    data.append('courseId', String(courseId.value))
    data.append('title', form.title.trim())
    data.append('description', form.description.trim())
    data.append('sortOrder', String(form.sortOrder))
    data.append('durationSeconds', String(duration))
    data.append('cover', form.coverFile as File)
    data.append('video', form.videoFile as File)
    const res = await uploadCourseVideo(data)
    if (res.code === 200) {
      ElMessage.success('视频已上传')
      uploadOpen.value = false
      loadVideos()
    }
  } catch {
    ElMessage.error('上传失败')
  } finally {
    uploading.value = false
  }
}

const remove = async (row: any) => {
  try {
    await ElMessageBox.confirm('删除后视频文件将不再展示，确定？', '删除视频', { type: 'warning' })
  } catch { return }
  const res = await deleteCourseVideo(row.id)
  if (res.code === 200) {
    ElMessage.success('已删除')
    loadVideos()
  }
}

onMounted(async () => {
  await loadCourses()
  await loadVideos()
})
</script>

<style scoped>
.teacher-video { background: var(--page-bg); }
.toolbar { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.toolbar-left { display: flex; flex-direction: column; gap: 4px; }
.toolbar-right { display: flex; gap: 10px; align-items: center; }
.page-title { font-size: 18px; font-weight: 700; color: var(--text-strong); }
.page-subtitle { font-size: 13px; color: var(--text-muted); }
.cover-box { width: 112px; height: 64px; background: #eef2f7; border-radius: 4px; overflow: hidden; display: flex; align-items: center; justify-content: center; color: #9ca3af; font-size: 12px; }
.cover-box img { width: 100%; height: 100%; object-fit: cover; }
.file-name { margin-left: 10px; font-size: 12px; color: var(--text-muted); }
.upload-hint { font-size: 12px; color: var(--text-muted); line-height: 1.6; }
</style>
