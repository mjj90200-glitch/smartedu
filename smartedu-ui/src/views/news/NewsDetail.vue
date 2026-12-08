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
        <div v-if="news?.contentHtml" class="news-article-host" v-html="news.contentHtml"></div>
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
.news-detail-page {
  height: calc(100vh - var(--header-height));
  overflow-y: auto;
  background: #f5f7fa;
  padding: 24px 16px 48px;
}
.detail-shell {
  max-width: 920px;
  margin: 0 auto;
  background: #ffffff;
  border-radius: 8px;
  box-shadow: 0 2px 12px rgba(0, 0, 0, .04);
  overflow: hidden;
}
.detail-meta { display: flex; gap: 14px; align-items: center; padding: 18px 24px 0; color: #6b7280; font-size: 13px; }
.template { color: #2563eb; border: 1px solid currentColor; padding: 0 6px; }
.detail-sources { max-width: 72ch; margin: 0 auto; padding: 0 24px 40px; color: #6b7280; font-size: 13px; }
.detail-sources h3 { font-size: 14px; color: #1f2937; }
</style>
