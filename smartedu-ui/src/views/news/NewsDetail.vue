<template>
  <div class="news-detail-page">
    <div v-loading="loading" class="detail-shell">
      <el-result v-if="error" icon="warning" title="新闻不存在或已下架">
        <template #extra><el-button @click="router.push('/home')">回首页</el-button></template>
      </el-result>
      <template v-else>
        <div class="detail-meta">
          <span class="template">{{ templateLabel }}</span>
          <span>{{ news?.sourceName }}</span>
          <span>{{ formatTime(news?.publishTime) }}</span>
        </div>
        <article v-if="news?.contentHtml" class="news-article" :class="news.template || 'brief'" v-html="news.contentHtml"></article>
        <el-empty v-else description="这篇新闻暂无正文" />
        <div v-if="news?.sources" class="detail-sources">
          <h3>来源</h3>
          <p v-for="(src, index) in sources" :key="index">{{ src.title }} · {{ src.url }}</p>
        </div>
      </template>
    </div>
  </div>
</template>

<script setup lang="ts">
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { getNewsDetail, type News } from '@/api/news'

const route = useRoute()
const router = useRouter()
const news = ref<(News & { contentHtml?: string; template?: string }) | null>(null)
const loading = ref(false)
const error = ref(false)

const templateLabel = computed(() => ({ feature: '特写', brief: '快讯', visual: '视觉' }[news.value?.template || ''] || '新闻'))
const sources = computed(() => {
  try { return JSON.parse(news.value?.sources || '[]') } catch { return [] }
})
const formatTime = (value?: string) => (value ? value.replace('T', ' ').slice(0, 16) : '')

onMounted(async () => {
  loading.value = true
  try {
    const res = await getNewsDetail(Number(route.params.id))
    if (res.code === 200) news.value = res.data
    else error.value = true
  } catch {
    error.value = true
  } finally {
    loading.value = false
  }
})
</script>

<style scoped>
.news-detail-page { background: #f2eee6; min-height: calc(100vh - 64px); padding: 32px 16px 64px; }
.detail-shell { max-width: 920px; margin: 0 auto; background: #fbfaf7; box-shadow: 0 10px 40px rgba(35, 28, 20, .08); }
.detail-meta { display: flex; gap: 14px; align-items: center; padding: 18px 24px 0; color: #777168; font-size: 13px; }
.template { color: #a33a2b; border: 1px solid currentColor; padding: 0 6px; }
.detail-sources { max-width: 72ch; margin: 0 auto; padding: 0 24px 40px; color: #777168; font-size: 13px; }
.detail-sources h3 { font-size: 14px; color: #1f1d1a; }
</style>
