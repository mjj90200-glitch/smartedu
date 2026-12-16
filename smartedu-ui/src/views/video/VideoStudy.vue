<template>
  <div class="video-study-container page-container">
    <el-card class="toolbar-card">
      <div class="toolbar">
        <div class="toolbar-left">
          <div class="page-title">视频学习</div>
          <div class="page-subtitle">按课程观看章节视频，自动记录进度与续播</div>
        </div>
        <div class="toolbar-right">
          <el-select v-model="courseId" placeholder="选择课程" style="width: 220px" @change="loadVideos">
            <el-option v-for="course in courses" :key="course.id" :label="course.courseName" :value="course.id" />
          </el-select>
          <el-button v-if="userStore.isTeacher() || userStore.isAdmin()" @click="router.push('/teacher/videos')">
            上传视频
          </el-button>
        </div>
      </div>
    </el-card>

    <div v-loading="loading" class="page-scroll">
      <el-card v-if="continueVideo" class="continue-card" shadow="never">
        <div class="continue-info">
          <span class="eyebrow">继续学习</span>
          <h3>{{ continueVideo.title }}</h3>
          <p>{{ continueVideo.courseName || '' }} · 已看到 {{ formatDuration(continueVideo.positionSeconds) }}</p>
        </div>
        <el-button type="primary" @click="openVideo(continueVideo)">继续播放</el-button>
      </el-card>

      <div v-if="videos.length" class="video-list">
        <el-card v-for="video in videos" :key="video.id" class="video-row" shadow="never" @click="openVideo(video)">
          <div class="video-cover">
            <img v-if="video.coverUrl" :src="mediaUrl(video.coverUrl)" :alt="video.title" />
            <el-icon v-else><VideoPlay /></el-icon>
            <span class="runtime">{{ formatDuration(video.durationSeconds) }}</span>
          </div>
          <div class="video-main">
            <div class="video-title">{{ video.title }}</div>
            <div class="video-desc">{{ video.description || '暂无简介' }}</div>
            <div class="video-meta">
              <span>{{ video.createdAt }}</span>
              <el-tag v-if="video.completed" size="small" type="success">已完成</el-tag>
              <el-tag v-else-if="video.positionSeconds > 0" size="small" type="warning">学到 {{ formatDuration(video.positionSeconds) }}</el-tag>
              <el-tag v-else size="small" type="info">未开始</el-tag>
            </div>
            <el-progress v-if="video.positionSeconds > 0" :percentage="progressPercent(video)" :stroke-width="5" :show-text="false" />
          </div>
          <el-button type="primary" link>播放</el-button>
        </el-card>
      </div>
      <el-empty v-else-if="!loading" :description="courses.length ? '这门课还没有视频' : '暂无课程'" />

      <div v-if="!userStore.isLoggedIn" class="login-tip">登录后查看你的课程视频</div>
    </div>

    <el-dialog v-model="playerOpen" :title="currentVideo?.title || '视频播放'" width="960px" @closed="onPlayerClosed">
      <div class="player-wrap">
        <video
          ref="videoEl"
          class="player"
          :src="currentSrc"
          controls
          playsinline
          @loadedmetadata="onLoadedMetadata"
          @timeupdate="onTimeUpdate"
          @ended="onEnded"
          @pause="saveProgress(false)"
        />
      </div>
      <div class="player-meta">
        <span>{{ currentVideo?.courseName || '' }}</span>
        <span>{{ currentVideo?.description || '' }}</span>
      </div>
    </el-dialog>
  </div>
</template>

<script setup lang="ts">
import { computed, nextTick, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { useUserStore } from '@/store/modules/user'
import { courseApi } from '@/api/teacher'
import { getStudentAnalysisCourses } from '@/api/student'
import { getCourseVideos, getContinueLearning, saveVideoProgress, getVideoDetail } from '@/api/video'

const route = useRoute()
const router = useRouter()
const userStore = useUserStore()

const courses = ref<Array<{ id: number; courseName: string }>>([])
const courseId = ref<number | undefined>(undefined)
const videos = ref<any[]>([])
const loading = ref(false)
const continueVideo = ref<any>(null)
const playerOpen = ref(false)
const currentVideo = ref<any>(null)
const videoEl = ref<HTMLVideoElement | null>(null)
let lastSaveAt = 0

const currentSrc = computed(() => mediaUrl(currentVideo.value?.videoUrl || ''))

const mediaUrl = (url: string) => {
  if (!url) return ''
  if (url.startsWith('http') || url.startsWith('/api/')) return url
  return '/api' + url
}
const formatDuration = (seconds?: number) => {
  if (!seconds) return '0:00'
  const m = Math.floor(seconds / 60)
  const s = Math.floor(seconds % 60)
  return `${m}:${String(s).padStart(2, '0')}`
}
const progressPercent = (video: any) => {
  const duration = video.durationSeconds || 0
  if (!duration) return 0
  return Math.min(100, Math.round(((video.positionSeconds || 0) / duration) * 100))
}

const loadCourses = async () => {
  if (!userStore.isLoggedIn) return
  let res: any
  if (userStore.isStudent()) res = await getStudentAnalysisCourses()
  else if (userStore.isTeacher()) res = await courseApi.getTeacherCourses()
  else res = await courseApi.getList()
  if (res.code === 200) {
    courses.value = res.data || []
    const queryCourse = Number(route.query.course)
    if (queryCourse && courses.value.some(item => item.id === queryCourse)) {
      courseId.value = queryCourse
    } else if (!courseId.value && courses.value.length) {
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
    const res = await getCourseVideos(courseId.value)
    if (res.code === 200) videos.value = res.data || []
  } finally {
    loading.value = false
  }
}

const loadContinue = async () => {
  if (!userStore.isLoggedIn) return
  const res = await getContinueLearning()
  if (res.code === 200) continueVideo.value = res.data || null
}

const openVideo = (video: any) => {
  currentVideo.value = video
  playerOpen.value = true
  nextTick(() => {
    if (videoEl.value) videoEl.value.load()
  })
}

const onLoadedMetadata = () => {
  const el = videoEl.value
  const position = currentVideo.value?.positionSeconds || 0
  if (el && position > 0 && Number.isFinite(el.duration) && position < el.duration - 2) {
    el.currentTime = position
  }
}

const onTimeUpdate = () => {
  if (Date.now() - lastSaveAt < 5000) return
  lastSaveAt = Date.now()
  saveProgress(false)
}

const saveProgress = async (completed: boolean) => {
  const el = videoEl.value
  const video = currentVideo.value
  if (!el || !video || !userStore.isLoggedIn) return
  const duration = Number.isFinite(el.duration) ? Math.round(el.duration) : (video.durationSeconds || 0)
  const position = Math.round(el.currentTime || 0)
  const res = await saveVideoProgress({ videoId: video.id, positionSeconds: position, durationSeconds: duration, completed })
  if (res.code === 200) {
    video.positionSeconds = position
    if (completed || res.data?.completed) video.completed = true
    vidUpdate(video)
  }
}

const vidUpdate = (video: any) => {
  const index = videos.value.findIndex(item => item.id === video.id)
  if (index >= 0) videos.value[index] = { ...video }
  if (continueVideo.value?.id === video.id) continueVideo.value = { ...video }
}

const onEnded = async () => {
  await saveProgress(true)
  loadContinue()
}

const onPlayerClosed = () => {
  if (currentVideo.value) saveProgress(false)
  playerOpen.value = false
}

onMounted(async () => {
  if (!userStore.isLoggedIn) return
  await loadCourses()
  await loadVideos()
  await loadContinue()
  const queryVideo = Number(route.query.video)
  if (queryVideo) {
    const detail = await getVideoDetail(queryVideo)
    if (detail.code === 200 && detail.data?.courseId) {
      if (courseId.value !== detail.data.courseId) {
        courseId.value = detail.data.courseId
        await loadVideos()
      }
      openVideo(detail.data)
    }
  }
})
</script>

<style scoped>
.video-study-container { background: var(--page-bg); }
.toolbar { display: flex; align-items: center; justify-content: space-between; gap: 16px; }
.toolbar-left { display: flex; flex-direction: column; gap: 4px; }
.toolbar-right { display: flex; gap: 10px; align-items: center; }
.page-title { font-size: 18px; font-weight: 700; color: var(--text-strong); }
.page-subtitle { font-size: 13px; color: var(--text-muted); }
.continue-card {
  display: flex;
  align-items: center;
  justify-content: space-between;
  margin-bottom: 14px;
  border-left: 3px solid var(--primary-color);
}
.continue-info .eyebrow { font-size: 12px; color: var(--primary-color); font-weight: 600; }
.continue-info h3 { margin: 4px 0; font-size: 16px; color: var(--text-strong); }
.continue-info p { margin: 0; font-size: 13px; color: var(--text-muted); }
.video-list { display: flex; flex-direction: column; gap: 12px; }
.video-row { border-radius: 8px; }
.video-row :deep(.el-card__body) { display: flex; align-items: center; gap: 16px; padding: 14px; }
.video-cover { position: relative; width: 200px; height: 112px; flex-shrink: 0; background: #eef2f7; border-radius: 6px; overflow: hidden; display: flex; align-items: center; justify-content: center; color: #94a3b8; font-size: 28px; }
.video-cover img { width: 100%; height: 100%; object-fit: cover; }
.runtime { position: absolute; right: 6px; bottom: 6px; padding: 1px 6px; border-radius: 3px; background: rgba(0,0,0,.65); color: #fff; font-size: 11px; }
.video-main { flex: 1; min-width: 0; }
.video-title { font-size: 15px; font-weight: 600; color: var(--text-strong); margin-bottom: 6px; }
.video-desc { font-size: 13px; color: var(--text-muted); line-height: 1.5; margin-bottom: 8px; display: -webkit-box; -webkit-line-clamp: 1; -webkit-box-orient: vertical; overflow: hidden; }
.video-meta { display: flex; align-items: center; gap: 8px; margin-bottom: 8px; font-size: 12px; color: var(--text-muted); }
.player-wrap { background: #000; border-radius: 6px; overflow: hidden; }
.player { display: block; width: 100%; max-height: 65vh; background: #000; }
.player-meta { display: flex; gap: 14px; margin-top: 10px; font-size: 13px; color: var(--text-muted); }
.login-tip { text-align: center; color: var(--text-muted); padding: 40px 0; }
</style>
